package com.bob.ebookstore.dto;

import com.bob.ebookstore.entity.PaymentMethod;
import com.bob.ebookstore.entity.PaymentStatus;
import java.math.BigDecimal;
import java.time.Instant;

public record PaymentResponse(
        Long id,
        Long orderId,
        PaymentMethod method,
        BigDecimal amount,
        String currency,
        PaymentStatus status,
        String gatewayTxnId,
        String cardLast4,
        String failureReason,
        Instant paidAt,
        Instant createdAt) {
}
