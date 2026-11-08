package com.chaxu.coupon;

import com.chaxu.auth.AuthService;
import com.chaxu.common.ApiResponse;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@Profile("mysql")
public class CouponController {
    private final CouponService coupons;

    public CouponController(CouponService coupons) { this.coupons = coupons; }

    @GetMapping("/api/coupon-templates")
    public ApiResponse<List<CouponService.Template>> templates() {
        return ApiResponse.ok(coupons.templates());
    }

    @GetMapping("/api/me/coupons")
    public ApiResponse<List<CouponService.Coupon>> mine(Authentication auth) {
        return ApiResponse.ok(coupons.myCoupons(userId(auth)));
    }

    @PostMapping("/api/coupon-redemptions")
    public ApiResponse<CouponService.RedeemResult> redeem(Authentication auth,
                                                          @Valid @RequestBody CouponContracts.Redeem body) {
        return ApiResponse.ok(coupons.redeem(userId(auth), body));
    }

    private static long userId(Authentication auth) {
        if (auth != null && auth.getPrincipal() instanceof AuthService.Account account) return account.id();
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "请先登录");
    }
}
