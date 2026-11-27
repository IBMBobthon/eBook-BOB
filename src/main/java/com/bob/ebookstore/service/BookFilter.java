package com.bob.ebookstore.service;

import java.math.BigDecimal;

/** Optional filters of the book list. Null means "do not filter". */
public record BookFilter(
        Long categoryId,
        Long authorId,
        String publisher,
        String language,
        BigDecimal minPrice,
        BigDecimal maxPrice) {
}
