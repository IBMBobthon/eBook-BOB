package com.bob.ebookstore.controller;

import com.bob.ebookstore.config.OpenApiConfig;
import com.bob.ebookstore.dto.CancelOrderRequest;
import com.bob.ebookstore.dto.CreateOrderRequest;
import com.bob.ebookstore.dto.OrderResponse;
import com.bob.ebookstore.dto.PageResponse;
import com.bob.ebookstore.entity.OrderStatus;
import com.bob.ebookstore.security.AuthUser;
import com.bob.ebookstore.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@Tag(name = "Orders")
@RestController
@RequestMapping("/orders")
@RequiredArgsConstructor
@SecurityRequirement(name = OpenApiConfig.BEARER)
public class OrderController {

    private final OrderService orderService;

    @Operation(operationId = "createOrder", summary = "Create an order from the active cart",
            description = "Prices the cart, reserves stock and creates the order in PENDING_PAYMENT. The order is "
                    + "cancellable until cancellableUntil (48 hours after placement). Repeating a request with the "
                    + "same Idempotency-Key returns the original order with status 200.",
            responses = {
                    @ApiResponse(responseCode = "201", description = "Order created"),
                    @ApiResponse(responseCode = "200", description = "Existing order returned (idempotent replay)")})
    @PostMapping
    public ResponseEntity<OrderResponse> create(
            @AuthenticationPrincipal AuthUser user,
            @Parameter(description = "Client generated unique key (max 64 characters)", required = true)
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody CreateOrderRequest request) {
        OrderService.Creation result = orderService.create(user.id(), idempotencyKey, request);
        if (!result.created()) {
            return ResponseEntity.ok(result.order());
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .location(ServletUriComponentsBuilder.fromCurrentContextPath()
                        .path("/orders/{id}").buildAndExpand(result.order().id()).toUri())
                .body(result.order());
    }

    @Operation(operationId = "getOrderHistory", summary = "Get the order history of the authenticated user")
    @GetMapping
    public PageResponse<OrderResponse> history(
            @AuthenticationPrincipal AuthUser user,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @Parameter(description = "Only return orders in this status") @RequestParam(required = false) OrderStatus status) {
        return orderService.history(user.id(), status, page, size);
    }

    @Operation(operationId = "cancelOrder", summary = "Cancel an order",
            description = "Allowed only while the order is CONFIRMED and the current time is before cancellableUntil "
                    + "(48 hours after placement). Stock is restocked and a paid order is refunded.")
    @PostMapping("/{orderId}/cancel")
    public OrderResponse cancel(
            @AuthenticationPrincipal AuthUser user,
            @PathVariable @Min(1) Long orderId,
            @Valid @RequestBody(required = false) CancelOrderRequest request) {
        return orderService.cancel(user.id(), orderId, request == null ? null : request.reason());
    }
}
