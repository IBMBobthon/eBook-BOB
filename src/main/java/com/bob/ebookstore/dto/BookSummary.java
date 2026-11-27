package com.bob.ebookstore.dto;

import java.math.BigDecimal;
import java.util.List;

public record BookSummary(
        Long id,
        String isbn,
        String title,
        List<AuthorSummary> authors,
        Long categoryId,
        String coverUrl,
        BigDecimal mrp,
        BigDecimal salePrice,
        BigDecimal avgRating,
        int ratingCount,
        boolean inStock) {
}
