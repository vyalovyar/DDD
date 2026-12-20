package com.fastfood.network.purchasing.domain;

import com.fastfood.network.shared.domain.BusinessRuleViolationException;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Business rules for a purchase order. This class does not know about Spring or the database. */
public final class PurchaseOrder {

    private final UUID id;
    private final Map<UUID, BigDecimal> lines = new LinkedHashMap<>();
    private PurchaseOrderStatus status;

    public PurchaseOrder(UUID id) {
        this(id, PurchaseOrderStatus.DRAFT, Map.of());
    }

    /** Restores an order loaded from the database. */
    public PurchaseOrder(UUID id, PurchaseOrderStatus status, Map<UUID, BigDecimal> lines) {
        this.id = Objects.requireNonNull(id, "id");
        this.status = Objects.requireNonNull(status, "status");
        this.lines.putAll(Objects.requireNonNull(lines, "lines"));
    }

    public UUID id() { return id; }
    public PurchaseOrderStatus status() { return status; }
    public Map<UUID, BigDecimal> lines() { return Map.copyOf(lines); }

    public void addLine(UUID productId, BigDecimal quantity) {
        ensureStatus(PurchaseOrderStatus.DRAFT, "Изменять можно только черновик закупки.");
        if (productId == null || quantity == null || quantity.signum() <= 0) {
            throw new BusinessRuleViolationException("Для строки закупки нужны продукт и положительное количество.");
        }
        lines.merge(productId, quantity, BigDecimal::add);
    }

    public void removeLine(UUID productId) {
        ensureStatus(PurchaseOrderStatus.DRAFT, "Изменять можно только черновик закупки.");
        if (lines.remove(productId) == null) {
            throw new BusinessRuleViolationException("Продукт не найден в закупке.");
        }
    }

    public void submit() {
        ensureStatus(PurchaseOrderStatus.DRAFT, "Отправить можно только черновик закупки.");
        if (lines.isEmpty()) {
            throw new BusinessRuleViolationException("Нельзя отправить пустой заказ поставщику.");
        }
        status = PurchaseOrderStatus.SUBMITTED;
    }

    public void confirmBySupplier() {
        ensureStatus(PurchaseOrderStatus.SUBMITTED, "Ответ поставщика ожидается после отправки заказа.");
        status = PurchaseOrderStatus.CONFIRMED;
    }

    public void rejectBySupplier() {
        ensureStatus(PurchaseOrderStatus.SUBMITTED, "Поставщик может отклонить только отправленный заказ.");
        status = PurchaseOrderStatus.REJECTED;
    }

    public void markShipped() {
        ensureStatus(PurchaseOrderStatus.CONFIRMED, "Отгрузить можно только подтверждённый заказ.");
        status = PurchaseOrderStatus.SHIPPED;
    }

    public void markArrived() {
        ensureStatus(PurchaseOrderStatus.SHIPPED, "Прибытие фиксируется после отгрузки.");
        status = PurchaseOrderStatus.ARRIVED;
    }

    public void acceptAfterSuccessfulInspection() {
        ensureStatus(PurchaseOrderStatus.ARRIVED, "Принимать можно только прибывшую поставку.");
        status = PurchaseOrderStatus.ACCEPTED;
    }

    public void returnAfterFailedInspection() {
        ensureStatus(PurchaseOrderStatus.ARRIVED, "Возвращать можно только прибывшую поставку.");
        status = PurchaseOrderStatus.RETURNED;
    }

    private void ensureStatus(PurchaseOrderStatus expected, String message) {
        if (status != expected) {
            throw new BusinessRuleViolationException(message);
        }
    }
}
