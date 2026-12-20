package com.fastfood.network.inventory.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(schema = "inventory", name = "inventory_count_lines")
public class InventoryCountLineEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inventory_count_id", nullable = false)
    private InventoryCountEntity inventoryCount;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "batch_id", nullable = false)
    private StockBatchEntity batch;

    @Column(name = "expected_quantity", nullable = false, precision = 14, scale = 3)
    private BigDecimal expectedQuantity;

    @Column(name = "counted_quantity", precision = 14, scale = 3)
    private BigDecimal countedQuantity;

    @Column(name = "batch_version_at_count", nullable = false)
    private Long batchVersionAtCount;

    @Column(name = "applied_at")
    private Instant appliedAt;

    protected InventoryCountLineEntity() { }

    public InventoryCountLineEntity(UUID id, InventoryCountEntity count, StockBatchEntity batch) {
        this.id = id;
        this.inventoryCount = count;
        this.batch = batch;
        this.expectedQuantity = batch.getRemainingQuantity();
        this.batchVersionAtCount = batch.getVersion() == null ? 0L : batch.getVersion();
    }

    public UUID getId() { return id; }
    public InventoryCountEntity getInventoryCount() { return inventoryCount; }
    public StockBatchEntity getBatch() { return batch; }
    public BigDecimal getExpectedQuantity() { return expectedQuantity; }
    public BigDecimal getCountedQuantity() { return countedQuantity; }
    public Long getBatchVersionAtCount() { return batchVersionAtCount; }
    public Instant getAppliedAt() { return appliedAt; }

    public void setCountedQuantity(BigDecimal quantity) {
        if (quantity == null || quantity.signum() < 0) {
            throw new IllegalArgumentException("Фактический остаток не может быть отрицательным.");
        }
        countedQuantity = quantity;
    }

    public void markApplied(Instant now) { appliedAt = now; }
}
