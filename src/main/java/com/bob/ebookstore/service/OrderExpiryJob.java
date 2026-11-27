package com.bob.ebookstore.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Periodically cancels unpaid orders and releases the stock they reserved. */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderExpiryJob {

    private final OrderService orderService;

    @Scheduled(initialDelayString = "PT1M", fixedDelayString = "PT1M")
    public void run() {
        try {
            orderService.expireUnpaidOrders();
        } catch (RuntimeException ex) {
            // for example a payment completed at the same moment; the next run retries
            log.warn("Unpaid order expiry skipped: {}", ex.getMessage());
        }
    }
}
