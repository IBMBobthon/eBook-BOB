package com.bob.ebookstore.service.payment;

import com.bob.ebookstore.entity.PaymentMethod;
import java.math.BigDecimal;

/**
 * Port to the external payment provider (Razorpay, Stripe ...). The application only ever handles
 * a single-use token produced by the provider's browser SDK, never card numbers or CVV.
 */
public interface PaymentGateway {

    ChargeResult charge(ChargeRequest request);

    /** Refunds a previous successful charge. Throws a RuntimeException when the provider refuses. */
    void refund(String gatewayTxnId, BigDecimal amount);

    record ChargeRequest(String orderNumber, PaymentMethod method, BigDecimal amount, String currency, String token) {
    }

    record ChargeResult(boolean success, String txnId, String cardLast4, String failureReason) {
    }
}
