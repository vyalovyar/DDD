package com.fastfood.network.inventory.service;

import static org.mockito.Mockito.*;

import com.fastfood.network.inventory.persistence.entity.ProductEntity;
import com.fastfood.network.inventory.persistence.repository.ProductJpaRepository;
import com.fastfood.network.inventory.persistence.repository.StockAlertJpaRepository;
import com.fastfood.network.inventory.persistence.repository.StockBatchJpaRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class StockAlertServiceTest {
    private ProductJpaRepository products;
    private StockBatchJpaRepository batches;
    private StockAlertJpaRepository alerts;
    private StockAlertService service;

    @BeforeEach
    void setUp() {
        products = mock(ProductJpaRepository.class);
        batches = mock(StockBatchJpaRepository.class);
        alerts = mock(StockAlertJpaRepository.class);
        service = new StockAlertService(products, batches, alerts, "UTC");
    }

    @Test
    void opensAlertOnCrossingAndResolvesWhenRestocked() {
        UUID id = UUID.randomUUID();
        ProductEntity product = mock(ProductEntity.class);
        when(products.findByIdForUpdate(id)).thenReturn(Optional.of(product));
        when(product.isActive()).thenReturn(true);
        when(product.getCriticalStockLevel()).thenReturn(new BigDecimal("5.000"));
        when(product.getName()).thenReturn("Milk");
        when(batches.usableQuantity(eq(id), any())).thenReturn(new BigDecimal("4.000"), new BigDecimal("6.000"));
        when(alerts.existsByProductIdAndResolvedAtIsNull(id)).thenReturn(false, true);

        service.reconcile(id, new BigDecimal("6.000"));
        service.reconcile(id, new BigDecimal("4.000"));

        verify(alerts).save(any());
        verify(alerts).resolveActive(id);
    }

    @Test
    void scheduledReconciliationCreatesAlertForAlreadyCriticalOrExpiredStock() {
        UUID id = UUID.randomUUID();
        ProductEntity product = mock(ProductEntity.class);
        when(products.findAllByActiveTrueOrderByNameAsc()).thenReturn(List.of(product));
        when(product.getId()).thenReturn(id);
        when(products.findByIdForUpdate(id)).thenReturn(Optional.of(product));
        when(product.isActive()).thenReturn(true);
        when(product.getCriticalStockLevel()).thenReturn(new BigDecimal("5.000"));
        when(product.getName()).thenReturn("Milk");
        when(batches.usableQuantity(eq(id), any())).thenReturn(new BigDecimal("2.000"));
        when(alerts.existsByProductIdAndResolvedAtIsNull(id)).thenReturn(false);

        service.reconcileCurrentStock();

        verify(alerts).save(any());
    }
}
