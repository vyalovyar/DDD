package com.fastfood.network.purchasing.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record CreatePurchaseOrderRequest(@NotNull UUID supplierId) { }
