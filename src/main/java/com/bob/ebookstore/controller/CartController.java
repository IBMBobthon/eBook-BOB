package com.bob.ebookstore.controller;

import com.bob.ebookstore.config.OpenApiConfig;
import com.bob.ebookstore.dto.AddCartItemRequest;
import com.bob.ebookstore.dto.CartResponse;
import com.bob.ebookstore.dto.UpdateCartItemRequest;
import com.bob.ebookstore.security.AuthUser;
import com.bob.ebookstore.service.CartService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Works for signed-in users (bearer token) and for guests (X-Session-Id header). */
@Tag(name = "Cart")
@RestController
@RequestMapping("/cart")
@RequiredArgsConstructor
@SecurityRequirements({@SecurityRequirement(name = OpenApiConfig.BEARER), @SecurityRequirement(name = "")})
public class CartController {

    private static final String SESSION_HEADER = "X-Session-Id";
    private static final String SESSION_DESC =
            "Guest session id. Required for guests, ignored when a bearer token is sent.";

    private final CartService cartService;

    @Operation(operationId = "getCart", summary = "Get the active cart")
    @GetMapping
    public CartResponse get(
            @AuthenticationPrincipal AuthUser user,
            @Parameter(description = SESSION_DESC) @RequestHeader(value = SESSION_HEADER, required = false) String sessionId) {
        return cartService.getCart(user, sessionId);
    }

    @Operation(operationId = "addToCart", summary = "Add a book to the cart",
            description = "If the book is already in the cart, the quantity is increased.")
    @PostMapping("/items")
    public CartResponse add(
            @AuthenticationPrincipal AuthUser user,
            @Parameter(description = SESSION_DESC) @RequestHeader(value = SESSION_HEADER, required = false) String sessionId,
            @Valid @RequestBody AddCartItemRequest request) {
        return cartService.addItem(user, sessionId, request);
    }

    @Operation(operationId = "updateCartItem", summary = "Update the quantity of a cart item")
    @PutMapping("/items/{itemId}")
    public CartResponse update(
            @AuthenticationPrincipal AuthUser user,
            @Parameter(description = SESSION_DESC) @RequestHeader(value = SESSION_HEADER, required = false) String sessionId,
            @PathVariable @Min(1) Long itemId,
            @Valid @RequestBody UpdateCartItemRequest request) {
        return cartService.updateItem(user, sessionId, itemId, request);
    }

    @Operation(operationId = "removeCartItem", summary = "Remove an item from the cart")
    @DeleteMapping("/items/{itemId}")
    public CartResponse remove(
            @AuthenticationPrincipal AuthUser user,
            @Parameter(description = SESSION_DESC) @RequestHeader(value = SESSION_HEADER, required = false) String sessionId,
            @PathVariable @Min(1) Long itemId) {
        return cartService.removeItem(user, sessionId, itemId);
    }
}
