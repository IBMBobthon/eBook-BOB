package com.bob.ebookstore.exception;

import org.springframework.http.HttpStatus;

/** 409: the request conflicts with the current state (duplicate, stock, wrong order status). */
public class ConflictException extends ApiException {

    public ConflictException(String message) {
        super(HttpStatus.CONFLICT, message);
    }
}
