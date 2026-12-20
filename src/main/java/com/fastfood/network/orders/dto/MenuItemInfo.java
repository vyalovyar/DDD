package com.fastfood.network.orders.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record MenuItemInfo(UUID id, String name, String unit, BigDecimal price) { }
