package com.fastfood.network.inventory.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record StockMovementInfo(
        UUID id,
        UUID batchId,
        UUID productId,
        String productName,
        String movementType,
        BigDecimal quantity,
        UUID referenceId,
        Instant occurredAt,
        String note) { }
