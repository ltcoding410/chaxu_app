package com.chaxu.ordering;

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
@RequestMapping("/api/orders")
public class OrderController {
    private final OrderService orders;

    public OrderController(OrderService orders) { this.orders = orders; }

    @PostMapping
    public ApiResponse<OrderService.OrderView> create(Authentication auth,
                                                      @Valid @RequestBody OrderContracts.Create body) {
        return ApiResponse.ok(orders.create(userId(auth), body));
    }

    @PostMapping("/{id}/mock-payment")
    public ApiResponse<OrderService.OrderView> mockPay(Authentication auth, @PathVariable long id) {
        return ApiResponse.ok(orders.mockPay(userId(auth), id));
    }

    @GetMapping
    public ApiResponse<List<OrderService.OrderView>> mine(Authentication auth) {
        return ApiResponse.ok(orders.listMine(userId(auth)));
    }

    static long userId(Authentication auth) {
        if (auth != null && auth.getPrincipal() instanceof AuthService.Account account) return account.id();
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "请先登录");
    }
}
