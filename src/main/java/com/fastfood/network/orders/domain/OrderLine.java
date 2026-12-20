package com.fastfood.network.orders.domain;

import com.fastfood.network.shared.domain.BusinessRuleViolationException;
import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

/** Immutable line snapshot: menu item name and price are fixed when the line is added. */
public record OrderLine(
        UUID id,
        UUID menuItemId,
        String menuItemName,
        int quantity,
        BigDecimal unitPrice,
        boolean ready) {

    public OrderLine {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(menuItemId, "menuItemId");
        Objects.requireNonNull(menuItemName, "menuItemName");
        Objects.requireNonNull(unitPrice, "unitPrice");
        if (menuItemName.isBlank()) {
            throw new BusinessRuleViolationException("Название позиции не может быть пустым.");
        }
        if (quantity <= 0) {
            throw new BusinessRuleViolationException("Количество позиции должно быть положительным.");
        }
        if (unitPrice.signum() < 0) {
            throw new BusinessRuleViolationException("Цена позиции не может быть отрицательной.");
        }
    }

    public OrderLine withQuantity(int newQuantity) {
        return new OrderLine(id, menuItemId, menuItemName, newQuantity, unitPrice, ready);
    }

    public OrderLine markReady() {
        return ready ? this : new OrderLine(id, menuItemId, menuItemName, quantity, unitPrice, true);
    }

    public BigDecimal lineTotal() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }
}
