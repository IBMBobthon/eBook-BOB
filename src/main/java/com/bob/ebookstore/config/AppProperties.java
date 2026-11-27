package com.bob.ebookstore.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Typed binding of the {@code app.*} properties. */
@Validated
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        @Valid @NotNull Jwt jwt,
        @Valid @NotNull OrderSettings order,
        @NotNull Cors cors) {

    public record Jwt(
            @NotBlank @Size(min = 32, message = "app.jwt.secret must be at least 32 characters") String secret,
            @Positive long expirationSeconds,
            @Positive long refreshExpirationSeconds) {
    }

    public record OrderSettings(
            @Positive int cancelWindowHours,
            @Positive int unpaidExpiryMinutes,
            @NotNull BigDecimal shippingFee,
            @NotNull BigDecimal freeShippingThreshold,
            @NotBlank String currency) {
    }

    public record Cors(List<String> allowedOrigins) {
    }
}
