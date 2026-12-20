package com.fastfood.network.inventory.domain;

import com.fastfood.network.shared.domain.BusinessRuleViolationException;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/** Stock is tracked by batches; expiration date is inclusive in the restaurant's local date. */
public final class StockBatch {

    private final UUID id;
    private final UUID productId;
    private final LocalDate expiresOn;
    private final Instant receivedAt;
    private BigDecimal remainingQuantity;

    public StockBatch(UUID id, UUID productId, LocalDate expiresOn, BigDecimal remainingQuantity) {
        this(id, productId, expiresOn, Instant.EPOCH, remainingQuantity);
    }

    public StockBatch(UUID id, UUID productId, LocalDate expiresOn, Instant receivedAt,
                      BigDecimal remainingQuantity) {
        this.id = Objects.requireNonNull(id, "id");
        this.productId = Objects.requireNonNull(productId, "productId");
        this.expiresOn = Objects.requireNonNull(expiresOn, "expiresOn");
        this.receivedAt = Objects.requireNonNull(receivedAt, "receivedAt");
        this.remainingQuantity = Objects.requireNonNull(remainingQuantity, "remainingQuantity");
        if (remainingQuantity.signum() < 0) {
            throw new BusinessRuleViolationException("Остаток партии не может быть отрицательным.");
        }
    }

    public UUID id() { return id; }
    public UUID productId() { return productId; }
    public LocalDate expiresOn() { return expiresOn; }
    public Instant receivedAt() { return receivedAt; }
    public BigDecimal remainingQuantity() { return remainingQuantity; }

    public boolean isUsableOn(LocalDate restaurantDate) {
        return !expiresOn.isBefore(restaurantDate) && remainingQuantity.signum() > 0;
    }

    public void consume(BigDecimal quantity, LocalDate restaurantDate) {
        Objects.requireNonNull(quantity, "quantity");
        if (quantity.signum() <= 0) {
            throw new BusinessRuleViolationException("Расход должен быть положительным.");
        }
        if (!isUsableOn(restaurantDate)) {
            throw new BusinessRuleViolationException("Просроченную или пустую партию нельзя расходовать.");
        }
        if (quantity.compareTo(remainingQuantity) > 0) {
            throw new BusinessRuleViolationException("Расход превышает остаток партии.");
        }
        remainingQuantity = remainingQuantity.subtract(quantity);
    }
}
