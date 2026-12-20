package com.fastfood.network.orders.dto;

import com.fastfood.network.orders.domain.OrderStatus;
import java.time.Instant;
import java.util.UUID;

public record OrderStatusHistoryInfo(
        UUID id,
        OrderStatus oldStatus,
        OrderStatus newStatus,
        Instant changedAt,
        String note) { }
