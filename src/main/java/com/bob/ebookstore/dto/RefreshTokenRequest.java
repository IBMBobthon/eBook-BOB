package com.bob.ebookstore.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RefreshTokenRequest(
        @Schema(description = "Refresh token received from login or from the previous refresh")
        @NotBlank @Size(max = 200) String refreshToken) {
}
