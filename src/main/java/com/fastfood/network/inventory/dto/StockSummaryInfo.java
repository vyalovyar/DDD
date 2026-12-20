package com.fastfood.network.inventory.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record StockSummaryInfo(
        UUID productId,
        String productName,
        String unit,
        BigDecimal totalQuantity,
        BigDecimal usableQuantity,
        BigDecimal criticalStockLevel,
        boolean critical) { }
