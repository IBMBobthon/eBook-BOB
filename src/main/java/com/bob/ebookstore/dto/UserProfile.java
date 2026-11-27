package com.bob.ebookstore.dto;

import com.bob.ebookstore.entity.Role;
import java.time.Instant;

public record UserProfile(
        Long id,
        String email,
        String firstName,
        String lastName,
        String phone,
        Role role,
        Instant createdAt,
        Instant lastLoginAt) {
}
