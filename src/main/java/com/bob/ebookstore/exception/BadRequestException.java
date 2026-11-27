package com.bob.ebookstore.exception;

import org.springframework.http.HttpStatus;

/** 400: the request is well formed JSON but semantically invalid. */
public class BadRequestException extends ApiException {

    public BadRequestException(String message) {
        super(HttpStatus.BAD_REQUEST, message);
    }
}
