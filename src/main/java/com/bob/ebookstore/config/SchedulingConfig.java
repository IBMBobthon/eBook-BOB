package com.bob.ebookstore.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Enables @Scheduled jobs (the unpaid-order expiry). */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
