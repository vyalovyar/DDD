package com.fastfood.network.orders.dto;

import jakarta.validation.constraints.Min;

public record ChangeOrderLineQuantityRequest(@Min(1) int quantity) { }
