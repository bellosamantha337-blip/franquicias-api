package com.franquicias.api.infrastructure.web.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record StockRequest(
        @NotNull(message = "stock is required")
        @PositiveOrZero(message = "stock must be zero or greater")
        Integer stock) {
}
