package com.fastfood.network.inventory.service;

import com.fastfood.network.inventory.persistence.entity.ProductEntity;
import com.fastfood.network.inventory.persistence.entity.StockAlertEntity;
import com.fastfood.network.inventory.persistence.repository.ProductJpaRepository;
import com.fastfood.network.inventory.persistence.repository.StockAlertJpaRepository;
import com.fastfood.network.inventory.persistence.repository.StockBatchJpaRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StockAlertService {
    private final ProductJpaRepository products;
    private final StockBatchJpaRepository batches;
    private final StockAlertJpaRepository alerts;
    private final CriticalStockAlertPolicy policy = new CriticalStockAlertPolicy();
    private final ZoneId zone;

    public StockAlertService(ProductJpaRepository products, StockBatchJpaRepository batches,
            StockAlertJpaRepository alerts, @Value("${app.restaurant.timezone:UTC}") String timezone) {
        this.products = products; this.batches = batches; this.alerts = alerts; this.zone = ZoneId.of(timezone);
    }

    @Transactional
    public void reconcile(UUID productId, java.math.BigDecimal before) {
        ProductEntity product = products.findByIdForUpdate(productId).orElse(null);
        if (product == null || !product.isActive()) return;
        java.math.BigDecimal after = batches.usableQuantity(productId, LocalDate.now(zone));
        boolean active = alerts.existsByProductIdAndResolvedAtIsNull(productId);
        CriticalStockAlertPolicy.Action action = policy.action(before, after, product.getCriticalStockLevel(), active);
        if (action == CriticalStockAlertPolicy.Action.RESOLVE) alerts.resolveActive(productId);
        if (action == CriticalStockAlertPolicy.Action.OPEN) alerts.save(new StockAlertEntity(UUID.randomUUID(), productId,
                product.getName(), after, product.getCriticalStockLevel(), Instant.now()));
    }

    public java.math.BigDecimal usableNow(UUID productId) {
        return batches.usableQuantity(productId, LocalDate.now(zone));
    }

    @Scheduled(fixedDelayString = "${app.inventory.stock-alert-reconcile-ms:60000}")
    @Transactional
    public void reconcileCurrentStock() {
        for (ProductEntity product : products.findAllByActiveTrueOrderByNameAsc()) {
            products.findByIdForUpdate(product.getId()).ifPresent(locked -> {
                java.math.BigDecimal current = batches.usableQuantity(locked.getId(), LocalDate.now(zone));
                boolean active = alerts.existsByProductIdAndResolvedAtIsNull(locked.getId());
                if (current.compareTo(locked.getCriticalStockLevel()) < 0 && !active) {
                    alerts.save(new StockAlertEntity(UUID.randomUUID(), locked.getId(), locked.getName(), current,
                            locked.getCriticalStockLevel(), Instant.now()));
                } else if (current.compareTo(locked.getCriticalStockLevel()) >= 0 && active) {
                    alerts.resolveActive(locked.getId());
                }
            });
        }
    }
}
