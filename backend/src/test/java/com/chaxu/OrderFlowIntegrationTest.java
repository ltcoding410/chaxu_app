package com.chaxu;

import com.chaxu.catalog.CatalogService;
import com.chaxu.coupon.CouponContracts;
import com.chaxu.coupon.CouponService;
import com.chaxu.membership.MembershipService;
import com.chaxu.ordering.OrderContracts;
import com.chaxu.ordering.OrderService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:business;MODE=MySQL;DB_CLOSE_DELAY=-1", "spring.datasource.username=sa",
    "spring.datasource.password=", "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.flyway.enabled=false", "spring.sql.init.mode=always",
    "spring.sql.init.schema-locations=classpath:business-schema.sql"
})
class OrderFlowIntegrationTest {
    @Autowired OrderService orders;
    @Autowired CouponService coupons;
    @Autowired MembershipService membership;
    @Autowired CatalogService catalog;
    @Autowired JdbcTemplate jdbc;

    private static final OrderContracts.Item JASMINE =
        new OrderContracts.Item(1, 11, List.of(101L, 106L, 110L), 1);

    @Test
    void createPayEarnRedeemAndStaffFlow() {
        OrderService.OrderView first = orders.create(1,
            new OrderContracts.Create("req-1", List.of(JASMINE), null));
        assertEquals("PENDING_PAYMENT", first.status());
        assertEquals(2000, first.total());
        assertEquals(0, first.discount());
        assertEquals(2000, first.paid());
        assertEquals(20, first.earned());
        assertTrue(first.pickupCode().matches("A\\d{6}"));
        assertEquals("标准杯 / 正常冰 / 五分糖 / 珍珠", first.items().getFirst().spec());

        var paid = orders.mockPay(1, first.id());
        assertEquals("PAID", paid.status());
        assertEquals(270, membership.points(1).points());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM payment_records WHERE order_id = ?",
            Long.class, first.id()));
        assertTrue(membership.points(1).ledger().getFirst().label().contains("订单"));

        orders.mockPay(1, first.id());
        assertEquals(270, membership.points(1).points());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM payment_records WHERE order_id = ?",
            Long.class, first.id()));

        var redeemed = coupons.redeem(1, new CouponContracts.Redeem("redeem-1", 1));
        assertEquals(170, redeemed.points());
        assertEquals("AVAILABLE", redeemed.coupon().status());
        assertEquals(99, jdbc.queryForObject("SELECT remaining_stock FROM coupon_templates WHERE id = 1",
            Integer.class));
        var repeated = coupons.redeem(1, new CouponContracts.Redeem("redeem-1", 1));
        assertEquals(redeemed.coupon().id(), repeated.coupon().id());
        assertEquals(170, membership.points(1).points());

        OrderService.OrderView second = orders.create(1,
            new OrderContracts.Create("req-2", List.of(JASMINE), redeemed.coupon().id()));
        assertEquals(2000, second.total());
        assertEquals(500, second.discount());
        assertEquals(1500, second.paid());
        assertEquals(15, second.earned());
        assertEquals("LOCKED", jdbc.queryForObject("SELECT status FROM user_coupons WHERE id = ?",
            String.class, redeemed.coupon().id()));

        orders.mockPay(1, second.id());
        assertEquals(185, membership.points(1).points());
        assertEquals("USED", jdbc.queryForObject("SELECT status FROM user_coupons WHERE id = ?",
            String.class, redeemed.coupon().id()));

        assertEquals("PREPARING", orders.advance(second.id()).status());
        assertEquals("READY", orders.advance(second.id()).status());
        assertEquals("COMPLETED", orders.advance(second.id()).status());
        assertThrows(ResponseStatusException.class, () -> orders.advance(second.id()));

        var stats = orders.stats();
        assertEquals(3500, stats.revenue());
        assertEquals(2, stats.orderCount());
        assertEquals(1, stats.activeCount());
        assertEquals(1, stats.completedCount());
        assertEquals(0, stats.cancelledCount());
        assertEquals(500, stats.discountTotal());
        assertEquals(1, stats.statusCounts().get("PAID"));
        assertEquals(1, stats.statusCounts().get("COMPLETED"));

        catalog.setAvailable(1, false);
        assertFalse(catalog.products().stream().filter(product -> product.id() == 1).findFirst()
            .orElseThrow().available());
        assertThrows(ResponseStatusException.class, () -> orders.create(1,
            new OrderContracts.Create("req-3", List.of(JASMINE), null)));
    }
}
