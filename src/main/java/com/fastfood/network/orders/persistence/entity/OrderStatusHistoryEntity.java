package com.fastfood.network.orders.persistence.entity;

import com.fastfood.network.orders.domain.OrderStatus;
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
@Table(schema = "orders", name = "customer_order_status_history")
public class OrderStatusHistoryEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private CustomerOrderEntity order;

    @Enumerated(EnumType.STRING)
    @Column(name = "old_status", length = 24)
    private OrderStatus oldStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", nullable = false, length = 24)
    private OrderStatus newStatus;

    @Column(name = "changed_at", nullable = false)
    private Instant changedAt;

    @Column(length = 300)
    private String note;

    protected OrderStatusHistoryEntity() { }

    public UUID getId() { return id; }
    public OrderStatus getOldStatus() { return oldStatus; }
    public OrderStatus getNewStatus() { return newStatus; }
    public Instant getChangedAt() { return changedAt; }
    public String getNote() { return note; }

    public OrderStatusHistoryEntity(UUID id, CustomerOrderEntity order, OrderStatus oldStatus,
                                    OrderStatus newStatus, Instant changedAt, String note) {
        this.id = id;
        this.order = order;
        this.oldStatus = oldStatus;
        this.newStatus = newStatus;
        this.changedAt = changedAt;
        this.note = note;
    }
}
