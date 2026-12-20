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
@Table(schema = "inventory", name = "stock_movements")
public class StockMovementEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "batch_id", nullable = false)
    private StockBatchEntity batch;

    @Column(name = "movement_type", nullable = false, length = 24)
    private String movementType;

    @Column(nullable = false, precision = 14, scale = 3)
    private BigDecimal quantity;

    @Column(name = "reference_id")
    private UUID referenceId;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    @Column(length = 500)
    private String note;

    protected StockMovementEntity() {
    }

    public StockMovementEntity(UUID id, StockBatchEntity batch, String movementType,
                               BigDecimal quantity, UUID referenceId, Instant occurredAt) {
        this(id, batch, movementType, quantity, referenceId, occurredAt, null);
    }

    public StockMovementEntity(UUID id, StockBatchEntity batch, String movementType,
                               BigDecimal quantity, UUID referenceId, Instant occurredAt, String note) {
        this.id = id;
        this.batch = batch;
        this.movementType = movementType;
        this.quantity = quantity;
        this.referenceId = referenceId;
        this.occurredAt = occurredAt;
        this.note = note;
    }

    public UUID getId() { return id; }
    public StockBatchEntity getBatch() { return batch; }
    public String getMovementType() { return movementType; }
    public BigDecimal getQuantity() { return quantity; }
    public UUID getReferenceId() { return referenceId; }
    public Instant getOccurredAt() { return occurredAt; }
    public String getNote() { return note; }
}
