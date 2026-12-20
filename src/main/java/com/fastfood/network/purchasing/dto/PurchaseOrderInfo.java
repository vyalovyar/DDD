package com.fastfood.network.purchasing.dto;

import com.fastfood.network.purchasing.domain.PurchaseOrderStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record PurchaseOrderInfo(UUID id, UUID supplierId, String supplierName,
                                PurchaseOrderStatus status, Instant createdAt,
                                List<PurchaseOrderLineInfo> lines,
                                List<DeliveryLineInfo> deliveryLines) { }
