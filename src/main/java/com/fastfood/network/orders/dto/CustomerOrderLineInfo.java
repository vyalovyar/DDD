package com.fastfood.network.orders.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record CustomerOrderLineInfo(
        UUID id,
        UUID menuItemId,
        String menuItemName,
        int quantity,
        BigDecimal unitPrice,
        BigDecimal lineTotal,
        boolean ready,
        Instant readyAt) { }
