package com.bob.ebookstore.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.List;

/** All BookSummary fields plus the recommendation score and reason (flattened). */
public record RelatedBook(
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
        boolean inStock,
        @Schema(description = "Recommendation score, higher is a better match", example = "0.82") BigDecimal score,
        @Schema(example = "CO_PURCHASE") String reason) {
}
