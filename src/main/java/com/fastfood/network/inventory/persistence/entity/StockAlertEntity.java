package com.fastfood.network.inventory.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(schema = "inventory", name = "stock_alerts")
public class StockAlertEntity {
    @Id private UUID id;
    @Column(name = "product_id", nullable = false) private UUID productId;
    @Column(name = "product_name", nullable = false) private String productName;
    @Column(name = "usable_quantity", nullable = false, precision = 14, scale = 3) private BigDecimal usableQuantity;
    @Column(name = "critical_stock_level", nullable = false, precision = 14, scale = 3) private BigDecimal criticalStockLevel;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "resolved_at") private Instant resolvedAt;
    protected StockAlertEntity() { }
    public StockAlertEntity(UUID id, UUID productId, String productName, BigDecimal usableQuantity,
                            BigDecimal criticalStockLevel, Instant createdAt) {
        this.id = id; this.productId = productId; this.productName = productName;
        this.usableQuantity = usableQuantity; this.criticalStockLevel = criticalStockLevel; this.createdAt = createdAt;
    }
    public UUID getId() { return id; }
    public UUID getProductId() { return productId; }
    public String getProductName() { return productName; }
    public BigDecimal getUsableQuantity() { return usableQuantity; }
    public BigDecimal getCriticalStockLevel() { return criticalStockLevel; }
    public Instant getCreatedAt() { return createdAt; }
}
