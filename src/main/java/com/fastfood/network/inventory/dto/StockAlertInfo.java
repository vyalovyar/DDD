package com.fastfood.network.inventory.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record StockAlertInfo(UUID id, UUID productId, String productName,
                             BigDecimal usableQuantity, BigDecimal criticalStockLevel, Instant createdAt) { }
