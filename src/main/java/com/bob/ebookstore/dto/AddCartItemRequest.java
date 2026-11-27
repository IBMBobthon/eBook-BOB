package com.bob.ebookstore.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record AddCartItemRequest(
        @NotNull @Min(1) Long bookId,
        @NotNull @Min(1) @Max(20) Integer quantity) {
}
