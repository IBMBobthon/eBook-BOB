package com.bob.ebookstore.service;

import com.bob.ebookstore.dto.AuthResponse;
import com.bob.ebookstore.dto.LoginRequest;
import com.bob.ebookstore.dto.RegisterRequest;
import com.bob.ebookstore.dto.RefreshTokenRequest;
import com.bob.ebookstore.dto.UserProfile;
import com.bob.ebookstore.entity.Role;
import com.bob.ebookstore.entity.User;
import com.bob.ebookstore.exception.ConflictException;
import com.bob.ebookstore.exception.UnauthorizedException;
import com.bob.ebookstore.mapper.DtoMapper;
import com.bob.ebookstore.repository.UserRepository;
import com.bob.ebookstore.security.AuthUser;
import com.bob.ebookstore.security.JwtService;
import com.bob.ebookstore.config.AppProperties;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokens;
    private final DtoMapper mapper;
    private final AppProperties props;
    private final Clock clock;

    @Transactional
    public UserProfile register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("Email is already registered");
        }
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName());
        user.setPhone(request.phone());
        user.setRole(Role.CUSTOMER);
        return mapper.toProfile(users.saveAndFlush(user));
    }

    /** Bad credentials raise an AuthenticationException, which the global handler answers with 401. */
    @Transactional
    public AuthResponse login(LoginRequest request) {
        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.email().trim(), request.password()));
        AuthUser principal = (AuthUser) auth.getPrincipal();
        users.updateLastLogin(principal.id(), Instant.now(clock));
        User user = users.findById(principal.id()).orElseThrow();
        return tokenResponse(user, refreshTokens.issue(user));
    }

    /** Single-use refresh token: the response carries the next one. Any invalid token answers 401. */
    @Transactional(noRollbackFor = UnauthorizedException.class)
    public AuthResponse refresh(RefreshTokenRequest request) {
        RefreshTokenService.Issued issued = refreshTokens.rotate(request.refreshToken());
        return tokenResponse(issued.user(), issued.token());
    }

    /** Revokes the whole token family; the access token stays valid until it expires (max 15 minutes). */
    @Transactional
    public void logout(RefreshTokenRequest request) {
        refreshTokens.revoke(request.refreshToken());
    }

    private AuthResponse tokenResponse(User user, String refreshToken) {
        AuthUser principal = new AuthUser(user.getId(), user.getEmail(), null, user.getRole(), user.isEnabled());
        return new AuthResponse(jwtService.generate(principal), "Bearer", props.jwt().expirationSeconds(),
                refreshToken, props.jwt().refreshExpirationSeconds(), mapper.toProfile(user));
    }
}
