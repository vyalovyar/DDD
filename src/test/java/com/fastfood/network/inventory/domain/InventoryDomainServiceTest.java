package com.fastfood.network.inventory.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.fastfood.network.shared.domain.BusinessRuleViolationException;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class InventoryDomainServiceTest {

    private final InventoryDomainService service = new InventoryDomainService();
    private final UUID productId = UUID.randomUUID();
    private final LocalDate today = LocalDate.of(2026, 12, 20);

    @Test
    void consumesBatchesByFefo() {
        StockBatch first = new StockBatch(UUID.randomUUID(), productId, today.plusDays(2), new BigDecimal("3.000"));
        StockBatch second = new StockBatch(UUID.randomUUID(), productId, today.plusDays(5), new BigDecimal("4.000"));

        List<BatchConsumption> result = service.consumeFefo(productId, List.of(second, first), new BigDecimal("5.000"), today);

        assertEquals(new BigDecimal("0.000"), first.remainingQuantity());
        assertEquals(new BigDecimal("2.000"), second.remainingQuantity());
        assertEquals(2, result.size());
        assertEquals(first.id(), result.getFirst().batchId());
    }

    @Test
    void expirationDateIsInclusive() {
        StockBatch batch = new StockBatch(UUID.randomUUID(), productId, today, new BigDecimal("2.000"));
        assertEquals(true, batch.isUsableOn(today));
        assertEquals(false, batch.isUsableOn(today.plusDays(1)));
    }


    @Test
    void usesOlderReceivedBatchFirstWhenExpirationDatesMatch() {
        LocalDate expiration = today.plusDays(3);
        StockBatch receivedLater = new StockBatch(UUID.randomUUID(), productId, expiration,
                Instant.parse("2026-12-19T10:00:00Z"), new BigDecimal("2.000"));
        StockBatch receivedEarlier = new StockBatch(UUID.randomUUID(), productId, expiration,
                Instant.parse("2026-12-18T10:00:00Z"), new BigDecimal("2.000"));

        List<BatchConsumption> result = service.consumeFefo(productId,
                List.of(receivedLater, receivedEarlier), new BigDecimal("1.000"), today);

        assertEquals(receivedEarlier.id(), result.getFirst().batchId());
        assertEquals(new BigDecimal("1.000"), receivedEarlier.remainingQuantity());
        assertEquals(new BigDecimal("2.000"), receivedLater.remainingQuantity());
    }

    @Test
    void excessiveConsumptionFailsWithoutPartialChanges() {
        StockBatch batch = new StockBatch(UUID.randomUUID(), productId, today.plusDays(1), new BigDecimal("3.000"));
        assertThrows(BusinessRuleViolationException.class,
                () -> service.consumeFefo(productId, List.of(batch), new BigDecimal("5.000"), today));
        assertEquals(new BigDecimal("3.000"), batch.remainingQuantity());
    }
}
