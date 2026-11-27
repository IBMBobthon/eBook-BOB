package com.bob.ebookstore.service.payment;

import com.bob.ebookstore.entity.PaymentMethod;
import java.math.BigDecimal;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Stand-in gateway for development and tests. Replace it with a real provider adapter.
 * <ul>
 *   <li>token starting with {@code tok_fail}: the charge is declined ("Card declined")</li>
 *   <li>any other token: the charge succeeds; for card methods a trailing 4 digit group
 *       (for example {@code tok_visa_4242}) is reported as the card's last four digits</li>
 * </ul>
 */
@Slf4j
@Component
public class MockPaymentGateway implements PaymentGateway {

    private static final Pattern TRAILING_DIGITS = Pattern.compile("(\\d{4})$");

    @Override
    public ChargeResult charge(ChargeRequest request) {
        String txnId = "txn_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        String token = request.token();
        boolean card = request.method() == PaymentMethod.CREDIT_CARD || request.method() == PaymentMethod.DEBIT_CARD;

        String last4 = null;
        if (card) {
            Matcher m = TRAILING_DIGITS.matcher(token);
            last4 = m.find() ? m.group(1) : null;
        }
        if (token.startsWith("tok_fail")) {
            log.info("Mock gateway declined charge of {} for order {}", request.amount(), request.orderNumber());
            return new ChargeResult(false, txnId, last4, "Card declined");
        }
        log.info("Mock gateway accepted charge of {} for order {}", request.amount(), request.orderNumber());
        return new ChargeResult(true, txnId, last4, null);
    }

    @Override
    public void refund(String gatewayTxnId, BigDecimal amount) {
        log.info("Mock gateway refunded {} for {}", amount, gatewayTxnId);
    }
}
