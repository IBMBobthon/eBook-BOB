package com.bob.ebookstore.exception;

import org.springframework.http.HttpStatus;

/** 422: a business rule forbids the action (for example the 48 hour cancellation window). */
public class BusinessRuleException extends ApiException {

    public BusinessRuleException(String message) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, message);
    }
}
