package com.fastfood.network.orders.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record AddOrderLineRequest(
        @NotNull UUID menuItemId,
        @NotNull @Min(1) Integer quantity) { }
