package com.fastfood.network.orders.service;

import com.fastfood.network.integration.outbox.OutboxEventEntity;
import com.fastfood.network.integration.outbox.OutboxEventJpaRepository;
import com.fastfood.network.orders.domain.CustomerOrder;
import com.fastfood.network.orders.domain.OrderLine;
import com.fastfood.network.orders.domain.OrderStatus;
import com.fastfood.network.orders.dto.CustomerOrderInfo;
import com.fastfood.network.orders.dto.CustomerOrderLineInfo;
import com.fastfood.network.orders.dto.OrderStatusHistoryInfo;
import com.fastfood.network.orders.dto.MenuItemInfo;
import com.fastfood.network.orders.dto.PagedCustomerOrders;
import com.fastfood.network.orders.persistence.entity.CustomerOrderEntity;
import com.fastfood.network.orders.persistence.entity.OrderLineEntity;
import com.fastfood.network.orders.persistence.entity.OrderStatusHistoryEntity;
import com.fastfood.network.orders.persistence.repository.CustomerOrderJpaRepository;
import com.fastfood.network.orders.persistence.repository.OrderLineJpaRepository;
import com.fastfood.network.orders.persistence.repository.OrderStatusHistoryJpaRepository;
import com.fastfood.network.orders.persistence.repository.MenuItemJpaRepository;
import com.fastfood.network.shared.domain.BusinessRuleViolationException;
import com.fastfood.network.shared.web.ResourceNotFoundException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerOrderService {

    private final CustomerOrderJpaRepository orders;
    private final OrderLineJpaRepository lines;
    private final OrderStatusHistoryJpaRepository history;
    private final MenuItemJpaRepository menuItems;
    private final OutboxEventJpaRepository outbox;

    public CustomerOrderService(CustomerOrderJpaRepository orders,
                                OrderLineJpaRepository lines,
                                OrderStatusHistoryJpaRepository history,
                                MenuItemJpaRepository menuItems,
                                OutboxEventJpaRepository outbox) {
        this.orders = orders;
        this.lines = lines;
        this.history = history;
        this.menuItems = menuItems;
        this.outbox = outbox;
    }

    @Transactional
    public CustomerOrderInfo createDraft() {
        CustomerOrderEntity order = orders.save(new CustomerOrderEntity(UUID.randomUUID(), Instant.now()));
        history.save(new OrderStatusHistoryEntity(UUID.randomUUID(), order, null, OrderStatus.DRAFT,
                order.getCreatedAt(), "Заказ создан"));
        return toInfo(order);
    }

    @Transactional(readOnly = true)
    public List<MenuItemInfo> getMenu() {
        return menuItems.findAllByActiveTrueOrderByNameAsc().stream()
                .map(item -> new MenuItemInfo(item.getId(), item.getName(), item.getUnit(), item.getPrice()))
                .toList();
    }

    @Transactional(readOnly = true)
    public CustomerOrderInfo getOrder(UUID orderId) {
        return toInfo(findOrder(orderId));
    }

    @Transactional(readOnly = true)
    public List<OrderStatusHistoryInfo> getHistory(UUID orderId) {
        findOrder(orderId);
        return history.findAllByOrder_IdOrderByChangedAtAsc(orderId).stream()
                .map(item -> new OrderStatusHistoryInfo(item.getId(), item.getOldStatus(),
                        item.getNewStatus(), item.getChangedAt(), item.getNote()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CustomerOrderInfo> getAllOrders() {
        return orders.findAllByOrderByCreatedAtDesc().stream().map(this::toInfo).toList();
    }

    @Transactional(readOnly = true)
    public PagedCustomerOrders getAllOrders(int page, int size) {
        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.max(Math.min(size, 100), 1));
        Page<CustomerOrderEntity> rows =
                orders.findAllByOrderByCreatedAtDesc(pageable);
        List<CustomerOrderInfo> content = rows.getContent().stream()
                .map(this::toInfo)
                .toList();
        return new PagedCustomerOrders(
                content,
                rows.getNumber(),
                rows.getSize(),
                rows.getTotalElements(),
                rows.getTotalPages());
    }

    @Transactional(readOnly = true)
    public List<CustomerOrderInfo> getKitchenBoard() {
        return orders.findAllByStatusInOrderByCreatedAtAsc(
                List.of(OrderStatus.SUBMITTED, OrderStatus.PREPARING, OrderStatus.READY))
                .stream().map(this::toInfo).toList();
    }

    @Transactional
    public CustomerOrderInfo addLine(UUID orderId, UUID menuItemId, int quantity) {
        CustomerOrderEntity order = findOrderForUpdate(orderId);
        ensureStatus(order, OrderStatus.DRAFT, "Состав заказа можно изменять только в статусе DRAFT.");
        if (quantity <= 0) {
            throw new BusinessRuleViolationException("Количество должно быть положительным.");
        }
        var menuItem = menuItems.findByIdAndActiveTrue(menuItemId)
                .orElseThrow(() -> new ResourceNotFoundException("Позиция меню не найдена: " + menuItemId));
        lines.save(new OrderLineEntity(UUID.randomUUID(), order, menuItemId, menuItem.getName(), quantity, menuItem.getPrice()));
        return toInfo(order);
    }

    @Transactional
    public CustomerOrderInfo changeLineQuantity(UUID orderId, UUID lineId, int quantity) {
        CustomerOrderEntity order = findOrderForUpdate(orderId);
        ensureStatus(order, OrderStatus.DRAFT, "Состав заказа можно изменять только в статусе DRAFT.");
        if (quantity <= 0) throw new BusinessRuleViolationException("Количество должно быть положительным.");
        OrderLineEntity line = lines.findByIdAndOrder_Id(lineId, orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Позиция заказа не найдена: " + lineId));
        line.changeQuantity(quantity);
        return toInfo(order);
    }

    @Transactional
    public CustomerOrderInfo removeLine(UUID orderId, UUID lineId) {
        CustomerOrderEntity order = findOrderForUpdate(orderId);
        ensureStatus(order, OrderStatus.DRAFT, "Состав заказа можно изменять только в статусе DRAFT.");
        if (lines.deleteByIdAndOrder_Id(lineId, orderId) == 0) {
            throw new ResourceNotFoundException("Позиция заказа не найдена: " + lineId);
        }
        return toInfo(order);
    }

    @Transactional
    public CustomerOrderInfo submitToKitchen(UUID orderId) {
        CustomerOrderEntity order = findOrderForUpdate(orderId);
        CustomerOrder domainOrder = toDomain(order);
        domainOrder.submitToKitchen();
        changeStatus(order, domainOrder.status(), "Заказ передан на кухню");
        return toInfo(order);
    }

    @Transactional
    public CustomerOrderInfo startPreparation(UUID orderId) {
        CustomerOrderEntity order = findOrderForUpdate(orderId);
        CustomerOrder domainOrder = toDomain(order);
        domainOrder.startPreparation();
        changeStatus(order, domainOrder.status(), "Приготовление начато");
        return toInfo(order);
    }

    @Transactional
    public CustomerOrderInfo markLineReady(UUID orderId, UUID lineId) {
        CustomerOrderEntity order = findOrderForUpdate(orderId);
        CustomerOrder domainOrder = toDomain(order);
        domainOrder.markLineReady(lineId);
        OrderLineEntity line = lines.findByIdAndOrder_Id(lineId, orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Позиция заказа не найдена: " + lineId));
        line.markReady(Instant.now());
        if (domainOrder.status() == OrderStatus.READY) {
            changeStatus(order, OrderStatus.READY, "Все позиции заказа приготовлены");
        }
        return toInfo(order);
    }

    @Transactional
    public CustomerOrderInfo complete(UUID orderId) {
        CustomerOrderEntity order = findOrderForUpdate(orderId);
        CustomerOrder domainOrder = toDomain(order);
        domainOrder.complete();
        Instant now = Instant.now();
        BigDecimal total = calculateTotal(orderId);
        changeStatus(order, OrderStatus.COMPLETED, "Заказ выдан посетителю");
        Map<String, Object> payload = Map.of(
                "orderId", orderId.toString(),
                "completedAt", now.toString(),
                "totalAmount", total.toPlainString(),
                "currency", order.getCurrency());
        outbox.save(new OutboxEventEntity(UUID.randomUUID(), "CustomerOrder", orderId,
                "CustomerOrderCompleted", payload, now));
        return toInfo(order);
    }

    @Transactional
    public CustomerOrderInfo cancel(UUID orderId) {
        CustomerOrderEntity order = findOrderForUpdate(orderId);
        CustomerOrder domainOrder = toDomain(order);
        domainOrder.cancel();
        changeStatus(order, domainOrder.status(), "Заказ отменён");
        return toInfo(order);
    }

    private CustomerOrderEntity findOrder(UUID id) {
        return orders.findById(id).orElseThrow(() -> new ResourceNotFoundException("Заказ не найден: " + id));
    }

    private CustomerOrderEntity findOrderForUpdate(UUID id) {
        return orders.findByIdForUpdate(id).orElseThrow(() -> new ResourceNotFoundException("Заказ не найден: " + id));
    }

    private void ensureStatus(CustomerOrderEntity order, OrderStatus expected, String message) {
        if (order.getStatus() != expected) throw new BusinessRuleViolationException(message);
    }

    private CustomerOrder toDomain(CustomerOrderEntity order) {
        List<OrderLine> domainLines = lines.findAllByOrder_IdOrderByIdAsc(order.getId()).stream()
                .map(line -> new OrderLine(line.getId(), line.getMenuItemId(), line.getMenuItemNameSnapshot(),
                        line.getQuantity(), line.getUnitPriceSnapshot(), line.getReadyAt() != null))
                .toList();
        return new CustomerOrder(order.getId(), order.getCreatedAt(), order.getStatus(), domainLines);
    }

    private void changeStatus(CustomerOrderEntity order, OrderStatus newStatus, String note) {
        OrderStatus oldStatus = order.getStatus();
        Instant now = Instant.now();
        order.changeStatus(newStatus, now);
        history.save(new OrderStatusHistoryEntity(UUID.randomUUID(), order, oldStatus, newStatus, now, note));
    }

    private BigDecimal calculateTotal(UUID orderId) {
        return lines.findAllByOrder_IdOrderByIdAsc(orderId).stream()
                .map(OrderLineEntity::getLineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private CustomerOrderInfo toInfo(CustomerOrderEntity order) {
        List<OrderLineEntity> orderLines = lines.findAllByOrder_IdOrderByIdAsc(order.getId());
        List<CustomerOrderLineInfo> lineInfos = orderLines.stream().map(line -> new CustomerOrderLineInfo(
                line.getId(), line.getMenuItemId(), line.getMenuItemNameSnapshot(), line.getQuantity(),
                line.getUnitPriceSnapshot(), line.getLineTotal(), line.getReadyAt() != null, line.getReadyAt())).toList();
        BigDecimal total = orderLines.stream().map(OrderLineEntity::getLineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new CustomerOrderInfo(order.getId(), order.getStatus(), order.getCurrency(), order.getCreatedAt(),
                order.getSubmittedAt(), order.getPreparationStartedAt(), order.getCompletedAt(),
                order.getCancelledAt(), total, lineInfos);
    }
}
