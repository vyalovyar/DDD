package com.fastfood.network.inventory.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(schema = "inventory", name = "products")
public class ProductEntity {

    @Id
    private UUID id;

    @Column(nullable = false, length = 160)
    private String name;

    @Column(nullable = false, length = 24)
    private String unit;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "critical_stock_level", nullable = false, precision = 14, scale = 3)
    private BigDecimal criticalStockLevel;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ProductEntity() {
    }

    public UUID getId() { return id; }
    public String getName() { return name; }
    public String getUnit() { return unit; }
    public boolean isActive() { return active; }
    public BigDecimal getCriticalStockLevel() { return criticalStockLevel; }
}
