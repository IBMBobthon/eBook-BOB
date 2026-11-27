package com.bob.ebookstore.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record CreateOrderRequest(
        @NotNull @Positive
        @Schema(description = "Delivery address, must belong to the user", example = "1")
        Long addressId) {
}
