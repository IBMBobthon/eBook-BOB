package com.bob.ebookstore.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Deletes long-expired refresh tokens so the table does not grow without bound. */
@Slf4j
@Component
@RequiredArgsConstructor
public class RefreshTokenCleanupJob {

    private final RefreshTokenService refreshTokens;

    @Scheduled(initialDelayString = "PT10M", fixedDelayString = "PT6H")
    public void run() {
        try {
            int removed = refreshTokens.deleteExpired();
            if (removed > 0) {
                log.info("Removed {} expired refresh tokens", removed);
            }
        } catch (RuntimeException ex) {
            log.warn("Refresh token cleanup skipped: {}", ex.getMessage());
        }
    }
}
