package com.fastfood.network.purchasing.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record PurchaseOrderLineInfo(UUID id, UUID productId, String productName,
                                    BigDecimal quantity, String unit) { }
