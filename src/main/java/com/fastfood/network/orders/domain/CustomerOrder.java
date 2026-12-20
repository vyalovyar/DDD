package com.fastfood.network.orders.domain;

import com.fastfood.network.shared.domain.BusinessRuleViolationException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Aggregate root for the visitor order lifecycle. It has no Spring/JPA dependencies. */
public final class CustomerOrder {

    private final UUID id;
    private final Instant createdAt;
    private final Map<UUID, OrderLine> lines = new LinkedHashMap<>();
    private OrderStatus status;

    public CustomerOrder(UUID id, Instant createdAt) {
        this.id = Objects.requireNonNull(id, "id");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.status = OrderStatus.DRAFT;
    }

    /** Restores an order from persisted state so the same domain rules apply to API commands. */
    public CustomerOrder(UUID id, Instant createdAt, OrderStatus status, List<OrderLine> existingLines) {
        this.id = Objects.requireNonNull(id, "id");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.status = Objects.requireNonNull(status, "status");
        for (OrderLine line : existingLines) {
            this.lines.put(line.id(), line);
        }
    }

    public static CustomerOrder create() {
        return new CustomerOrder(UUID.randomUUID(), Instant.now());
    }

    public UUID id() {
        return id;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public OrderStatus status() {
        return status;
    }

    public List<OrderLine> lines() {
        return Collections.unmodifiableList(new ArrayList<>(lines.values()));
    }

    public void addLine(UUID menuItemId, String menuItemName, int quantity, BigDecimal unitPrice) {
        ensureDraft();
        OrderLine line = new OrderLine(UUID.randomUUID(), menuItemId, menuItemName, quantity, unitPrice, false);
        lines.put(line.id(), line);
    }

    public void changeLineQuantity(UUID lineId, int quantity) {
        ensureDraft();
        OrderLine line = requireLine(lineId);
        lines.put(lineId, line.withQuantity(quantity));
    }

    public void removeLine(UUID lineId) {
        ensureDraft();
        if (lines.remove(lineId) == null) {
            throw new BusinessRuleViolationException("Позиция заказа не найдена.");
        }
    }

    public void submitToKitchen() {
        ensureStatus(OrderStatus.DRAFT, "На кухню можно передать только черновик заказа.");
        if (lines.isEmpty()) {
            throw new BusinessRuleViolationException("Нельзя передать на кухню пустой заказ.");
        }
        status = OrderStatus.SUBMITTED;
    }

    public void startPreparation() {
        ensureStatus(OrderStatus.SUBMITTED, "Приготовление можно начать только для переданного на кухню заказа.");
        status = OrderStatus.PREPARING;
    }

    public void markLineReady(UUID lineId) {
        ensureStatus(OrderStatus.PREPARING, "Готовность позиций можно отмечать во время приготовления.");
        OrderLine line = requireLine(lineId);
        lines.put(lineId, line.markReady());
        if (lines.values().stream().allMatch(OrderLine::ready)) {
            status = OrderStatus.READY;
        }
    }

    public void complete() {
        ensureStatus(OrderStatus.READY, "Выдать можно только полностью готовый заказ.");
        status = OrderStatus.COMPLETED;
    }

    /** Cancellation is allowed until preparation begins (DRAFT or SUBMITTED). */
    public void cancel() {
        if (status != OrderStatus.DRAFT && status != OrderStatus.SUBMITTED) {
            throw new BusinessRuleViolationException("Нельзя отменить заказ после начала приготовления.");
        }
        status = OrderStatus.CANCELLED;
    }

    public BigDecimal totalAmount() {
        return lines.values().stream()
                .map(OrderLine::lineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private OrderLine requireLine(UUID lineId) {
        OrderLine line = lines.get(lineId);
        if (line == null) {
            throw new BusinessRuleViolationException("Позиция заказа не найдена.");
        }
        return line;
    }

    private void ensureDraft() {
        ensureStatus(OrderStatus.DRAFT, "Состав заказа можно изменять только в статусе DRAFT.");
    }

    private void ensureStatus(OrderStatus expected, String message) {
        if (status != expected) {
            throw new BusinessRuleViolationException(message);
        }
    }
}
