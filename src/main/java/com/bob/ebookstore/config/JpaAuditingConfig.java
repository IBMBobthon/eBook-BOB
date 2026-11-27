package com.bob.ebookstore.config;

import com.bob.ebookstore.security.AuthUser;
import java.time.Clock;
import java.util.Optional;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** Fills created_by / updated_by with the signed-in user's email ("system" otherwise). */
@Configuration
@EnableJpaAuditing(auditorAwareRef = "auditorAware")
public class JpaAuditingConfig {

    @Bean
    public AuditorAware<String> auditorAware() {
        return () -> {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.isAuthenticated() && auth.getPrincipal() instanceof AuthUser user) {
                return Optional.of(user.email());
            }
            return Optional.of("system");
        };
    }

    /** Injectable clock so time based rules (48 hour cancellation) are easy to test. */
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
