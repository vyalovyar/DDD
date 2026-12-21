package com.fastfood.network.orders.controller;

import com.fastfood.network.orders.dto.AddOrderLineRequest;
import com.fastfood.network.orders.dto.ChangeOrderLineQuantityRequest;
import com.fastfood.network.orders.dto.CustomerOrderInfo;
import com.fastfood.network.orders.dto.OrderStatusHistoryInfo;
import com.fastfood.network.orders.dto.MenuItemInfo;
import com.fastfood.network.orders.service.CustomerOrderService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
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
@RequestMapping("/api/orders")
public class CustomerOrderController {

    private final CustomerOrderService service;

    public CustomerOrderController(CustomerOrderService service) { this.service = service; }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CustomerOrderInfo create() { return service.createDraft(); }

    @GetMapping
    public com.fastfood.network.orders.dto.PagedCustomerOrders all(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.getAllOrders(page, size);
    }

    @GetMapping("/menu")
    public List<MenuItemInfo> menu() { return service.getMenu(); }

    @GetMapping("/kitchen-board")
    public List<CustomerOrderInfo> kitchenBoard() { return service.getKitchenBoard(); }

    @GetMapping("/{orderId}")
    public CustomerOrderInfo get(@PathVariable UUID orderId) { return service.getOrder(orderId); }

    @GetMapping("/{orderId}/history")
    public List<OrderStatusHistoryInfo> history(@PathVariable UUID orderId) { return service.getHistory(orderId); }

    @PostMapping("/{orderId}/lines")
    public CustomerOrderInfo addLine(@PathVariable UUID orderId, @Valid @RequestBody AddOrderLineRequest request) {
        return service.addLine(orderId, request.menuItemId(), request.quantity());
    }

    @PutMapping("/{orderId}/lines/{lineId}")
    public CustomerOrderInfo changeLine(@PathVariable UUID orderId, @PathVariable UUID lineId,
                                        @Valid @RequestBody ChangeOrderLineQuantityRequest request) {
        return service.changeLineQuantity(orderId, lineId, request.quantity());
    }

    @DeleteMapping("/{orderId}/lines/{lineId}")
    public CustomerOrderInfo removeLine(@PathVariable UUID orderId, @PathVariable UUID lineId) {
        return service.removeLine(orderId, lineId);
    }

    @PostMapping("/{orderId}/submit")
    public CustomerOrderInfo submit(@PathVariable UUID orderId) { return service.submitToKitchen(orderId); }

    @PostMapping("/{orderId}/start-preparation")
    public CustomerOrderInfo startPreparation(@PathVariable UUID orderId) { return service.startPreparation(orderId); }

    @PostMapping("/{orderId}/lines/{lineId}/ready")
    public CustomerOrderInfo markLineReady(@PathVariable UUID orderId, @PathVariable UUID lineId) {
        return service.markLineReady(orderId, lineId);
    }

    @PostMapping("/{orderId}/complete")
    public CustomerOrderInfo complete(@PathVariable UUID orderId) { return service.complete(orderId); }

    @PostMapping("/{orderId}/cancel")
    public CustomerOrderInfo cancel(@PathVariable UUID orderId) { return service.cancel(orderId); }
}
