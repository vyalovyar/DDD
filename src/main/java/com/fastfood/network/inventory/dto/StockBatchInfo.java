package com.fastfood.network.inventory.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record StockBatchInfo(
        UUID id,
        UUID productId,
        String productName,
        BigDecimal receivedQuantity,
        BigDecimal remainingQuantity,
        LocalDate expirationDate,
        Instant receivedAt) { }
