package com.chaxu.membership;

import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
@Profile("mysql")
public class MembershipService {
    public record Ledger(long id, String label, long amount, long time) {}

    public record Points(long points, List<Ledger> ledger) {}

    private final JdbcTemplate jdbc;

    public MembershipService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public Points points(long userId) {
        var balances = jdbc.query("SELECT points FROM member_accounts WHERE user_id = ?",
            (rs, row) -> rs.getLong("points"), userId);
        long points = balances.isEmpty() ? 0 : balances.getFirst();
        List<Ledger> ledger = jdbc.query("""
            SELECT id, amount, business_type, business_id, created_at FROM points_ledger
            WHERE user_id = ? ORDER BY created_at DESC, id DESC LIMIT 50
            """, (rs, row) -> new Ledger(rs.getLong("id"),
            label(rs.getString("business_type"), rs.getString("business_id")),
            rs.getLong("amount"), rs.getTimestamp("created_at").getTime()), userId);
        return new Points(points, ledger);
    }

    private static String label(String type, String businessId) {
        if ("ORDER_EARN".equals(type)) return "订单 " + businessId + " 消费积分";
        if ("REDEEM".equals(type)) return "兑换「" + businessId + "」";
        if ("REFUND_REVERSAL".equals(type)) return "退款冲正";
        return "积分变动";
    }
}
