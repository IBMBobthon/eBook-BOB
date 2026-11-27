package com.bob.ebookstore.dto;

/** Allowed values of the {@code sort} query parameter (lower case, exactly as in the API contract). */
@SuppressWarnings("checkstyle:TypeName")
public enum BookSort {
    relevance, price_asc, price_desc, rating_desc, newest, bestselling
}
