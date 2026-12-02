package com.chaxu.ordering;

import com.chaxu.membership.PointsPolicy;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Stream;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** 订单与模拟支付：服务端计价、锁券、支付入账写积分流水。 */
@Service
public class OrderService {
    public record ItemView(long productId, long variantId, List<Long> optionIds, String name, String spec,
                           long price, int quantity) {}

    public record OrderView(long id, String orderNo, String pickupCode, String status, long total, long discount,
                            long paid, long earned, long createdAt, List<ItemView> items, String customer) {}

    public record Stats(long revenue, long orderCount, long activeCount, long todayRevenue, long todayOrderCount,
                        long completedCount, long cancelledCount, long discountTotal,
                        Map<String, Long> statusCounts) {}

    private record PricedLine(long productId, long variantId, List<Long> optionIds, String name, String spec,
                              String specJson, long unitPrice, int quantity) {}

    private record VariantRow(long id, String productName, long productId, String variantName, long price,
                              String status, boolean available) {}

    private record OptionRow(long id, String group, String name, long price) {}

    private record CouponRow(long id, String name, long discount, long minimum, String status, long expiresAt) {}

    private record OrderState(String orderNo, String status, long earned, Long couponId, long paid,
                              Timestamp expiresAt) {}

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;

    public OrderService(JdbcTemplate jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Transactional
    public OrderView create(long userId, OrderContracts.Create body) {
        long existing = findOrderIdByRequest(userId, body.requestId());
        if (existing > 0) return view(existing);

        List<PricedLine> lines = new ArrayList<>();
        long total = 0;
        for (OrderContracts.Item item : body.items()) {
            VariantRow variant = loadVariant(item.productId(), item.variantId());
            if (!"ON_SALE".equals(variant.status()) || !variant.available())
                throw new ResponseStatusException(HttpStatus.CONFLICT, "购物袋中有饮品已售罄，请先移除");
            List<OptionRow> selected = selectOptions(item.productId(), item.optionIds());
            selected.sort(Comparator.comparingInt(option -> groupOrder(option.group())));
            long unit = variant.price() + selected.stream().mapToLong(OptionRow::price).sum();
            if (unit < 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "规格价格异常");
            String spec = String.join(" / ", Stream.concat(Stream.of(variant.variantName()),
                selected.stream().map(OptionRow::name)).toList());
            String specJson;
            try {
                specJson = json.writeValueAsString(Map.of(
                    "variant", variant.variantName(),
                    "options", selected.stream().map(OptionRow::name).toList(),
                    "optionIds", selected.stream().map(OptionRow::id).toList()));
            } catch (Exception error) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "规格保存失败");
            }
            lines.add(new PricedLine(item.productId(), item.variantId(),
                selected.stream().map(OptionRow::id).toList(), variant.productName(), spec, specJson, unit,
                item.quantity()));
            total += unit * item.quantity();
        }

        Timestamp now = Timestamp.from(Instant.now());
        CouponRow coupon = null;
        long discount = 0;
        if (body.couponId() != null) {
            coupon = loadCoupon(userId, body.couponId());
            if (!"AVAILABLE".equals(coupon.status()))
                throw new ResponseStatusException(HttpStatus.CONFLICT, "这张优惠券当前不可用，请重新选择");
            if (coupon.expiresAt() <= now.getTime())
                throw new ResponseStatusException(HttpStatus.CONFLICT, "这张优惠券已过期");
            if (total < coupon.minimum())
                throw new ResponseStatusException(HttpStatus.CONFLICT, "订单金额未达到优惠券使用门槛");
            discount = coupon.discount();
        }
        long paid = Math.max(0, total - discount);
        long earned = PointsPolicy.earned(paid);
        String orderNo = nextOrderNo();
        LocalDate pickupDate = LocalDate.now(ZoneId.of("Asia/Shanghai"));
        Timestamp expiresAt = Timestamp.from(now.toInstant().plusSeconds(15 * 60));

        var keys = new GeneratedKeyHolder();
        long couponId = coupon == null ? 0 : coupon.id();
        long finalTotal = total;
        long finalDiscount = discount;
        long finalPaid = paid;
        long finalEarned = earned;
        boolean hasCoupon = coupon != null;
        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO orders(order_no, request_id, user_id, status, total_cents, discount_cents,
                  paid_cents, earned_points, coupon_id, pickup_code, pickup_date, expires_at)
                VALUES (?, ?, ?, 'PENDING_PAYMENT', ?, ?, ?, ?, ?, ?, ?, ?)
                """, Statement.RETURN_GENERATED_KEYS);
            statement.setString(1, orderNo);
            statement.setString(2, body.requestId());
            statement.setLong(3, userId);
            statement.setLong(4, finalTotal);
            statement.setLong(5, finalDiscount);
            statement.setLong(6, finalPaid);
            statement.setLong(7, finalEarned);
            if (!hasCoupon) statement.setNull(8, Types.BIGINT);
            else statement.setLong(8, couponId);
            statement.setString(9, "T" + UUID.randomUUID().toString().replace("-", "").substring(0, 20));
            statement.setDate(10, Date.valueOf(pickupDate));
            statement.setTimestamp(11, expiresAt);
            return statement;
        }, keys);
        long orderId = generatedId(keys);
        jdbc.update("UPDATE orders SET pickup_code = ? WHERE id = ?", "A" + String.format("%06d", orderId),
            orderId);
        for (PricedLine line : lines) {
            jdbc.update("""
                INSERT INTO order_items(order_id, product_id, variant_id, name_snapshot, spec_snapshot,
                  unit_price_cents, quantity) VALUES (?, ?, ?, ?, ?, ?, ?)
                """, orderId, line.productId(), line.variantId(), line.name(), line.specJson(), line.unitPrice(),
                line.quantity());
        }
        if (coupon != null) {
            int locked = jdbc.update("""
                UPDATE user_coupons SET status = 'LOCKED', locked_order_id = ?
                WHERE id = ? AND user_id = ? AND status = 'AVAILABLE' AND expires_at > ?
                """, orderId, couponId, userId, now);
            if (locked == 0)
                throw new ResponseStatusException(HttpStatus.CONFLICT, "这张优惠券已被使用，请重新选择");
        }
        return view(orderId);
    }

    @Transactional
    public OrderView mockPay(long userId, long orderId) {
        var rows = jdbc.query("""
            SELECT order_no, status, earned_points, coupon_id, paid_cents, expires_at
            FROM orders WHERE id = ? AND user_id = ? FOR UPDATE
            """, (rs, row) -> new OrderState(rs.getString("order_no"), rs.getString("status"),
            rs.getLong("earned_points"), (Long) rs.getObject("coupon_id"), rs.getLong("paid_cents"),
            rs.getTimestamp("expires_at")), orderId, userId);
        if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "订单不存在");
        OrderState order = rows.getFirst();
        if (order.status().equals("CANCELLED"))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "订单已取消，请重新下单");
        if (!order.status().equals("PENDING_PAYMENT")) return view(orderId);

        Timestamp now = Timestamp.from(Instant.now());
        if (order.expiresAt().before(now)) {
            cancelPending(orderId, order.couponId(), now);
            return view(orderId);
        }

        int updated = jdbc.update("""
            UPDATE orders SET status = 'PAID', paid_at = ?, version = version + 1
            WHERE id = ? AND status = 'PENDING_PAYMENT'
            """, now, orderId);
        if (updated == 0) return view(orderId);
        jdbc.update("""
            INSERT INTO payment_records(order_id, merchant_payment_no, channel, channel_transaction_id,
              amount_cents, currency, status, confirmed_at, created_at)
            VALUES (?, ?, 'MOCK', ?, ?, 'CNY', 'SUCCESS', ?, ?)
            """, orderId, "MOCK-" + order.orderNo(), "MOCK-" + order.orderNo(), order.paid(), now, now);
        if (order.couponId() != null) {
            int used = jdbc.update("""
                UPDATE user_coupons SET status = 'USED'
                WHERE id = ? AND status = 'LOCKED' AND locked_order_id = ?
                """, order.couponId(), orderId);
            if (used == 0) throw new ResponseStatusException(HttpStatus.CONFLICT, "优惠券状态异常，请重新下单");
        }
        if (order.earned() > 0) {
            int credited = jdbc.update("""
                UPDATE member_accounts SET points = points + ?, version = version + 1 WHERE user_id = ?
                """, order.earned(), userId);
            if (credited == 0)
                throw new ResponseStatusException(HttpStatus.CONFLICT, "会员账户不存在，无法发放积分");
            long balance = jdbc.queryForObject("SELECT points FROM member_accounts WHERE user_id = ?",
                Long.class, userId);
            jdbc.update("""
                INSERT INTO points_ledger(user_id, amount, balance_after, business_type, business_id,
                  idempotency_key, created_at) VALUES (?, ?, ?, 'ORDER_EARN', ?, ?, ?)
                """, userId, order.earned(), balance, order.orderNo(), "order:" + orderId + ":earn", now);
        }
        return view(orderId);
    }

    public List<OrderView> listMine(long userId) {
        return listOrders("WHERE o.user_id = ?", userId, 50);
    }

    public List<OrderView> listAll() {
        return listOrders("WHERE 1 = 1", null, 100);
    }

    @Transactional
    public OrderView advance(long orderId) {
        var rows = jdbc.query("SELECT status FROM orders WHERE id = ?", (rs, row) -> rs.getString("status"),
            orderId);
        if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "订单不存在");
        String current = rows.getFirst();
        String next = switch (current) {
            case "PAID" -> "PREPARING";
            case "PREPARING" -> "READY";
            case "READY" -> "COMPLETED";
            default -> throw new ResponseStatusException(HttpStatus.CONFLICT, "当前订单状态不能继续推进");
        };
        int updated = jdbc.update("UPDATE orders SET status = ?, version = version + 1 WHERE id = ? AND status = ?",
            next, orderId, current);
        if (updated == 0) throw new ResponseStatusException(HttpStatus.CONFLICT, "订单状态已变化，请刷新后重试");
        return view(orderId);
    }

    public Stats stats() {
        long revenue = jdbc.queryForObject("""
            SELECT COALESCE(SUM(paid_cents), 0) FROM orders
            WHERE status IN ('PAID', 'PREPARING', 'READY', 'COMPLETED')
            """, Long.class);
        long count = jdbc.queryForObject("SELECT COUNT(*) FROM orders WHERE status <> 'CANCELLED'", Long.class);
        long active = jdbc.queryForObject("""
            SELECT COUNT(*) FROM orders WHERE status IN ('PAID', 'PREPARING', 'READY')
            """, Long.class);
        long completed = jdbc.queryForObject("SELECT COUNT(*) FROM orders WHERE status = 'COMPLETED'", Long.class);
        long cancelled = jdbc.queryForObject("SELECT COUNT(*) FROM orders WHERE status = 'CANCELLED'", Long.class);
        long discount = jdbc.queryForObject("""
            SELECT COALESCE(SUM(discount_cents), 0) FROM orders
            WHERE status IN ('PAID', 'PREPARING', 'READY', 'COMPLETED')
            """, Long.class);

        ZoneId zone = ZoneId.of("Asia/Shanghai");
        LocalDate today = LocalDate.now(zone);
        Timestamp dayStart = Timestamp.from(today.atStartOfDay(zone).toInstant());
        Timestamp dayEnd = Timestamp.from(today.plusDays(1).atStartOfDay(zone).toInstant());
        long todayRevenue = jdbc.queryForObject("""
            SELECT COALESCE(SUM(paid_cents), 0) FROM orders
            WHERE paid_at >= ? AND paid_at < ? AND status IN ('PAID', 'PREPARING', 'READY', 'COMPLETED')
            """, Long.class, dayStart, dayEnd);
        long todayOrders = jdbc.queryForObject("""
            SELECT COUNT(*) FROM orders WHERE created_at >= ? AND created_at < ? AND status <> 'CANCELLED'
            """, Long.class, dayStart, dayEnd);

        Map<String, Long> statusCounts = new LinkedHashMap<>();
        for (String status : List.of("PENDING_PAYMENT", "PAID", "PREPARING", "READY", "COMPLETED", "CANCELLED"))
            statusCounts.put(status, 0L);
        jdbc.query("SELECT status, COUNT(*) AS total FROM orders GROUP BY status", rs -> {
            statusCounts.put(rs.getString("status"), rs.getLong("total"));
        });
        return new Stats(revenue, count, active, todayRevenue, todayOrders, completed, cancelled, discount,
            statusCounts);
    }

    private VariantRow loadVariant(long productId, long variantId) {
        var rows = jdbc.query("""
            SELECT v.id AS id, p.id AS product_id, p.name AS product_name, p.status,
                   v.name AS variant_name, v.price_cents, v.available
            FROM product_variants v JOIN products p ON p.id = v.product_id
            WHERE v.id = ? AND p.id = ?
            """, (rs, row) -> new VariantRow(rs.getLong("id"), rs.getString("product_name"),
            rs.getLong("product_id"), rs.getString("variant_name"), rs.getLong("price_cents"),
            rs.getString("status"), rs.getBoolean("available")), variantId, productId);
        if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "饮品或规格不存在");
        return rows.getFirst();
    }

    private List<OptionRow> selectOptions(long productId, List<Long> optionIds) {
        List<OptionRow> available = jdbc.query("""
            SELECT id, group_name, name, price_cents FROM product_options WHERE product_id = ? ORDER BY id
            """, (rs, row) -> new OptionRow(rs.getLong("id"), rs.getString("group_name"),
            rs.getString("name"), rs.getLong("price_cents")), productId);
        List<OptionRow> selected = new ArrayList<>();
        Set<String> groups = new HashSet<>();
        for (Long id : optionIds) {
            OptionRow option = available.stream().filter(value -> value.id() == id).findFirst().orElse(null);
            if (option == null)
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "所选规格不属于该饮品");
            if (!groups.add(option.group()))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "同一规格组只能选择一项");
            selected.add(option);
        }
        return selected;
    }

    private CouponRow loadCoupon(long userId, long couponId) {
        var rows = jdbc.query("""
            SELECT id, name_snapshot, discount_cents, minimum_cents, status, expires_at
            FROM user_coupons WHERE id = ? AND user_id = ?
            """, (rs, row) -> new CouponRow(rs.getLong("id"), rs.getString("name_snapshot"),
            rs.getLong("discount_cents"), rs.getLong("minimum_cents"), rs.getString("status"),
            rs.getTimestamp("expires_at").getTime()), couponId, userId);
        if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "优惠券不存在");
        return rows.getFirst();
    }

    private void cancelPending(long orderId, Long couponId, Timestamp now) {
        jdbc.update("""
            UPDATE orders SET status = 'CANCELLED', version = version + 1
            WHERE id = ? AND status = 'PENDING_PAYMENT'
            """, orderId);
        if (couponId != null) {
            jdbc.update("""
                UPDATE user_coupons
                SET status = CASE WHEN expires_at > ? THEN 'AVAILABLE' ELSE 'EXPIRED' END,
                    locked_order_id = NULL
                WHERE id = ? AND status = 'LOCKED' AND locked_order_id = ?
                """, now, couponId, orderId);
        }
    }

    private long findOrderIdByRequest(long userId, String requestId) {
        var ids = jdbc.query("SELECT id FROM orders WHERE user_id = ? AND request_id = ?",
            (rs, row) -> rs.getLong("id"), userId, requestId);
        return ids.isEmpty() ? -1 : ids.getFirst();
    }

    private List<OrderView> listOrders(String condition, Object value, int limit) {
        String sql = "SELECT o.id FROM orders o JOIN users u ON u.id = o.user_id " + condition
            + " ORDER BY o.created_at DESC, o.id DESC LIMIT " + limit;
        List<Long> ids = value == null
            ? jdbc.query(sql, (rs, row) -> rs.getLong("id"))
            : jdbc.query(sql, (rs, row) -> rs.getLong("id"), value);
        return ids.stream().map(this::view).toList();
    }

    private OrderView view(long orderId) {
        var rows = jdbc.query("""
            SELECT o.id, o.order_no, o.pickup_code, o.status, o.total_cents, o.discount_cents, o.paid_cents,
                   o.earned_points, o.created_at, u.display_name
            FROM orders o JOIN users u ON u.id = o.user_id WHERE o.id = ?
            """, (rs, row) -> new OrderView(rs.getLong("id"), rs.getString("order_no"),
            rs.getString("pickup_code"), rs.getString("status"), rs.getLong("total_cents"),
            rs.getLong("discount_cents"), rs.getLong("paid_cents"), rs.getLong("earned_points"),
            rs.getTimestamp("created_at").getTime(), List.of(), rs.getString("display_name")), orderId);
        if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "订单不存在");
        OrderView base = rows.getFirst();
        List<ItemView> items = jdbc.query("""
            SELECT product_id, variant_id, name_snapshot, spec_snapshot, unit_price_cents, quantity
            FROM order_items WHERE order_id = ? ORDER BY id
            """, (rs, row) -> {
            String raw = rs.getString("spec_snapshot");
            SpecSnapshot snapshot = readSpec(raw);
            return new ItemView(rs.getLong("product_id"), rs.getLong("variant_id"), snapshot.optionIds(),
                rs.getString("name_snapshot"), snapshot.text(), rs.getLong("unit_price_cents"),
                rs.getInt("quantity"));
        }, orderId);
        return new OrderView(base.id(), base.orderNo(), base.pickupCode(), base.status(), base.total(),
            base.discount(), base.paid(), base.earned(), base.createdAt(), items, base.customer());
    }

    private record SpecSnapshot(String text, List<Long> optionIds) {}

    private SpecSnapshot readSpec(String raw) {
        try {
            JsonNode node = json.readTree(raw);
            String variant = node.path("variant").asText("");
            List<String> names = new ArrayList<>();
            node.path("options").forEach(value -> names.add(value.asText()));
            List<Long> ids = new ArrayList<>();
            node.path("optionIds").forEach(value -> ids.add(value.asLong()));
            String text = String.join(" / ", Stream.concat(Stream.of(variant), names.stream())
                .filter(value -> !value.isBlank()).toList());
            return new SpecSnapshot(text, ids);
        } catch (Exception error) {
            return new SpecSnapshot("", List.of());
        }
    }

    private static int groupOrder(String group) {
        return switch (group) {
            case "温度" -> 0;
            case "甜度" -> 1;
            case "加料" -> 2;
            default -> 3;
        };
    }

    private static String nextOrderNo() {
        return "CH" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyMMddHHmmssSSS"))
            + ThreadLocalRandom.current().nextInt(100, 1000);
    }

    /** H2 会把带默认值的列也放进返回结果，这里取第一个数字型主键。 */
    private static long generatedId(GeneratedKeyHolder keys) {
        for (Object value : keys.getKeys().values())
            if (value instanceof Number number) return number.longValue();
        throw new IllegalStateException("未能获取订单主键");
    }
}
