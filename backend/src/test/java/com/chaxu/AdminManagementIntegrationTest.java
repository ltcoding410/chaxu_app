package com.chaxu;

import com.chaxu.catalog.CatalogService;
import com.chaxu.coupon.CouponContracts;
import com.chaxu.coupon.CouponService;
import com.chaxu.ordering.OrderService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:admin-management;MODE=MySQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.username=sa", "spring.datasource.password=",
    "spring.datasource.driver-class-name=org.h2.Driver", "spring.flyway.enabled=false",
    "spring.sql.init.mode=always", "spring.sql.init.schema-locations=classpath:business-schema.sql"
})
class AdminManagementIntegrationTest {
    @Autowired CouponService coupons;
    @Autowired CatalogService catalog;
    @Autowired OrderService orders;

    @Test
    void managesCouponTemplates() {
        CouponService.AdminTemplate created = coupons.createTemplate(
            new CouponContracts.TemplateInput("门店测试券", 50, 300, 1000, 7, 2, 10, true));
        assertTrue(created.enabled());
        assertEquals(10, created.remainingStock());
        assertEquals(0, created.issuedCount());
        assertEquals(0, created.usedCount());

        CouponService.AdminTemplate updated = coupons.updateTemplate(created.id(),
            new CouponContracts.TemplateInput("门店测试券 · 改", 80, 500, 2000, 14, 4, 6, false));
        assertEquals("门店测试券 · 改", updated.name());
        assertEquals(500, updated.discount());
        assertFalse(updated.enabled());
        assertTrue(coupons.allTemplates().stream().anyMatch(template -> template.id() == created.id()));

        assertTrue(coupons.setEnabled(created.id(), true).enabled());
        assertThrows(ResponseStatusException.class, () -> coupons.createTemplate(
            new CouponContracts.TemplateInput("门槛过低", 100, 500, 400, 30, 3, 1, true)));
        assertThrows(ResponseStatusException.class, () -> coupons.updateTemplate(999999L,
            new CouponContracts.TemplateInput("不存在", 100, 500, 2000, 30, 3, 1, true)));
    }

    @Test
    void switchesAllProductsAndSummarisesOrders() {
        catalog.setAllAvailable(false);
        assertTrue(catalog.products().stream().noneMatch(CatalogService.Product::available));
        catalog.setAllAvailable(true);
        assertTrue(catalog.products().stream().allMatch(CatalogService.Product::available));

        OrderService.Stats stats = orders.stats();
        assertEquals(0, stats.orderCount());
        assertEquals(0, stats.activeCount());
        assertEquals(6, stats.statusCounts().size());
        assertEquals(0, stats.statusCounts().get("COMPLETED"));
    }
}
