package com.fastfood.network.inventory.persistence.entity;

import com.fastfood.network.purchasing.persistence.entity.DeliveryLineEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(schema = "inventory", name = "stock_batches")
public class StockBatchEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private ProductEntity product;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_delivery_line_id", unique = true)
    private DeliveryLineEntity sourceDeliveryLine;

    @Column(name = "received_quantity", nullable = false, precision = 14, scale = 3)
    private BigDecimal receivedQuantity;

    @Column(name = "remaining_quantity", nullable = false, precision = 14, scale = 3)
    private BigDecimal remainingQuantity;

    @Column(name = "expiration_date", nullable = false)
    private LocalDate expirationDate;

    @Column(name = "received_at", nullable = false, updatable = false)
    private Instant receivedAt;

    @Version
    @Column(nullable = false)
    private Long version;

    protected StockBatchEntity() {
    }

    public StockBatchEntity(UUID id, ProductEntity product, DeliveryLineEntity sourceDeliveryLine,
                            BigDecimal quantity, LocalDate expirationDate, Instant receivedAt) {
        this.id = id;
        this.product = product;
        this.sourceDeliveryLine = sourceDeliveryLine;
        this.receivedQuantity = quantity;
        this.remainingQuantity = quantity;
        this.expirationDate = expirationDate;
        this.receivedAt = receivedAt;
    }

    public UUID getId() { return id; }
    public ProductEntity getProduct() { return product; }
    public BigDecimal getReceivedQuantity() { return receivedQuantity; }
    public BigDecimal getRemainingQuantity() { return remainingQuantity; }
    public LocalDate getExpirationDate() { return expirationDate; }
    public Instant getReceivedAt() { return receivedAt; }
    public Long getVersion() { return version; }

    public void consume(BigDecimal quantity) {
        if (quantity == null || quantity.signum() <= 0 || quantity.compareTo(remainingQuantity) > 0) {
            throw new IllegalArgumentException("Количество расхода должно быть положительным и не превышать остаток партии.");
        }
        remainingQuantity = remainingQuantity.subtract(quantity);
    }

    public void setRemainingQuantity(BigDecimal quantity) {
        if (quantity == null || quantity.signum() < 0 || quantity.compareTo(receivedQuantity) > 0) {
            throw new IllegalArgumentException("Остаток партии должен быть от нуля до исходного количества.");
        }
        remainingQuantity = quantity;
    }
}
