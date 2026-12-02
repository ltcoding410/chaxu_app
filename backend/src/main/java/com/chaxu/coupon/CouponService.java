package com.chaxu.coupon;

import com.chaxu.membership.MembershipService;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** 券模板、积分兑换与个人券；兑换在一个本地事务内完成并保证幂等。 */
@Service
public class CouponService {
    public record Template(long id, String name, long pointsCost, long discount, long minimum, int validDays,
                           int perUserLimit, int remainingStock) {}

    public record Coupon(long id, long templateId, String name, long discount, long minimum, String status,
                         long expiresAt) {}

    public record AdminTemplate(long id, String name, long pointsCost, long discount, long minimum, int validDays,
                                int perUserLimit, int remainingStock, boolean enabled, Long startsAt, Long endsAt,
                                long issuedCount, long usedCount, long availableCount) {}

    public record RedeemResult(Coupon coupon, long points) {}

    private record TemplateRow(long id, String name, long pointsCost, long discount, long minimum, int validDays,
                               int perUserLimit, int stock, boolean enabled, Timestamp startsAt,
                               Timestamp endsAt) {}

    private final JdbcTemplate jdbc;
    private final MembershipService membership;

    public CouponService(JdbcTemplate jdbc, MembershipService membership) {
        this.jdbc = jdbc;
        this.membership = membership;
    }

    public List<Template> templates() {
        return jdbc.query("""
            SELECT id, name, points_cost, discount_cents, minimum_cents, valid_days, per_user_limit,
                   remaining_stock FROM coupon_templates
            WHERE enabled = TRUE AND remaining_stock > 0 ORDER BY points_cost, id
            """, (rs, row) -> new Template(rs.getLong("id"), rs.getString("name"),
            rs.getLong("points_cost"), rs.getLong("discount_cents"), rs.getLong("minimum_cents"),
            rs.getInt("valid_days"), rs.getInt("per_user_limit"), rs.getInt("remaining_stock")));
    }

    public List<AdminTemplate> allTemplates() {
        return adminTemplates("");
    }

    @Transactional
    public AdminTemplate createTemplate(CouponContracts.TemplateInput body) {
        validate(body);
        long id = insertKey("""
            INSERT INTO coupon_templates(name, points_cost, discount_cents, minimum_cents, valid_days,
              remaining_stock, per_user_limit, enabled, starts_at, ends_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, NULL, NULL)
            """, body.name().trim(), body.pointsCost(), body.discount(), body.minimum(), body.validDays(),
            body.remainingStock(), body.perUserLimit(), body.enabled() == null || body.enabled());
        return adminTemplate(id);
    }

    @Transactional
    public AdminTemplate updateTemplate(long id, CouponContracts.TemplateInput body) {
        validate(body);
        int updated = jdbc.update("""
            UPDATE coupon_templates SET name = ?, points_cost = ?, discount_cents = ?, minimum_cents = ?,
              valid_days = ?, remaining_stock = ?, per_user_limit = ?, enabled = ?
            WHERE id = ?
            """, body.name().trim(), body.pointsCost(), body.discount(), body.minimum(), body.validDays(),
            body.remainingStock(), body.perUserLimit(), body.enabled() == null || body.enabled(), id);
        if (updated == 0) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "优惠券模板不存在");
        return adminTemplate(id);
    }

    @Transactional
    public AdminTemplate setEnabled(long id, boolean enabled) {
        int updated = jdbc.update("UPDATE coupon_templates SET enabled = ? WHERE id = ?", enabled, id);
        if (updated == 0) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "优惠券模板不存在");
        return adminTemplate(id);
    }

    public List<Coupon> myCoupons(long userId) {
        Timestamp now = Timestamp.from(Instant.now());
        return jdbc.query("""
            SELECT id, template_id, name_snapshot, discount_cents, minimum_cents, status, expires_at
            FROM user_coupons WHERE user_id = ? ORDER BY created_at DESC, id DESC
            """, (rs, row) -> mapCoupon(rs.getLong("id"), rs.getLong("template_id"),
            rs.getString("name_snapshot"), rs.getLong("discount_cents"), rs.getLong("minimum_cents"),
            rs.getString("status"), rs.getTimestamp("expires_at").getTime(), now), userId);
    }

    @Transactional
    public RedeemResult redeem(long userId, CouponContracts.Redeem body) {
        var existing = jdbc.query("SELECT coupon_id FROM coupon_redemptions WHERE user_id = ? AND request_id = ?",
            (rs, row) -> rs.getLong("coupon_id"), userId, body.requestId());
        if (!existing.isEmpty())
            return new RedeemResult(coupon(existing.getFirst(), userId), membership.points(userId).points());

        Timestamp now = Timestamp.from(Instant.now());
        var templates = jdbc.query("""
            SELECT id, name, points_cost, discount_cents, minimum_cents, valid_days, per_user_limit,
                   remaining_stock, enabled, starts_at, ends_at
            FROM coupon_templates WHERE id = ? FOR UPDATE
            """, (rs, row) -> new TemplateRow(rs.getLong("id"), rs.getString("name"),
            rs.getLong("points_cost"), rs.getLong("discount_cents"), rs.getLong("minimum_cents"),
            rs.getInt("valid_days"), rs.getInt("per_user_limit"), rs.getInt("remaining_stock"),
            rs.getBoolean("enabled"), rs.getTimestamp("starts_at"), rs.getTimestamp("ends_at")),
            body.templateId());
        if (templates.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "优惠券模板不存在");
        TemplateRow template = templates.getFirst();
        if (!template.enabled()) throw new ResponseStatusException(HttpStatus.CONFLICT, "该优惠券暂不可兑换");
        if (template.startsAt() != null && template.startsAt().after(now))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "该优惠券尚未开始兑换");
        if (template.endsAt() != null && template.endsAt().before(now))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "该优惠券已结束兑换");
        if (template.stock() <= 0) throw new ResponseStatusException(HttpStatus.CONFLICT, "优惠券已兑完");

        var quotas = jdbc.query("""
            SELECT redeemed_count FROM coupon_user_quotas WHERE user_id = ? AND template_id = ? FOR UPDATE
            """, (rs, row) -> rs.getInt("redeemed_count"), userId, template.id());
        int redeemed = quotas.isEmpty() ? 0 : quotas.getFirst();
        if (redeemed >= template.perUserLimit())
            throw new ResponseStatusException(HttpStatus.CONFLICT, "每种优惠券最多兑换 " + template.perUserLimit() + " 张");

        int deducted = jdbc.update("""
            UPDATE member_accounts SET points = points - ?, version = version + 1
            WHERE user_id = ? AND points >= ?
            """, template.pointsCost(), userId, template.pointsCost());
        if (deducted == 0) throw new ResponseStatusException(HttpStatus.CONFLICT, "积分不足，再喝一杯好茶积攒积分吧");
        long balance = jdbc.queryForObject("SELECT points FROM member_accounts WHERE user_id = ?",
            Long.class, userId);
        String ledgerKey = "redeem:" + userId + ":" + body.requestId();
        long ledgerId = insertKey("""
            INSERT INTO points_ledger(user_id, amount, balance_after, business_type, business_id,
              idempotency_key, created_at) VALUES (?, ?, ?, 'REDEEM', ?, ?, ?)
            """, userId, -template.pointsCost(), balance, truncate(template.name()), ledgerKey, now);

        Timestamp expiresAt = Timestamp.from(now.toInstant().plus(template.validDays(), ChronoUnit.DAYS));
        long couponId = insertKey("""
            INSERT INTO user_coupons(user_id, template_id, name_snapshot, discount_cents, minimum_cents,
              status, expires_at, created_at) VALUES (?, ?, ?, ?, ?, 'AVAILABLE', ?, ?)
            """, userId, template.id(), template.name(), template.discount(), template.minimum(), expiresAt,
            now);
        int stock = jdbc.update("""
            UPDATE coupon_templates SET remaining_stock = remaining_stock - 1
            WHERE id = ? AND remaining_stock > 0
            """, template.id());
        if (stock == 0) throw new ResponseStatusException(HttpStatus.CONFLICT, "优惠券已兑完");
        if (quotas.isEmpty()) {
            try {
                jdbc.update("INSERT INTO coupon_user_quotas(user_id, template_id, redeemed_count) VALUES (?, ?, 1)",
                    userId, template.id());
            } catch (DuplicateKeyException error) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "兑换请求重复，请刷新后重试");
            }
        } else {
            jdbc.update("""
                UPDATE coupon_user_quotas SET redeemed_count = redeemed_count + 1
                WHERE user_id = ? AND template_id = ?
                """, userId, template.id());
        }
        try {
            jdbc.update("""
                INSERT INTO coupon_redemptions(user_id, request_id, template_id, coupon_id, ledger_id, created_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """, userId, body.requestId(), template.id(), couponId, ledgerId, now);
        } catch (DuplicateKeyException error) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "兑换请求重复，请刷新后重试");
        }
        return new RedeemResult(coupon(couponId, userId), balance);
    }

    private List<AdminTemplate> adminTemplates(String where, Object... args) {
        Object[] params = new Object[args.length + 1];
        params[0] = Timestamp.from(Instant.now());
        System.arraycopy(args, 0, params, 1, args.length);
        return jdbc.query("""
            SELECT t.id, t.name, t.points_cost, t.discount_cents, t.minimum_cents, t.valid_days,
                   t.per_user_limit, t.remaining_stock, t.enabled, t.starts_at, t.ends_at,
                   (SELECT COUNT(*) FROM user_coupons c WHERE c.template_id = t.id) AS issued_count,
                   (SELECT COUNT(*) FROM user_coupons c WHERE c.template_id = t.id AND c.status = 'USED')
                     AS used_count,
                   (SELECT COUNT(*) FROM user_coupons c
                    WHERE c.template_id = t.id AND c.status = 'AVAILABLE' AND c.expires_at > ?)
                     AS available_count
            FROM coupon_templates t
            """ + where + " ORDER BY t.id DESC",
            (rs, row) -> mapAdminTemplate(rs), params);
    }

    private AdminTemplate adminTemplate(long id) {
        List<AdminTemplate> rows = adminTemplates(" WHERE t.id = ?", id);
        if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "优惠券模板不存在");
        return rows.getFirst();
    }

    private static AdminTemplate mapAdminTemplate(ResultSet rs) throws SQLException {
        Timestamp startsAt = rs.getTimestamp("starts_at");
        Timestamp endsAt = rs.getTimestamp("ends_at");
        return new AdminTemplate(rs.getLong("id"), rs.getString("name"), rs.getLong("points_cost"),
            rs.getLong("discount_cents"), rs.getLong("minimum_cents"), rs.getInt("valid_days"),
            rs.getInt("per_user_limit"), rs.getInt("remaining_stock"), rs.getBoolean("enabled"),
            startsAt == null ? null : startsAt.getTime(), endsAt == null ? null : endsAt.getTime(),
            rs.getLong("issued_count"), rs.getLong("used_count"), rs.getLong("available_count"));
    }

    private static void validate(CouponContracts.TemplateInput body) {
        if (body.minimum() < body.discount())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "使用门槛不能低于券面额");
    }

    private Coupon coupon(long couponId, long userId) {
        Timestamp now = Timestamp.from(Instant.now());
        var rows = jdbc.query("""
            SELECT id, template_id, name_snapshot, discount_cents, minimum_cents, status, expires_at
            FROM user_coupons WHERE id = ? AND user_id = ?
            """, (rs, row) -> mapCoupon(rs.getLong("id"), rs.getLong("template_id"),
            rs.getString("name_snapshot"), rs.getLong("discount_cents"), rs.getLong("minimum_cents"),
            rs.getString("status"), rs.getTimestamp("expires_at").getTime(), now), couponId, userId);
        if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "优惠券不存在");
        return rows.getFirst();
    }

    private static Coupon mapCoupon(long id, long templateId, String name, long discount, long minimum,
                                    String status, long expiresAt, Timestamp now) {
        String effective = status;
        if (("AVAILABLE".equals(status) || "LOCKED".equals(status)) && expiresAt <= now.getTime())
            effective = "EXPIRED";
        return new Coupon(id, templateId, name, discount, minimum, effective, expiresAt);
    }

    private long insertKey(String sql, Object... args) {
        var keys = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            for (int index = 0; index < args.length; index++) statement.setObject(index + 1, args[index]);
            return statement;
        }, keys);
        for (Object value : keys.getKeys().values())
            if (value instanceof Number number) return number.longValue();
        throw new IllegalStateException("未能获取自增主键");
    }

    private static String truncate(String value) {
        return value.length() <= 64 ? value : value.substring(0, 64);
    }
}
