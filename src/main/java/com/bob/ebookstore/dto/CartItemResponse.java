package com.bob.ebookstore.dto;

import java.math.BigDecimal;

public record CartItemResponse(
        Long id,
        BookSummary book,
        int quantity,
        BigDecimal unitPrice,
        BigDecimal lineTotal) {
}
