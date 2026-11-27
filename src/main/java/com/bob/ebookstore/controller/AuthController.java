package com.bob.ebookstore.controller;

import com.bob.ebookstore.dto.AuthResponse;
import com.bob.ebookstore.dto.LoginRequest;
import com.bob.ebookstore.dto.RegisterRequest;
import com.bob.ebookstore.dto.UserProfile;
import com.bob.ebookstore.service.AuthService;
import com.bob.ebookstore.dto.RefreshTokenRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@Tag(name = "Users")
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @Operation(operationId = "registerUser", summary = "Register a new user",
            responses = @ApiResponse(responseCode = "201", description = "User registered"))
    @SecurityRequirements
    @PostMapping("/register")
    public ResponseEntity<UserProfile> register(@Valid @RequestBody RegisterRequest request) {
        UserProfile profile = authService.register(request);
        return ResponseEntity
                .created(ServletUriComponentsBuilder.fromCurrentContextPath().path("/users/me").build().toUri())
                .body(profile);
    }

    @Operation(operationId = "loginUser", summary = "Log in and obtain a JWT")
    @SecurityRequirements
    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @Operation(operationId = "refreshToken", summary = "Exchange a refresh token for a new access token",
            description = "Refresh tokens are single use: the response contains a new refresh token that replaces "
                    + "the one sent. Sending a token that was already used revokes the whole login session "
                    + "(possible token theft) and answers 401.")
    @SecurityRequirements
    @PostMapping("/refresh")
    public AuthResponse refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return authService.refresh(request);
    }

    @Operation(operationId = "logoutUser", summary = "Log out by revoking a refresh token",
            description = "Revokes the login session the refresh token belongs to. Always answers 204, also for "
                    + "unknown tokens. The current access token stays valid until it expires.",
            responses = @ApiResponse(responseCode = "204", description = "Session revoked"))
    @SecurityRequirements
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PostMapping("/logout")
    public void logout(@Valid @RequestBody RefreshTokenRequest request) {
        authService.logout(request);
    }
}
