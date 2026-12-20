package com.fastfood.network.orders.dto;

import com.fastfood.network.orders.domain.OrderStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CustomerOrderInfo(
        UUID id,
        OrderStatus status,
        String currency,
        Instant createdAt,
        Instant submittedAt,
        Instant preparationStartedAt,
        Instant completedAt,
        Instant cancelledAt,
        BigDecimal totalAmount,
        List<CustomerOrderLineInfo> lines) { }
