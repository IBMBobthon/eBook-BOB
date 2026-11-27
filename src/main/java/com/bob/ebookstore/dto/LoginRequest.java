package com.bob.ebookstore.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @NotBlank @Email @Schema(example = "asha.rao@example.com") String email,
        @NotBlank @Schema(example = "Password@123", format = "password") String password) {
}
