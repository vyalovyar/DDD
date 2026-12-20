package com.fastfood.network.inventory.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record InventoryCountInfo(
        UUID id,
        String status,
        Instant startedAt,
        Instant completedAt,
        List<InventoryCountLineInfo> lines) { }
