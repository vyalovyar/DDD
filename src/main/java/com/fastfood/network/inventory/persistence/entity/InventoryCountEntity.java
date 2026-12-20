package com.fastfood.network.inventory.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(schema = "inventory", name = "inventory_counts")
public class InventoryCountEntity {

    @Id
    private UUID id;

    @Column(nullable = false, length = 16)
    private String status;

    @Column(name = "started_at", nullable = false, updatable = false)
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    protected InventoryCountEntity() { }

    public InventoryCountEntity(UUID id, Instant startedAt) {
        this.id = id;
        this.status = "IN_PROGRESS";
        this.startedAt = startedAt;
    }

    public UUID getId() { return id; }
    public String getStatus() { return status; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getCompletedAt() { return completedAt; }

    public void complete(Instant now) {
        if (!"IN_PROGRESS".equals(status)) {
            throw new IllegalStateException("Инвентаризация уже завершена.");
        }
        status = "COMPLETED";
        completedAt = now;
    }
}
