package com.fastfood.network.purchasing.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record DeliveryLineInfo(UUID id, UUID productId, String productName,
                               BigDecimal deliveredQuantity, BigDecimal acceptedQuantity,
                               String unit, LocalDate expirationDate, String inspectionResult) { }
