package com.bob.ebookstore.controller;

import com.bob.ebookstore.config.OpenApiConfig;
import com.bob.ebookstore.dto.PaymentConfirmation;
import com.bob.ebookstore.dto.PaymentResponse;
import com.bob.ebookstore.dto.ProcessPaymentRequest;
import com.bob.ebookstore.entity.PaymentStatus;
import com.bob.ebookstore.security.AuthUser;
import com.bob.ebookstore.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Payments")
@RestController
@RequestMapping("/payments")
@RequiredArgsConstructor
@SecurityRequirement(name = OpenApiConfig.BEARER)
public class PaymentController {

    private final PaymentService paymentService;

    @Operation(operationId = "processPayment", summary = "Process the payment of an order",
            description = "Charges the order through the payment gateway using a single-use gateway token; card "
                    + "numbers and CVV are never accepted. 201 with status SUCCESS moves the order to CONFIRMED. "
                    + "A declined payment returns 402 with the failed Payment and can be retried.",
            responses = {
                    @ApiResponse(responseCode = "201", description = "Payment succeeded"),
                    @ApiResponse(responseCode = "402", description = "Payment declined; the order can be retried")})
    @PostMapping
    public ResponseEntity<PaymentResponse> process(
            @AuthenticationPrincipal AuthUser user, @Valid @RequestBody ProcessPaymentRequest request) {
        PaymentResponse payment = paymentService.process(user.id(), request);
        HttpStatus status = payment.status() == PaymentStatus.SUCCESS ? HttpStatus.CREATED : HttpStatus.PAYMENT_REQUIRED;
        return ResponseEntity.status(status).body(payment);
    }

    @Operation(operationId = "getPaymentConfirmation",
            summary = "Get the purchase confirmation of a successful payment",
            description = "Used to render the \"your purchase of the following books is successful\" screen.")
    @GetMapping("/{paymentId}/confirmation")
    public PaymentConfirmation confirmation(
            @AuthenticationPrincipal AuthUser user, @PathVariable @Min(1) Long paymentId) {
        return paymentService.getConfirmation(user.id(), paymentId);
    }
}
