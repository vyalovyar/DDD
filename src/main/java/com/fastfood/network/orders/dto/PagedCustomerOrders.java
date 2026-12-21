package com.fastfood.network.orders.dto;

import java.util.List;

public record PagedCustomerOrders(
        List<CustomerOrderInfo> content,
        int page,
        int size,
        long totalElements,
        int totalPages) {
}
