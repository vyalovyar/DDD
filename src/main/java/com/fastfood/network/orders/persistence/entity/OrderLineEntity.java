package com.fastfood.network.orders.persistence.entity;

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
@Table(schema = "orders", name = "order_lines")
public class OrderLineEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private CustomerOrderEntity order;

    @Column(name = "menu_item_id", nullable = false)
    private UUID menuItemId;

    @Column(name = "menu_item_name_snapshot", nullable = false, length = 160)
    private String menuItemNameSnapshot;

    @Column(nullable = false)
    private Integer quantity;

    @Column(name = "unit_price_snapshot", nullable = false, precision = 12, scale = 2)
    private BigDecimal unitPriceSnapshot;

    @Column(name = "ready_at")
    private Instant readyAt;

    protected OrderLineEntity() { }

    public OrderLineEntity(UUID id, CustomerOrderEntity order, UUID menuItemId,
                           String menuItemName, int quantity, BigDecimal unitPrice) {
        this.id = id;
        this.order = order;
        this.menuItemId = menuItemId;
        this.menuItemNameSnapshot = menuItemName;
        this.quantity = quantity;
        this.unitPriceSnapshot = unitPrice;
    }

    public UUID getId() { return id; }
    public CustomerOrderEntity getOrder() { return order; }
    public UUID getMenuItemId() { return menuItemId; }
    public String getMenuItemNameSnapshot() { return menuItemNameSnapshot; }
    public Integer getQuantity() { return quantity; }
    public BigDecimal getUnitPriceSnapshot() { return unitPriceSnapshot; }
    public Instant getReadyAt() { return readyAt; }

    public void changeQuantity(int quantity) { this.quantity = quantity; }
    public void markReady(Instant now) { if (readyAt == null) readyAt = now; }
    public BigDecimal getLineTotal() { return unitPriceSnapshot.multiply(BigDecimal.valueOf(quantity)); }
}
