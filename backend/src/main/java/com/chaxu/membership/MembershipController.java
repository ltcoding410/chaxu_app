package com.chaxu.membership;

import com.chaxu.auth.AuthService;
import com.chaxu.common.ApiResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@Profile("mysql")
public class MembershipController {
    private final MembershipService membership;

    public MembershipController(MembershipService membership) { this.membership = membership; }

    @GetMapping("/api/me/points")
    public ApiResponse<MembershipService.Points> points(Authentication auth) {
        if (auth == null || !(auth.getPrincipal() instanceof AuthService.Account account))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "请先登录");
        return ApiResponse.ok(membership.points(account.id()));
    }
}
