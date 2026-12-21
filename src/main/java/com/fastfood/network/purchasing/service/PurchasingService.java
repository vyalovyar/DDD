package com.fastfood.network.purchasing.service;

import com.fastfood.network.purchasing.domain.PurchaseOrder;
import com.fastfood.network.purchasing.domain.PurchaseOrderStatus;
import com.fastfood.network.purchasing.dto.DeliveryLineInfo;
import com.fastfood.network.purchasing.dto.InspectDeliveryRequest;
import com.fastfood.network.purchasing.dto.PurchaseOrderInfo;
import com.fastfood.network.purchasing.dto.PagedPurchaseOrders;
import com.fastfood.network.purchasing.dto.ProductInfo;
import com.fastfood.network.purchasing.dto.SupplierInfo;
import com.fastfood.network.purchasing.repository.PurchaseRepository;
import com.fastfood.network.shared.domain.BusinessRuleViolationException;
import com.fastfood.network.shared.web.ResourceNotFoundException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Business scenarios for supplier orders. */
@Service
public class PurchasingService {

    private final PurchaseRepository repository;
    private final ZoneId restaurantZone;

    public PurchasingService(PurchaseRepository repository,
                             @Value("${app.restaurant.timezone:UTC}") String restaurantTimezone) {
        this.repository = repository;
        this.restaurantZone = ZoneId.of(restaurantTimezone);
    }

    public List<SupplierInfo> getSuppliers() {
        return repository.findSuppliers();
    }

    public List<ProductInfo> getProducts() {
        return repository.findProducts();
    }

    @Transactional
    public PurchaseOrderInfo createDraft(UUID supplierId) {
        if (!repository.supplierExists(supplierId)) {
            throw new ResourceNotFoundException("Поставщик не найден: " + supplierId);
        }
        UUID orderId = UUID.randomUUID();
        repository.createDraft(orderId, supplierId);
        return repository.findOrderInfo(orderId);
    }

    @Transactional
    public PurchaseOrderInfo addLine(UUID orderId, UUID productId, BigDecimal quantity) {
        PurchaseOrder order = repository.findOrderForUpdate(orderId);
        if (!repository.productExists(productId)) {
            throw new ResourceNotFoundException("Продукт не найден: " + productId);
        }
        order.addLine(productId, quantity);
        repository.saveLine(orderId, productId, quantity);
        return repository.findOrderInfo(orderId);
    }

    @Transactional
    public PurchaseOrderInfo removeLine(UUID orderId, UUID productId) {
        PurchaseOrder order = repository.findOrderForUpdate(orderId);
        order.removeLine(productId);
        repository.removeLine(orderId, productId);
        return repository.findOrderInfo(orderId);
    }

    @Transactional
    public PurchaseOrderInfo submit(UUID orderId) {
        PurchaseOrder order = repository.findOrderForUpdate(orderId);
        order.submit();
        repository.updateStatus(orderId, order.status());
        return repository.findOrderInfo(orderId);
    }

    @Transactional
    public PurchaseOrderInfo confirmBySupplier(UUID orderId) {
        PurchaseOrder order = repository.findOrderForUpdate(orderId);
        order.confirmBySupplier();
        repository.updateStatus(orderId, order.status());
        return repository.findOrderInfo(orderId);
    }

    @Transactional
    public PurchaseOrderInfo rejectBySupplier(UUID orderId) {
        PurchaseOrder order = repository.findOrderForUpdate(orderId);
        order.rejectBySupplier();
        repository.updateStatus(orderId, order.status());
        return repository.findOrderInfo(orderId);
    }

    @Transactional
    public PurchaseOrderInfo ship(UUID orderId) {
        PurchaseOrder order = repository.findOrderForUpdate(orderId);
        order.markShipped();
        repository.createDelivery(orderId, UUID.randomUUID());
        repository.updateStatus(orderId, order.status());
        return repository.findOrderInfo(orderId);
    }

    @Transactional
    public PurchaseOrderInfo markArrived(UUID orderId) {
        PurchaseOrder order = repository.findOrderForUpdate(orderId);
        order.markArrived();
        repository.markDeliveryArrived(orderId);
        repository.updateStatus(orderId, order.status());
        return repository.findOrderInfo(orderId);
    }

    @Transactional
    public PurchaseOrderInfo inspect(UUID orderId, InspectDeliveryRequest request) {
        PurchaseOrder order = repository.findOrderForUpdate(orderId);
        if (Boolean.TRUE.equals(request.accepted())) {
            List<DeliveryLineInfo> deliveryLines = repository.findDeliveryLines(orderId);
            Map<UUID, LocalDate> expirationDates = new HashMap<>();
            if (request.lines() != null) {
                request.lines().forEach(line -> {
                    if (expirationDates.put(line.deliveryLineId(), line.expirationDate()) != null) {
                        throw new BusinessRuleViolationException("Срок годности для строки поставки указан дважды.");
                    }
                });
            }
            if (deliveryLines.isEmpty() || expirationDates.size() != deliveryLines.size()) {
                throw new BusinessRuleViolationException("Для каждой строки поставки нужно указать срок годности.");
            }

            LocalDate today = LocalDate.now(restaurantZone);
            for (DeliveryLineInfo line : deliveryLines) {
                LocalDate expirationDate = expirationDates.get(line.id());
                if (expirationDate == null) {
                    throw new BusinessRuleViolationException("Не указан срок годности для продукта " + line.productName());
                }
                if (expirationDate.isBefore(today)) {
                    throw new BusinessRuleViolationException("Нельзя принять уже просроченную продукцию: " + line.productName());
                }
            }

            order.acceptAfterSuccessfulInspection();
            for (DeliveryLineInfo line : deliveryLines) {
                repository.acceptDeliveryLine(line.id(), expirationDates.get(line.id()));
            }
        } else {
            order.returnAfterFailedInspection();
            repository.returnDelivery(orderId);
        }
        repository.updateStatus(orderId, order.status());
        return repository.findOrderInfo(orderId);
    }

    public PurchaseOrderInfo getOrder(UUID orderId) {
        return repository.findOrderInfo(orderId);
    }

    public List<PurchaseOrderInfo> getOrders() {
        return repository.findAllOrderInfo();
    }

    public PagedPurchaseOrders getOrders(int page, int size) {
        return repository.findAllOrderInfo(page, size);
    }
}
