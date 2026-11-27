package com.bob.ebookstore.controller;

import com.bob.ebookstore.config.OpenApiConfig;
import com.bob.ebookstore.dto.AddressRequest;
import com.bob.ebookstore.dto.AddressResponse;
import com.bob.ebookstore.security.AuthUser;
import com.bob.ebookstore.service.AddressService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@Tag(name = "Addresses")
@RestController
@RequestMapping("/addresses")
@RequiredArgsConstructor
@SecurityRequirement(name = OpenApiConfig.BEARER)
public class AddressController {

    private final AddressService addressService;

    @Operation(operationId = "listAddresses", summary = "List the delivery addresses of the authenticated user")
    @GetMapping
    public List<AddressResponse> list(@AuthenticationPrincipal AuthUser user) {
        return addressService.list(user.id());
    }

    @Operation(operationId = "addAddress", summary = "Add a delivery address",
            description = "Setting isDefault to true clears the default flag on the user's other addresses. "
                    + "The first address is always the default.",
            responses = @ApiResponse(responseCode = "201", description = "Address created"))
    @PostMapping
    public ResponseEntity<AddressResponse> add(
            @AuthenticationPrincipal AuthUser user, @Valid @RequestBody AddressRequest request) {
        AddressResponse created = addressService.add(user.id(), request);
        return ResponseEntity
                .created(ServletUriComponentsBuilder.fromCurrentContextPath()
                        .path("/addresses/{id}").buildAndExpand(created.id()).toUri())
                .body(created);
    }

    @Operation(operationId = "updateAddress", summary = "Update a delivery address",
            description = "Past orders keep the address snapshot taken when they were placed.")
    @PutMapping("/{addressId}")
    public AddressResponse update(
            @AuthenticationPrincipal AuthUser user,
            @PathVariable @Min(1) Long addressId,
            @Valid @RequestBody AddressRequest request) {
        return addressService.update(user.id(), addressId, request);
    }
}
