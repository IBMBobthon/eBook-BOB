package com.bob.ebookstore.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record PaymentConfirmation(
        @Schema(example = "Your purchase of the following books is successful") String message,
        PaymentResponse payment,
        OrderResponse order) {
}
