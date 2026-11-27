package com.bob.ebookstore.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Address snapshot stored with an order (snake_case keys, as stored in orders.shipping_address). */
public record ShippingAddressDto(
        @JsonProperty("full_name") String fullName,
        @JsonProperty("line1") String line1,
        @JsonProperty("line2") String line2,
        @JsonProperty("city") String city,
        @JsonProperty("state") String state,
        @JsonProperty("postal_code") String postalCode,
        @JsonProperty("country_code") String countryCode) {
}
