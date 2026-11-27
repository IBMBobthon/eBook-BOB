package com.bob.ebookstore.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record AuthResponse(
        @Schema(description = "JWT, sent on later requests as the header: Authorization: Bearer <token>")
        String accessToken,
        @Schema(example = "Bearer") String tokenType,
        @Schema(description = "Access token lifetime in seconds", example = "900") long expiresIn,
        @Schema(description = "Opaque single-use token for POST /auth/refresh; keep it secret")
        String refreshToken,
        @Schema(description = "Refresh token lifetime in seconds", example = "1209600") long refreshExpiresIn,
        UserProfile user) {
}
