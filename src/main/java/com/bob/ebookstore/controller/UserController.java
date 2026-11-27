package com.bob.ebookstore.controller;

import com.bob.ebookstore.config.OpenApiConfig;
import com.bob.ebookstore.dto.UserProfile;
import com.bob.ebookstore.security.AuthUser;
import com.bob.ebookstore.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Users")
@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
@SecurityRequirement(name = OpenApiConfig.BEARER)
public class UserController {

    private final UserService userService;

    @Operation(operationId = "getUserProfile", summary = "Get the profile of the authenticated user")
    @GetMapping("/me")
    public UserProfile me(@AuthenticationPrincipal AuthUser user) {
        return userService.getProfile(user.id());
    }
}
