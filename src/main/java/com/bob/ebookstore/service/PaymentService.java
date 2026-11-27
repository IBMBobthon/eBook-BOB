package com.bob.ebookstore.service;

import com.bob.ebookstore.config.AppProperties;
import com.bob.ebookstore.dto.PaymentConfirmation;
import com.bob.ebookstore.dto.PaymentResponse;
import com.bob.ebookstore.dto.ProcessPaymentRequest;
import com.bob.ebookstore.entity.Order;
import com.bob.ebookstore.entity.OrderStatus;
import com.bob.ebookstore.entity.Payment;
import com.bob.ebookstore.entity.PaymentStatus;
import com.bob.ebookstore.exception.ConflictException;
import com.bob.ebookstore.exception.ResourceNotFoundException;
import com.bob.ebookstore.mapper.DtoMapper;
import com.bob.ebookstore.repository.OrderRepository;
import com.bob.ebookstore.repository.PaymentRepository;
import com.bob.ebookstore.service.payment.PaymentGateway;
import com.bob.ebookstore.service.payment.PaymentGateway.ChargeRequest;
import com.bob.ebookstore.service.payment.PaymentGateway.ChargeResult;
import java.time.Clock;
import java.time.Instant;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class PaymentService {

    private static final Set<OrderStatus> PAYABLE = Set.of(OrderStatus.PENDING_PAYMENT, OrderStatus.PAYMENT_FAILED);

    private final OrderRepository orders;
    private final PaymentRepository payments;
    private final PaymentGateway gateway;
    private final DtoMapper mapper;
    private final AppProperties props;
    private final Clock clock;

    /**
     * Charges the order. A declined payment is not an exception: it is stored as FAILED, the order moves to
     * PAYMENT_FAILED and can be paid again. The order row is locked, so two requests cannot both charge it.
     */
    public PaymentResponse process(Long userId, ProcessPaymentRequest request) {
        Order order = orders.findByIdAndUserForUpdate(request.orderId(), userId)
                .orElseThrow(() -> ResourceNotFoundException.of("Order", request.orderId()));
        if (!PAYABLE.contains(order.getStatus())) {
            throw new ConflictException("The order is not awaiting payment. Current status: " + order.getStatus());
        }

        Instant now = Instant.now(clock);
        Payment payment = new Payment();
        payment.setOrder(order);
        payment.setMethod(request.method());
        payment.setAmount(order.getTotalAmount());
        payment.setCurrency(props.order().currency());

        ChargeResult result = gateway.charge(new ChargeRequest(order.getOrderNumber(), request.method(),
                order.getTotalAmount(), payment.getCurrency(), request.paymentToken()));
        payment.setGatewayTxnId(result.txnId());
        payment.setCardLast4(result.cardLast4());

        if (result.success()) {
            payment.setStatus(PaymentStatus.SUCCESS);
            payment.setPaidAt(now);
            order.setStatus(OrderStatus.CONFIRMED);
        } else {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setFailureReason(result.failureReason());
            order.setStatus(OrderStatus.PAYMENT_FAILED);
        }
        return mapper.toPayment(payments.saveAndFlush(payment));
    }

    @Transactional(readOnly = true)
    public PaymentConfirmation getConfirmation(Long userId, Long paymentId) {
        Payment payment = payments.findByIdAndUser(paymentId, userId)
                .orElseThrow(() -> ResourceNotFoundException.of("Payment", paymentId));
        if (payment.getStatus() != PaymentStatus.SUCCESS) {
            throw new ConflictException("The payment was not successful. Current status: " + payment.getStatus());
        }
        return new PaymentConfirmation("Your purchase of the following books is successful",
                mapper.toPayment(payment), mapper.toOrder(payment.getOrder()));
    }

    /** Called when an order is cancelled: refunds its successful payment, if any. */
    void refundIfPaid(Order order) {
        payments.findFirstByOrderIdAndStatusOrderByIdDesc(order.getId(), PaymentStatus.SUCCESS).ifPresent(p -> {
            gateway.refund(p.getGatewayTxnId(), p.getAmount());
            p.setStatus(PaymentStatus.REFUNDED);
            p.setRefundedAt(Instant.now(clock));
        });
    }
}
