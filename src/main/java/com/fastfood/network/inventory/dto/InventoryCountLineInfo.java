package com.fastfood.network.inventory.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record InventoryCountLineInfo(
        UUID id,
        UUID batchId,
        String productName,
        String unit,
        LocalDate expirationDate,
        BigDecimal expectedQuantity,
        BigDecimal countedQuantity,
        boolean applied) { }
