package com.bob.ebookstore.exception;

import org.springframework.http.HttpStatus;

/** 404: the resource does not exist, or belongs to someone else. */
public class ResourceNotFoundException extends ApiException {

    public ResourceNotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, message);
    }

    public static ResourceNotFoundException of(String resource, Object id) {
        return new ResourceNotFoundException(resource + " " + id + " not found");
    }
}
