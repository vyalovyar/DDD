package com.fastfood.network.inventory.domain;

import com.fastfood.network.shared.domain.BusinessRuleViolationException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Domain service implementing FEFO without depending on persistence or Spring. */
public class InventoryDomainService {

    public List<BatchConsumption> consumeFefo(
            UUID productId, List<StockBatch> batches, BigDecimal requestedQuantity, LocalDate restaurantDate) {
        Objects.requireNonNull(productId, "productId");
        Objects.requireNonNull(batches, "batches");
        Objects.requireNonNull(requestedQuantity, "requestedQuantity");
        Objects.requireNonNull(restaurantDate, "restaurantDate");

        if (requestedQuantity.signum() <= 0) {
            throw new BusinessRuleViolationException("Расход должен быть положительным.");
        }

        List<StockBatch> eligible = batches.stream()
                .filter(batch -> batch.productId().equals(productId) && batch.isUsableOn(restaurantDate))
                .sorted(Comparator.comparing(StockBatch::expiresOn)
                        .thenComparing(StockBatch::receivedAt)
                        .thenComparing(StockBatch::id))
                .toList();

        BigDecimal available = eligible.stream()
                .map(StockBatch::remainingQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (available.compareTo(requestedQuantity) < 0) {
            throw new BusinessRuleViolationException("Недостаточно пригодного запаса для расхода.");
        }

        BigDecimal remaining = requestedQuantity;
        List<BatchConsumption> result = new ArrayList<>();
        for (StockBatch batch : eligible) {
            if (remaining.signum() == 0) {
                break;
            }
            BigDecimal consumed = batch.remainingQuantity().min(remaining);
            batch.consume(consumed, restaurantDate);
            result.add(new BatchConsumption(batch.id(), consumed));
            remaining = remaining.subtract(consumed);
        }
        return List.copyOf(result);
    }
}
