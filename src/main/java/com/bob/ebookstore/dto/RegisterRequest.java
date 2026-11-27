package com.bob.ebookstore.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank @Size(max = 255)
        @Email(regexp = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]{2,}$", message = "must be a well-formed email address")
        @Schema(example = "asha.rao@example.com")
        String email,

        @NotBlank @Size(min = 8, max = 72)
        @Schema(example = "S3cure#Pass1", format = "password", description = "At least 8 characters")
        String password,

        @NotBlank @Size(max = 100) @Schema(example = "Asha") String firstName,

        @Size(max = 100) @Schema(example = "Rao") String lastName,

        @Pattern(regexp = "^\\+?[0-9]{7,15}$", message = "must be 7 to 15 digits, optionally starting with +")
        @Schema(example = "+919800000001")
        String phone) {
}
