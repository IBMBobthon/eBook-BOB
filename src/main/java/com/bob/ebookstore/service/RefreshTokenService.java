package com.bob.ebookstore.service;

import com.bob.ebookstore.config.AppProperties;
import com.bob.ebookstore.entity.RefreshToken;
import com.bob.ebookstore.entity.User;
import com.bob.ebookstore.exception.UnauthorizedException;
import com.bob.ebookstore.repository.RefreshTokenRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Opaque, single-use refresh tokens with rotation.
 * <ul>
 *   <li>Only the SHA-256 hash of a token is stored.</li>
 *   <li>Each login starts a token family. A refresh marks the presented token as used and issues the next
 *       one in the same family.</li>
 *   <li>Presenting a token that was already used means it may have been stolen, so the whole family is revoked
 *       and the caller has to log in again.</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final RefreshTokenRepository tokens;
    private final AppProperties props;
    private final Clock clock;

    /** A newly issued raw token (shown to the client once) and the user it belongs to. */
    public record Issued(String token, User user) {
    }

    /** Starts a new family for the user (used by login). */
    @Transactional
    public String issue(User user) {
        return store(user, UUID.randomUUID()).token();
    }

    /**
     * Exchanges a valid refresh token for the next one in its family. The failure paths revoke the family,
     * so the transaction must still commit when the exception is thrown.
     */
    @Transactional(noRollbackFor = UnauthorizedException.class)
    public Issued rotate(String rawToken) {
        Instant now = Instant.now(clock);
        RefreshToken current = tokens.findByTokenHash(hash(rawToken))
                .orElseThrow(UnauthorizedException::invalidRefreshToken);

        if (current.getRevokedAt() != null || !current.getExpiresAt().isAfter(now)) {
            throw UnauthorizedException.invalidRefreshToken();
        }
        if (current.getUsedAt() != null || tokens.markUsed(current.getId(), now) == 0) {
            log.warn("Refresh token reuse detected for user {}; revoking the token family", current.getUser().getId());
            tokens.revokeFamily(current.getFamilyId(), now);
            throw UnauthorizedException.invalidRefreshToken();
        }
        User user = current.getUser();
        if (!user.isEnabled()) {
            tokens.revokeFamily(current.getFamilyId(), now);
            throw UnauthorizedException.invalidRefreshToken();
        }
        return store(user, current.getFamilyId());
    }

    /** Revokes the family of the token. Unknown tokens are ignored, so logging out twice is harmless. */
    @Transactional
    public void revoke(String rawToken) {
        tokens.findByTokenHash(hash(rawToken))
                .ifPresent(t -> tokens.revokeFamily(t.getFamilyId(), Instant.now(clock)));
    }

    /** Removes tokens that expired more than a day ago. */
    @Transactional
    public int deleteExpired() {
        return tokens.deleteExpiredBefore(Instant.now(clock).minusSeconds(86_400));
    }

    private Issued store(User user, UUID familyId) {
        Instant now = Instant.now(clock);
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        RefreshToken token = new RefreshToken();
        token.setUser(user);
        token.setTokenHash(hash(raw));
        token.setFamilyId(familyId);
        token.setCreatedAt(now);
        token.setExpiresAt(now.plusSeconds(props.jwt().refreshExpirationSeconds()));
        tokens.save(token);
        return new Issued(raw, user);
    }

    static String hash(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
