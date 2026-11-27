package com.bob.ebookstore.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bob.ebookstore.exception.BusinessRuleException;
import com.bob.ebookstore.exception.ConflictException;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class OrderCancellationTest {

    private static final Instant PLACED = Instant.parse("2026-03-01T10:00:00Z");

    private Order order(OrderStatus status) {
        Order o = new Order();
        o.setStatus(status);
        o.setPlacedAt(PLACED);
        o.setCancellableUntil(PLACED.plus(Duration.ofHours(48)));
        return o;
    }

    @Test
    void confirmedOrderCanBeCancelledInsideTheWindow() {
        Order o = order(OrderStatus.CONFIRMED);
        Instant now = PLACED.plus(Duration.ofHours(47));

        assertThat(o.isCancellableAt(now)).isTrue();
        o.cancel(now, "changed my mind");

        assertThat(o.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(o.getCancelledAt()).isEqualTo(now);
        assertThat(o.getCancelReason()).isEqualTo("changed my mind");
    }

    @Test
    void cancellationIsAllowedExactlyAtTheDeadline() {
        Order o = order(OrderStatus.CONFIRMED);
        Instant deadline = PLACED.plus(Duration.ofHours(48));

        assertThat(o.isCancellableAt(deadline)).isTrue();
        o.cancel(deadline, null);
        assertThat(o.getStatus()).isEqualTo(OrderStatus.CANCELLED);
    }

    @Test
    void cancellationAfterTheWindowIsRejectedWithBusinessRuleError() {
        Order o = order(OrderStatus.CONFIRMED);
        Instant late = PLACED.plus(Duration.ofHours(48)).plusSeconds(1);

        assertThat(o.isCancellableAt(late)).isFalse();
        assertThatThrownBy(() -> o.cancel(late, null)).isInstanceOf(BusinessRuleException.class);
        assertThat(o.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
    }

    @Test
    void ordersThatAreNotConfirmedCannotBeCancelled() {
        for (OrderStatus status : new OrderStatus[] {OrderStatus.PENDING_PAYMENT, OrderStatus.PAYMENT_FAILED,
                OrderStatus.SHIPPED, OrderStatus.DELIVERED, OrderStatus.CANCELLED}) {
            Order o = order(status);
            Instant now = PLACED.plusSeconds(60);

            assertThat(o.isCancellableAt(now)).as(status.name()).isFalse();
            assertThatThrownBy(() -> o.cancel(now, null)).as(status.name()).isInstanceOf(ConflictException.class);
        }
    }

    @Test
    void onlyUnpaidOrdersExpire() {
        Order unpaid = order(OrderStatus.PENDING_PAYMENT);
        unpaid.expireUnpaid(PLACED.plusSeconds(1800));
        assertThat(unpaid.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(unpaid.getCancelledAt()).isNotNull();

        Order paid = order(OrderStatus.CONFIRMED);
        assertThatThrownBy(() -> paid.expireUnpaid(PLACED.plusSeconds(1800))).isInstanceOf(ConflictException.class);
    }
}
