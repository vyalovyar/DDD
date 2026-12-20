package com.fastfood.network.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fastfood.network.integration.outbox.OutboxPublisherService;
import com.fastfood.network.inventory.dto.StockMovementInfo;
import com.fastfood.network.inventory.dto.StockSummaryInfo;
import com.fastfood.network.inventory.service.InventoryService;
import com.fastfood.network.purchasing.domain.PurchaseOrderStatus;
import com.fastfood.network.purchasing.dto.DeliveryLineInfo;
import com.fastfood.network.purchasing.dto.InspectDeliveryRequest;
import com.fastfood.network.purchasing.dto.InspectionLineRequest;
import com.fastfood.network.purchasing.dto.ProductInfo;
import com.fastfood.network.purchasing.dto.PurchaseOrderInfo;
import com.fastfood.network.purchasing.dto.SupplierInfo;
import com.fastfood.network.purchasing.repository.PurchaseRepository;
import com.fastfood.network.purchasing.service.PurchasingService;
import com.fastfood.network.shared.domain.BusinessRuleViolationException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;


@SpringBootTest(properties = "app.analytics.outbox-poll-interval-ms=3600000")
@Transactional
class PurchasingInventoryPostgresIntegrationTest {

    private static final ZoneId RESTAURANT_ZONE = ZoneId.of("Europe/Moscow");

    @Autowired
    private PurchasingService purchasingService;

    @Autowired
    private PurchaseRepository purchaseRepository;

    @Autowired
    private InventoryService inventoryService;

    // Prevent the background publisher from trying to connect to ClickHouse
    // while this test focuses on the PostgreSQL transaction.
    @MockitoBean
    private OutboxPublisherService outboxPublisherService;

    @Test
    void acceptingArrivedDeliveryCreatesStockBatchesAndReceiptMovementsExactlyOnce() {
        List<ProductInfo> products = requireProducts(2);
        PurchaseOrderInfo arrivedOrder = createPurchase(products, true);

        assertEquals(PurchaseOrderStatus.ARRIVED, arrivedOrder.status());
        assertEquals(2, arrivedOrder.deliveryLines().size());

        Map<UUID, BigDecimal> usableBefore = products.stream()
                .collect(Collectors.toMap(ProductInfo::id, product -> usableQuantity(product.id())));

        LocalDate expirationDate = LocalDate.now(RESTAURANT_ZONE).plusDays(45);
        List<InspectionLineRequest> inspectionLines = arrivedOrder.deliveryLines().stream()
                .map(line -> new InspectionLineRequest(line.id(), expirationDate))
                .toList();

        PurchaseOrderInfo acceptedOrder = purchasingService.inspect(
                arrivedOrder.id(), new InspectDeliveryRequest(true, inspectionLines));

        assertEquals(PurchaseOrderStatus.ACCEPTED, acceptedOrder.status());

        for (DeliveryLineInfo deliveryLine : arrivedOrder.deliveryLines()) {
            BigDecimal expectedUsable = usableBefore.get(deliveryLine.productId())
                    .add(deliveryLine.deliveredQuantity());

            assertDecimalEquals(expectedUsable, usableQuantity(deliveryLine.productId()));
            assertEquals(1, receiptMovements(deliveryLine.productId(), deliveryLine.id()).size(),
                    "Для принятой строки поставки должна быть создана ровно одна операция RECEIPT");

            // A second attempt to accept the same delivery line must be rejected.
            assertThrows(BusinessRuleViolationException.class,
                    () -> purchaseRepository.acceptDeliveryLine(deliveryLine.id(), expirationDate));

            assertEquals(1, receiptMovements(deliveryLine.productId(), deliveryLine.id()).size(),
                    "Повторная приёмка не должна создавать второе поступление на склад");
        }
    }

    @Test
    void rejectedDeliveryDoesNotIncreaseUsableStockOrCreateReceiptMovement() {
        ProductInfo product = requireProducts(1).getFirst();
        PurchaseOrderInfo arrivedOrder = createPurchase(List.of(product), true);
        DeliveryLineInfo deliveryLine = arrivedOrder.deliveryLines().getFirst();
        BigDecimal usableBefore = usableQuantity(product.id());

        PurchaseOrderInfo returnedOrder = purchasingService.inspect(
                arrivedOrder.id(), new InspectDeliveryRequest(false, null));

        assertEquals(PurchaseOrderStatus.RETURNED, returnedOrder.status());
        assertDecimalEquals(usableBefore, usableQuantity(product.id()));
        assertTrue(receiptMovements(product.id(), deliveryLine.id()).isEmpty(),
                "Отклонённая поставка не должна создавать складское поступление");
    }

    @Test
    void deliveryCannotBeAcceptedBeforeItArrives() {
        ProductInfo product = requireProducts(1).getFirst();
        PurchaseOrderInfo shippedOrder = createPurchase(List.of(product), false);
        DeliveryLineInfo deliveryLine = shippedOrder.deliveryLines().getFirst();
        BigDecimal usableBefore = usableQuantity(product.id());
        LocalDate expirationDate = LocalDate.now(RESTAURANT_ZONE).plusDays(45);

        assertEquals(PurchaseOrderStatus.SHIPPED, shippedOrder.status());
        assertThrows(BusinessRuleViolationException.class,
                () -> purchasingService.inspect(shippedOrder.id(), new InspectDeliveryRequest(true,
                        List.of(new InspectionLineRequest(deliveryLine.id(), expirationDate)))));

        assertEquals(PurchaseOrderStatus.SHIPPED, purchasingService.getOrder(shippedOrder.id()).status());
        assertDecimalEquals(usableBefore, usableQuantity(product.id()));
        assertTrue(receiptMovements(product.id(), deliveryLine.id()).isEmpty(),
                "До прибытия поставки складские партии создаваться не должны");
    }

    private PurchaseOrderInfo createPurchase(List<ProductInfo> products, boolean markArrived) {
        List<SupplierInfo> suppliers = purchasingService.getSuppliers();
        assertFalse(suppliers.isEmpty(), "Миграция V2 должна создать демонстрационного поставщика");

        PurchaseOrderInfo order = purchasingService.createDraft(suppliers.getFirst().id());

        for (int i = 0; i < products.size(); i++) {
            // Different quantities help verify that the exact received amounts
            // are reflected in the stock summary.
            BigDecimal quantity = BigDecimal.valueOf(i + 2L).setScale(3);
            order = purchasingService.addLine(order.id(), products.get(i).id(), quantity);
        }

        order = purchasingService.submit(order.id());
        order = purchasingService.confirmBySupplier(order.id());
        order = purchasingService.ship(order.id());

        if (markArrived) {
            order = purchasingService.markArrived(order.id());
        }

        return purchasingService.getOrder(order.id());
    }

    private List<ProductInfo> requireProducts(int minimumCount) {
        List<ProductInfo> products = purchasingService.getProducts();
        assertTrue(products.size() >= minimumCount,
                "Для интеграционного сценария нужны демонстрационные продукты из миграции V2");
        return products.subList(0, minimumCount);
    }

    private BigDecimal usableQuantity(UUID productId) {
        return inventoryService.getStockSummary().stream()
                .filter(row -> row.productId().equals(productId))
                .findFirst()
                .map(StockSummaryInfo::usableQuantity)
                .orElseThrow(() -> new AssertionError("Продукт отсутствует в складской сводке: " + productId));
    }

    private List<StockMovementInfo> receiptMovements(UUID productId, UUID deliveryLineId) {
        return inventoryService.getMovements(productId).stream()
                .filter(movement -> "RECEIPT".equals(movement.movementType()))
                .filter(movement -> deliveryLineId.equals(movement.referenceId()))
                .toList();
    }

    private void assertDecimalEquals(BigDecimal expected, BigDecimal actual) {
        assertEquals(0, expected.compareTo(actual),
                () -> "Ожидалось " + expected.toPlainString() + ", получено " + actual.toPlainString());
    }
}
