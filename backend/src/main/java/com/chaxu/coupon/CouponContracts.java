package com.chaxu.coupon;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public final class CouponContracts {
    private CouponContracts() {}
    public enum Status { AVAILABLE, LOCKED, USED, EXPIRED }
    public record Redeem(@NotBlank @Size(max=64) String requestId, @Positive long templateId) {}

    public record TemplateInput(
        @NotBlank @Size(max = 120) String name,
        @Positive long pointsCost,
        @Positive long discount,
        @Min(0) long minimum,
        @Min(1) int validDays,
        @Min(1) int perUserLimit,
        @Min(0) int remainingStock,
        Boolean enabled) {}

    public record Enabled(@NotNull Boolean enabled) {}
}
