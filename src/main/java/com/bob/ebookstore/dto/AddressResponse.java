package com.bob.ebookstore.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

public record AddressResponse(
        Long id,
        String label,
        String fullName,
        String phone,
        String line1,
        String line2,
        String landmark,
        String city,
        String state,
        String postalCode,
        String countryCode,
        @JsonProperty("isDefault") @Schema(name = "isDefault") boolean defaultAddress,
        Instant createdAt,
        Instant updatedAt) {
}
