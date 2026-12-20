package com.fastfood.network.orders.persistence.entity;

import com.fastfood.network.orders.domain.OrderStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(schema = "orders", name = "customer_orders")
public class CustomerOrderEntity {

    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private OrderStatus status;

    @Column(nullable = false, length = 3)
    private String currency = "RUB";

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    @Column(name = "preparation_started_at")
    private Instant preparationStartedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Version
    @Column(nullable = false)
    private Long version;

    protected CustomerOrderEntity() { }

    public CustomerOrderEntity(UUID id, Instant now) {
        this.id = id;
        this.status = OrderStatus.DRAFT;
        this.currency = "RUB";
        this.createdAt = now;
    }

    public UUID getId() { return id; }
    public OrderStatus getStatus() { return status; }
    public String getCurrency() { return currency; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getSubmittedAt() { return submittedAt; }
    public Instant getPreparationStartedAt() { return preparationStartedAt; }
    public Instant getCompletedAt() { return completedAt; }
    public Instant getCancelledAt() { return cancelledAt; }
    public Long getVersion() { return version; }

    public void changeStatus(OrderStatus newStatus, Instant now) {
        this.status = newStatus;
        if (newStatus == OrderStatus.SUBMITTED) submittedAt = now;
        if (newStatus == OrderStatus.PREPARING) preparationStartedAt = now;
        if (newStatus == OrderStatus.COMPLETED) completedAt = now;
        if (newStatus == OrderStatus.CANCELLED) cancelledAt = now;
    }
}
