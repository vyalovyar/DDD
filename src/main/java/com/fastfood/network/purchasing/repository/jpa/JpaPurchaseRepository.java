package com.fastfood.network.purchasing.repository.jpa;

import com.fastfood.network.inventory.persistence.entity.StockBatchEntity;
import com.fastfood.network.inventory.persistence.entity.StockMovementEntity;
import com.fastfood.network.inventory.persistence.repository.ProductJpaRepository;
import com.fastfood.network.inventory.persistence.repository.StockBatchJpaRepository;
import com.fastfood.network.inventory.persistence.repository.StockMovementJpaRepository;
import com.fastfood.network.inventory.service.StockAlertService;
import com.fastfood.network.purchasing.domain.PurchaseOrder;
import com.fastfood.network.purchasing.domain.PurchaseOrderStatus;
import com.fastfood.network.purchasing.dto.DeliveryLineInfo;
import com.fastfood.network.purchasing.dto.ProductInfo;
import com.fastfood.network.purchasing.dto.PurchaseOrderInfo;
import com.fastfood.network.purchasing.dto.PurchaseOrderLineInfo;
import com.fastfood.network.purchasing.dto.SupplierInfo;
import com.fastfood.network.purchasing.persistence.entity.DeliveryEntity;
import com.fastfood.network.purchasing.persistence.entity.DeliveryLineEntity;
import com.fastfood.network.inventory.persistence.entity.ProductEntity;
import com.fastfood.network.purchasing.persistence.entity.PurchaseOrderEntity;
import com.fastfood.network.purchasing.persistence.entity.PurchaseOrderLineEntity;
import com.fastfood.network.purchasing.persistence.entity.SupplierEntity;
import com.fastfood.network.purchasing.persistence.repository.DeliveryJpaRepository;
import com.fastfood.network.purchasing.persistence.repository.DeliveryLineJpaRepository;
import com.fastfood.network.purchasing.persistence.repository.PurchaseOrderJpaRepository;
import com.fastfood.network.purchasing.persistence.repository.PurchaseOrderLineJpaRepository;
import com.fastfood.network.purchasing.persistence.repository.SupplierJpaRepository;
import com.fastfood.network.purchasing.repository.PurchaseRepository;
import com.fastfood.network.shared.domain.BusinessRuleViolationException;
import com.fastfood.network.shared.web.ResourceNotFoundException;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** PostgreSQL implementation based on Spring Data JPA repositories. */
@Repository
public class JpaPurchaseRepository implements PurchaseRepository {

    private final SupplierJpaRepository suppliers;
    private final ProductJpaRepository products;
    private final PurchaseOrderJpaRepository orders;
    private final PurchaseOrderLineJpaRepository orderLines;
    private final DeliveryJpaRepository deliveries;
    private final DeliveryLineJpaRepository deliveryLines;
    private final StockBatchJpaRepository stockBatches;
    private final StockMovementJpaRepository stockMovements;
    private final StockAlertService stockAlertService;
    private final java.time.ZoneId restaurantZone;

    public JpaPurchaseRepository(
            SupplierJpaRepository suppliers,
            ProductJpaRepository products,
            PurchaseOrderJpaRepository orders,
            PurchaseOrderLineJpaRepository orderLines,
            DeliveryJpaRepository deliveries,
            DeliveryLineJpaRepository deliveryLines,
            StockBatchJpaRepository stockBatches,
            StockMovementJpaRepository stockMovements,
            StockAlertService stockAlertService,
            @org.springframework.beans.factory.annotation.Value("${app.restaurant.timezone:UTC}") String timezone) {
        this.suppliers = suppliers;
        this.products = products;
        this.orders = orders;
        this.orderLines = orderLines;
        this.deliveries = deliveries;
        this.deliveryLines = deliveryLines;
        this.stockBatches = stockBatches;
        this.stockMovements = stockMovements;
        this.stockAlertService = stockAlertService;
        this.restaurantZone = java.time.ZoneId.of(timezone);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SupplierInfo> findSuppliers() {
        return suppliers.findAllByActiveTrueOrderByNameAsc().stream()
                .map(s -> new SupplierInfo(s.getId(), s.getName(), s.getContactName(), s.getPhone(), s.getEmail()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductInfo> findProducts() {
        return products.findAllByActiveTrueOrderByNameAsc().stream()
                .map(p -> new ProductInfo(p.getId(), p.getName(), p.getUnit(), p.getCriticalStockLevel()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean supplierExists(UUID supplierId) {
        return suppliers.existsByIdAndActiveTrue(supplierId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean productExists(UUID productId) {
        return products.existsByIdAndActiveTrue(productId);
    }

    @Override
    public void createDraft(UUID orderId, UUID supplierId) {
        SupplierEntity supplier = suppliers.findById(supplierId)
                .filter(SupplierEntity::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("Поставщик не найден: " + supplierId));
        orders.save(new PurchaseOrderEntity(orderId, supplier, PurchaseOrderStatus.DRAFT, Instant.now()));
    }

    @Override
    public PurchaseOrder findOrderForUpdate(UUID orderId) {
        PurchaseOrderEntity order = orders.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Закупка не найдена: " + orderId));

        Map<UUID, BigDecimal> lines = new LinkedHashMap<>();
        for (PurchaseOrderLineEntity line : orderLines.findAllByPurchaseOrder_Id(orderId)) {
            lines.put(line.getProduct().getId(), line.getRequestedQuantity());
        }
        return new PurchaseOrder(orderId, order.getStatus(), lines);
    }

    @Override
    public void saveLine(UUID orderId, UUID productId, BigDecimal quantity) {
        PurchaseOrderEntity order = orders.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Закупка не найдена: " + orderId));
        ProductEntity product = products.findById(productId)
                .filter(ProductEntity::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("Продукт не найден: " + productId));

        PurchaseOrderLineEntity line = orderLines.findByPurchaseOrder_IdAndProduct_Id(orderId, productId)
                .orElseGet(() -> new PurchaseOrderLineEntity(UUID.randomUUID(), order, product,
                        BigDecimal.ZERO, product.getUnit()));
        line.addQuantity(quantity);
        orderLines.save(line);
    }

    @Override
    public void removeLine(UUID orderId, UUID productId) {
        long deleted = orderLines.deleteByPurchaseOrder_IdAndProduct_Id(orderId, productId);
        if (deleted == 0) {
            throw new ResourceNotFoundException("Продукт не найден в закупке.");
        }
    }

    @Override
    public void updateStatus(UUID orderId, PurchaseOrderStatus status) {
        PurchaseOrderEntity order = orders.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Закупка не найдена: " + orderId));
        order.setStatus(status);
        orders.save(order);
    }

    @Override
    public void createDelivery(UUID orderId, UUID deliveryId) {
        PurchaseOrderEntity order = orders.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Закупка не найдена: " + orderId));
        Instant now = Instant.now();
        DeliveryEntity delivery = deliveries.save(new DeliveryEntity(deliveryId, order, now));

        for (PurchaseOrderLineEntity line : orderLines.findAllByPurchaseOrder_Id(orderId)) {
            deliveryLines.save(new DeliveryLineEntity(UUID.randomUUID(), delivery, line));
        }
    }

    @Override
    public void markDeliveryArrived(UUID orderId) {
        DeliveryEntity delivery = deliveries.findByPurchaseOrder_Id(orderId)
                .orElseThrow(() -> new BusinessRuleViolationException("Для закупки не найдена ожидающая поставка."));
        if (!"SHIPPED".equals(delivery.getStatus())) {
            throw new BusinessRuleViolationException("Поставка уже обработана или не была отгружена.");
        }
        delivery.markArrived(Instant.now());
        deliveries.save(delivery);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DeliveryLineInfo> findDeliveryLines(UUID orderId) {
        return deliveries.findByPurchaseOrder_Id(orderId)
                .map(delivery -> deliveryLines.findAllByDelivery_Id(delivery.getId()).stream()
                        .map(this::toDeliveryLineInfo)
                        .toList())
                .orElseGet(List::of);
    }

    @Override
    public void acceptDeliveryLine(UUID deliveryLineId, LocalDate expirationDate) {
        DeliveryLineEntity line = deliveryLines.findById(deliveryLineId)
                .orElseThrow(() -> new ResourceNotFoundException("Строка поставки не найдена: " + deliveryLineId));
        if (!"PENDING".equals(line.getInspectionResult())) {
            throw new BusinessRuleViolationException("Строка поставки уже обработана: " + deliveryLineId);
        }

        line.accept(expirationDate);
        deliveryLines.save(line);

        // The unique source_delivery_line_id also protects against duplicate stock receipt.
        if (!stockBatches.existsBySourceDeliveryLine_Id(deliveryLineId)) {
            Instant now = Instant.now();
            UUID productId = line.getPurchaseOrderLine().getProduct().getId();
            BigDecimal usableBefore = stockAlertService.usableNow(productId);
            StockBatchEntity batch = stockBatches.save(new StockBatchEntity(
                    UUID.randomUUID(), line.getPurchaseOrderLine().getProduct(), line,
                    line.getDeliveredQuantity(), expirationDate, now));
            stockMovements.save(new StockMovementEntity(UUID.randomUUID(), batch, "RECEIPT",
                    line.getDeliveredQuantity(), deliveryLineId, now));
            stockAlertService.reconcile(productId, usableBefore);
        }
    }

    @Override
    public void returnDelivery(UUID orderId) {
        DeliveryEntity delivery = deliveries.findByPurchaseOrder_Id(orderId)
                .orElseThrow(() -> new BusinessRuleViolationException("Поставка не найдена."));
        for (DeliveryLineEntity line : deliveryLines.findAllByDelivery_Id(delivery.getId())) {
            line.reject();
            deliveryLines.save(line);
        }
        delivery.markReturned();
        deliveries.save(delivery);
    }

    @Override
    @Transactional(readOnly = true)
    public PurchaseOrderInfo findOrderInfo(UUID orderId) {
        PurchaseOrderEntity order = orders.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Закупка не найдена: " + orderId));

        List<PurchaseOrderLineInfo> lineInfo = orderLines.findAllByPurchaseOrder_Id(orderId).stream()
                .map(line -> new PurchaseOrderLineInfo(line.getId(), line.getProduct().getId(),
                        line.getProduct().getName(), line.getRequestedQuantity(), line.getUnit()))
                .toList();

        return new PurchaseOrderInfo(order.getId(), order.getSupplier().getId(), order.getSupplier().getName(),
                order.getStatus(), order.getCreatedAt(), lineInfo, findDeliveryLines(orderId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<PurchaseOrderInfo> findAllOrderInfo() {
        return orders.findAll().stream()
                .sorted(java.util.Comparator.comparing(PurchaseOrderEntity::getCreatedAt).reversed())
                .map(order -> findOrderInfo(order.getId()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public com.fastfood.network.purchasing.dto.PagedPurchaseOrders findAllOrderInfo(int page, int size) {
        Page<PurchaseOrderEntity> rows = orders.findAllByOrderByCreatedAtDesc(
                PageRequest.of(Math.max(page, 0), Math.max(Math.min(size, 100), 1)));
        List<PurchaseOrderInfo> content = rows.getContent().stream()
                .map(order -> findOrderInfo(order.getId()))
                .toList();
        return new com.fastfood.network.purchasing.dto.PagedPurchaseOrders(
                content, rows.getNumber(), rows.getSize(),
                rows.getTotalElements(), rows.getTotalPages());
    }

    private DeliveryLineInfo toDeliveryLineInfo(DeliveryLineEntity line) {
        ProductEntity product = line.getPurchaseOrderLine().getProduct();
        return new DeliveryLineInfo(line.getId(), product.getId(), product.getName(),
                line.getDeliveredQuantity(), line.getAcceptedQuantity(), product.getUnit(),
                line.getExpirationDate(), line.getInspectionResult());
    }
}
