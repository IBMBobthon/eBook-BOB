package com.bob.ebookstore.exception;

import org.springframework.http.HttpStatus;

/** Base class of all expected business errors; the status becomes the HTTP status. */
public class ApiException extends RuntimeException {

    private final HttpStatus status;

    public ApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
