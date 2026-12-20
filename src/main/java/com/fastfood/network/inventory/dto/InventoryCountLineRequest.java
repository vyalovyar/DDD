package com.fastfood.network.inventory.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record InventoryCountLineRequest(
        @NotNull @DecimalMin("0.000") BigDecimal countedQuantity) { }
