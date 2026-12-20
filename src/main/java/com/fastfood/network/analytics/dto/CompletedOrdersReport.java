package com.fastfood.network.analytics.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CompletedOrdersReport(
        LocalDate from,
        LocalDate to,
        long orderCount,
        BigDecimal totalAmount,
        String currency) { }
