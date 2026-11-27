package com.bob.ebookstore.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AddressRequest(
        @Size(max = 30) @Schema(example = "Home") String label,
        @NotBlank @Size(max = 150) @Schema(example = "Asha Rao") String fullName,
        @NotBlank @Pattern(regexp = "^\\+?[0-9]{7,15}$", message = "must be 7 to 15 digits, optionally starting with +")
        @Schema(example = "+919800000001") String phone,
        @NotBlank @Size(max = 255) @Schema(example = "12 Lake View Road") String line1,
        @Size(max = 255) String line2,
        @Size(max = 255) String landmark,
        @NotBlank @Size(max = 100) @Schema(example = "Bengaluru") String city,
        @NotBlank @Size(max = 100) @Schema(example = "Karnataka") String state,
        @NotBlank @Size(max = 12) @Schema(example = "560001") String postalCode,
        @Pattern(regexp = "^[A-Z]{2}$", message = "must be a 2 letter upper case country code")
        @Schema(example = "IN", defaultValue = "IN") String countryCode,
        @JsonProperty("isDefault")
        @Schema(name = "isDefault", description = "Making an address the default clears the flag on the others. "
                + "When omitted on update the current value is kept.")
        Boolean defaultAddress) {
}
