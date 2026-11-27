package com.bob.ebookstore.dto;

import com.bob.ebookstore.entity.OrderStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderResponse(
        Long id,
        @Schema(example = "EB-2026-000002") String orderNumber,
        OrderStatus status,
        List<OrderItemResponse> items,
        ShippingAddressDto shippingAddress,
        BigDecimal subtotal,
        BigDecimal discountAmount,
        BigDecimal taxAmount,
        BigDecimal shippingAmount,
        @Schema(description = "subtotal - discountAmount + taxAmount + shippingAmount") BigDecimal totalAmount,
        Instant placedAt,
        @Schema(description = "placedAt + 48 hours") Instant cancellableUntil,
        @Schema(description = "True when the order can still be cancelled right now") boolean cancellable,
        Instant cancelledAt,
        String cancelReason) {
}
