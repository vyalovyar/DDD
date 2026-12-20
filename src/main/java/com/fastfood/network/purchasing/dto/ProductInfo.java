package com.fastfood.network.purchasing.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record ProductInfo(UUID id, String name, String unit, BigDecimal criticalStockLevel) { }
