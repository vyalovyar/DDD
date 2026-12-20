package com.fastfood.network.purchasing.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(schema = "purchasing", name = "deliveries")
public class DeliveryEntity {

    @Id
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "purchase_order_id", nullable = false, unique = true)
    private PurchaseOrderEntity purchaseOrder;

    @Column(name = "shipped_at")
    private Instant shippedAt;

    @Column(name = "arrived_at")
    private Instant arrivedAt;

    @Column(nullable = false, length = 24)
    private String status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected DeliveryEntity() {
    }

    public DeliveryEntity(UUID id, PurchaseOrderEntity order, Instant now) {
        this.id = id;
        this.purchaseOrder = order;
        this.shippedAt = now;
        this.status = "SHIPPED";
        this.createdAt = now;
    }

    public UUID getId() { return id; }
    public PurchaseOrderEntity getPurchaseOrder() { return purchaseOrder; }
    public Instant getShippedAt() { return shippedAt; }
    public Instant getArrivedAt() { return arrivedAt; }
    public String getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }

    public void markArrived(Instant now) {
        this.status = "ARRIVED";
        this.arrivedAt = now;
    }

    public void markReturned() {
        this.status = "RETURNED";
    }
}
