package com.bob.ebookstore.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

public record CancelOrderRequest(@Size(max = 500) @Schema(example = "Ordered by mistake") String reason) {
}
