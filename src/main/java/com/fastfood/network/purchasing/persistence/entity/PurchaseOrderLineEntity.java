package com.fastfood.network.purchasing.persistence.entity;

import com.fastfood.network.inventory.persistence.entity.ProductEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(schema = "purchasing", name = "purchase_order_lines")
public class PurchaseOrderLineEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "purchase_order_id", nullable = false)
    private PurchaseOrderEntity purchaseOrder;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private ProductEntity product;

    @Column(name = "requested_quantity", nullable = false, precision = 14, scale = 3)
    private BigDecimal requestedQuantity;

    @Column(nullable = false, length = 24)
    private String unit;

    protected PurchaseOrderLineEntity() {
    }

    public PurchaseOrderLineEntity(UUID id, PurchaseOrderEntity order, ProductEntity product,
                                   BigDecimal quantity, String unit) {
        this.id = id;
        this.purchaseOrder = order;
        this.product = product;
        this.requestedQuantity = quantity;
        this.unit = unit;
    }

    public UUID getId() { return id; }
    public PurchaseOrderEntity getPurchaseOrder() { return purchaseOrder; }
    public ProductEntity getProduct() { return product; }
    public BigDecimal getRequestedQuantity() { return requestedQuantity; }
    public String getUnit() { return unit; }

    public void addQuantity(BigDecimal quantity) {
        this.requestedQuantity = this.requestedQuantity.add(quantity);
    }
}
