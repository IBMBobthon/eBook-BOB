package com.bob.ebookstore.dto;

import com.bob.ebookstore.entity.PaymentMethod;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record ProcessPaymentRequest(
        @NotNull @Positive Long orderId,
        @NotNull PaymentMethod method,
        @NotBlank @Size(max = 200)
        @Schema(description = "Single-use token from the payment gateway. Never send card numbers or CVV.",
                example = "tok_visa_4242")
        String paymentToken) {
}
