package com.chaxu.admin;

import com.chaxu.catalog.CatalogService;
import com.chaxu.common.ApiResponse;
import com.chaxu.coupon.CouponContracts;
import com.chaxu.coupon.CouponService;
import com.chaxu.ordering.OrderService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.NoSuchElementException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
    public record Availability(@NotNull Boolean available) {}

    private final OrderService orders;
    private final CatalogService catalog;
    private final CouponService coupons;

    public AdminController(OrderService orders, CatalogService catalog, CouponService coupons) {
        this.orders = orders;
        this.catalog = catalog;
        this.coupons = coupons;
    }

    @GetMapping("/orders")
    public ApiResponse<List<OrderService.OrderView>> orders() {
        return ApiResponse.ok(orders.listAll());
    }

    @PostMapping("/orders/{id}/advance")
    public ApiResponse<OrderService.OrderView> advance(@PathVariable long id) {
        return ApiResponse.ok(orders.advance(id));
    }

    @GetMapping("/products")
    public ApiResponse<List<CatalogService.Product>> products() {
        return ApiResponse.ok(catalog.products());
    }

    @PostMapping("/products/{id}/availability")
    public ApiResponse<Boolean> availability(@PathVariable long id, @Valid @RequestBody Availability body) {
        try {
            catalog.setAvailable(id, body.available());
        } catch (NoSuchElementException error) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "商品不存在");
        }
        return ApiResponse.ok(body.available());
    }

    @PostMapping("/products/availability")
    public ApiResponse<Integer> availabilityAll(@Valid @RequestBody Availability body) {
        return ApiResponse.ok(catalog.setAllAvailable(body.available()));
    }

    @GetMapping("/stats")
    public ApiResponse<OrderService.Stats> stats() {
        return ApiResponse.ok(orders.stats());
    }

    @GetMapping("/coupons")
    public ApiResponse<List<CouponService.AdminTemplate>> coupons() {
        return ApiResponse.ok(coupons.allTemplates());
    }

    @PostMapping("/coupons")
    public ApiResponse<CouponService.AdminTemplate> createCoupon(
        @Valid @RequestBody CouponContracts.TemplateInput body) {
        return ApiResponse.ok(coupons.createTemplate(body));
    }

    @PostMapping("/coupons/{id}")
    public ApiResponse<CouponService.AdminTemplate> updateCoupon(
        @PathVariable long id, @Valid @RequestBody CouponContracts.TemplateInput body) {
        return ApiResponse.ok(coupons.updateTemplate(id, body));
    }

    @PostMapping("/coupons/{id}/enabled")
    public ApiResponse<CouponService.AdminTemplate> couponEnabled(
        @PathVariable long id, @Valid @RequestBody CouponContracts.Enabled body) {
        return ApiResponse.ok(coupons.setEnabled(id, body.enabled()));
    }
}
