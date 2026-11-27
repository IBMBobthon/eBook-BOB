package com.bob.ebookstore.exception;

import org.springframework.http.HttpStatus;

/** 401 for credentials that are not Spring Security authentication failures (for example a refresh token). */
public class UnauthorizedException extends ApiException {

    public UnauthorizedException(String message) {
        super(HttpStatus.UNAUTHORIZED, message);
    }

    /** One message for unknown, expired, used and revoked tokens, so a caller learns nothing about them. */
    public static UnauthorizedException invalidRefreshToken() {
        return new UnauthorizedException("Invalid or expired refresh token");
    }
}
