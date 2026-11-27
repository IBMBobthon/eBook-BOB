package com.bob.ebookstore.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record CartResponse(
        @Schema(description = "Absent when the cart is empty and not yet created") Long id,
        List<CartItemResponse> items,
        @Schema(description = "Total quantity of all items") int itemCount,
        BigDecimal subtotal,
        Instant updatedAt) {
}
