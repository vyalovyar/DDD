package com.fastfood.network.purchasing.dto;

import java.util.List;

public record PagedPurchaseOrders(
        List<PurchaseOrderInfo> content,
        int page,
        int size,
        long totalElements,
        int totalPages) {
}
