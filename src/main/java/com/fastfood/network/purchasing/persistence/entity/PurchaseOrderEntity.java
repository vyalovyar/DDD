package com.fastfood.network.purchasing.persistence.entity;

import com.fastfood.network.purchasing.domain.PurchaseOrderStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(schema = "purchasing", name = "purchase_orders")
public class PurchaseOrderEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "supplier_id", nullable = false)
    private SupplierEntity supplier;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private PurchaseOrderStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected PurchaseOrderEntity() {
    }

    public PurchaseOrderEntity(UUID id, SupplierEntity supplier, PurchaseOrderStatus status, Instant now) {
        this.id = id;
        this.supplier = supplier;
        this.status = status;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public SupplierEntity getSupplier() { return supplier; }
    public PurchaseOrderStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getSubmittedAt() { return submittedAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void setStatus(PurchaseOrderStatus status) {
        this.status = status;
        this.updatedAt = Instant.now();
        if (status == PurchaseOrderStatus.SUBMITTED) {
            this.submittedAt = this.updatedAt;
        }
    }
}
