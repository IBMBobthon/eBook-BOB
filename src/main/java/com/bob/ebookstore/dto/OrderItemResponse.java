package com.bob.ebookstore.dto;

import java.math.BigDecimal;

public record OrderItemResponse(
        Long id,
        Long bookId,
        String title,
        BigDecimal unitPrice,
        int quantity,
        BigDecimal lineTotal) {
}
