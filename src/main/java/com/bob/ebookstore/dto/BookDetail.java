package com.bob.ebookstore.dto;

import com.bob.ebookstore.entity.BookFormat;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** All BookSummary fields plus the detail fields (flattened, as in the BookDetail schema). */
public record BookDetail(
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
        String description,
        CategorySummary category,
        String publisher,
        String language,
        BookFormat format,
        Integer pages,
        LocalDate publishedOn,
        int stockQty) {
}
