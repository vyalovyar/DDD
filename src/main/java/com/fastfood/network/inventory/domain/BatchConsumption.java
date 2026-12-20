package com.fastfood.network.inventory.domain;

import java.math.BigDecimal;
import java.util.UUID;

public record BatchConsumption(UUID batchId, BigDecimal quantity) { }
