package com.fastfood.network.inventory.controller;

import com.fastfood.network.inventory.dto.ConsumeStockRequest;
import com.fastfood.network.inventory.dto.InventoryCountInfo;
import com.fastfood.network.inventory.dto.InventoryCountLineRequest;
import com.fastfood.network.inventory.dto.PagedResponse;
import com.fastfood.network.inventory.dto.StockBatchInfo;
import com.fastfood.network.inventory.dto.StockMovementInfo;
import com.fastfood.network.inventory.dto.StockSummaryInfo;
import com.fastfood.network.inventory.dto.WriteOffExpiredRequest;
import com.fastfood.network.inventory.service.InventoryService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/inventory")
public class InventoryController {

    private final InventoryService service;

    public InventoryController(InventoryService service) { this.service = service; }

    @GetMapping("/stock")
    public List<StockSummaryInfo> stock() { return service.getStockSummary(); }

    @GetMapping("/critical-stock")
    public List<StockSummaryInfo> criticalStock() { return service.getCriticalStock(); }

    @GetMapping("/alerts")
    public List<com.fastfood.network.inventory.dto.StockAlertInfo> alerts() { return service.getActiveAlerts(); }

    @GetMapping("/products/{productId}/batches")
    public PagedResponse<StockBatchInfo> batches(
            @PathVariable UUID productId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.getBatches(productId, page, size);
    }

    @GetMapping("/movements")
    public PagedResponse<StockMovementInfo> movements(
            @RequestParam(required = false) UUID productId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.getMovements(productId, page, size);
    }

    @PostMapping("/consumptions")
    public List<StockBatchInfo> consume(@Valid @RequestBody ConsumeStockRequest request) {
        return service.consume(request.productId(), request.quantity(), request.note());
    }

    @PostMapping("/write-offs/expired")
    public Map<String, Integer> writeOffExpired(@RequestBody(required = false) WriteOffExpiredRequest request) {
        return Map.of("writtenOffBatches", service.writeOffExpired(request == null ? null : request.asOfDate()));
    }

    @PostMapping("/counts")
    @ResponseStatus(HttpStatus.CREATED)
    public InventoryCountInfo createCount() { return service.createCount(); }

    @GetMapping("/counts/{countId}")
    public InventoryCountInfo getCount(@PathVariable UUID countId) { return service.getCount(countId); }

    @PutMapping("/counts/{countId}/lines/{lineId}")
    public InventoryCountInfo setCountedQuantity(@PathVariable UUID countId, @PathVariable UUID lineId,
                                                  @Valid @RequestBody InventoryCountLineRequest request) {
        return service.setCountedQuantity(countId, lineId, request.countedQuantity());
    }

    @PostMapping("/counts/{countId}/complete")
    public InventoryCountInfo completeCount(@PathVariable UUID countId) { return service.completeCount(countId); }
}
