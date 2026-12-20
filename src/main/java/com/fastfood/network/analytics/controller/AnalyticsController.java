package com.fastfood.network.analytics.controller;

import com.fastfood.network.analytics.dto.CompletedOrdersReport;
import com.fastfood.network.analytics.dto.OutboxStatusInfo;
import com.fastfood.network.analytics.service.AnalyticsService;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {

    private final AnalyticsService service;

    public AnalyticsController(AnalyticsService service) { this.service = service; }

    @GetMapping("/outbox-status")
    public OutboxStatusInfo outboxStatus() { return service.getOutboxStatus(); }

    @GetMapping("/completed-orders")
    public CompletedOrdersReport completedOrders(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.getCompletedOrders(from, to);
    }
}
