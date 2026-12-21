package com.fastfood.network.purchasing.controller;

import com.fastfood.network.purchasing.dto.AddPurchaseOrderLineRequest;
import com.fastfood.network.purchasing.dto.CreatePurchaseOrderRequest;
import com.fastfood.network.purchasing.dto.InspectDeliveryRequest;
import com.fastfood.network.purchasing.dto.PurchaseOrderInfo;
import com.fastfood.network.purchasing.dto.ProductInfo;
import com.fastfood.network.purchasing.dto.SupplierInfo;
import com.fastfood.network.purchasing.service.PurchasingService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** HTTP endpoints for the purchasing module. */
@RestController
@RequestMapping("/api/purchasing")
public class PurchasingController {

    private final PurchasingService service;

    public PurchasingController(PurchasingService service) {
        this.service = service;
    }

    @GetMapping("/suppliers")
    public List<SupplierInfo> suppliers() {
        return service.getSuppliers();
    }

    @GetMapping("/products")
    public List<ProductInfo> products() {
        return service.getProducts();
    }

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    public PurchaseOrderInfo create(@Valid @RequestBody CreatePurchaseOrderRequest request) {
        return service.createDraft(request.supplierId());
    }

    @GetMapping("/orders")
    public com.fastfood.network.purchasing.dto.PagedPurchaseOrders allOrders(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.getOrders(page, size);
    }

    @GetMapping("/orders/{orderId}")
    public PurchaseOrderInfo get(@PathVariable UUID orderId) {
        return service.getOrder(orderId);
    }

    @PostMapping("/orders/{orderId}/lines")
    public PurchaseOrderInfo addLine(@PathVariable UUID orderId,
                                     @Valid @RequestBody AddPurchaseOrderLineRequest request) {
        return service.addLine(orderId, request.productId(), request.quantity());
    }

    @DeleteMapping("/orders/{orderId}/lines/{productId}")
    public PurchaseOrderInfo removeLine(@PathVariable UUID orderId, @PathVariable UUID productId) {
        return service.removeLine(orderId, productId);
    }

    @PostMapping("/orders/{orderId}/submit")
    public PurchaseOrderInfo submit(@PathVariable UUID orderId) {
        return service.submit(orderId);
    }

    @PostMapping("/orders/{orderId}/supplier-confirmation")
    public PurchaseOrderInfo confirm(@PathVariable UUID orderId) {
        return service.confirmBySupplier(orderId);
    }

    @PostMapping("/orders/{orderId}/supplier-rejection")
    public PurchaseOrderInfo reject(@PathVariable UUID orderId) {
        return service.rejectBySupplier(orderId);
    }

    @PostMapping("/orders/{orderId}/ship")
    public PurchaseOrderInfo ship(@PathVariable UUID orderId) {
        return service.ship(orderId);
    }

    @PostMapping("/orders/{orderId}/arrive")
    public PurchaseOrderInfo arrive(@PathVariable UUID orderId) {
        return service.markArrived(orderId);
    }

    @PostMapping("/orders/{orderId}/inspection")
    public PurchaseOrderInfo inspect(@PathVariable UUID orderId,
                                     @Valid @RequestBody InspectDeliveryRequest request) {
        return service.inspect(orderId, request);
    }
}
