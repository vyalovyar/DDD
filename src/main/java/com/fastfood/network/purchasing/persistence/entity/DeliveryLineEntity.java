package com.fastfood.network.purchasing.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(schema = "purchasing", name = "delivery_lines")
public class DeliveryLineEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "delivery_id", nullable = false)
    private DeliveryEntity delivery;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "purchase_order_line_id", nullable = false)
    private PurchaseOrderLineEntity purchaseOrderLine;

    @Column(name = "delivered_quantity", nullable = false, precision = 14, scale = 3)
    private BigDecimal deliveredQuantity;

    @Column(name = "accepted_quantity", nullable = false, precision = 14, scale = 3)
    private BigDecimal acceptedQuantity;

    @Column(name = "expiration_date")
    private LocalDate expirationDate;

    @Column(name = "inspection_result", nullable = false, length = 16)
    private String inspectionResult;

    protected DeliveryLineEntity() {
    }

    public DeliveryLineEntity(UUID id, DeliveryEntity delivery, PurchaseOrderLineEntity orderLine) {
        this.id = id;
        this.delivery = delivery;
        this.purchaseOrderLine = orderLine;
        this.deliveredQuantity = orderLine.getRequestedQuantity();
        this.acceptedQuantity = BigDecimal.ZERO;
        this.inspectionResult = "PENDING";
    }

    public UUID getId() { return id; }
    public DeliveryEntity getDelivery() { return delivery; }
    public PurchaseOrderLineEntity getPurchaseOrderLine() { return purchaseOrderLine; }
    public BigDecimal getDeliveredQuantity() { return deliveredQuantity; }
    public BigDecimal getAcceptedQuantity() { return acceptedQuantity; }
    public LocalDate getExpirationDate() { return expirationDate; }
    public String getInspectionResult() { return inspectionResult; }

    public void accept(LocalDate expirationDate) {
        this.acceptedQuantity = this.deliveredQuantity;
        this.expirationDate = expirationDate;
        this.inspectionResult = "ACCEPTED";
    }

    public void reject() {
        this.acceptedQuantity = BigDecimal.ZERO;
        this.inspectionResult = "REJECTED";
    }
}
