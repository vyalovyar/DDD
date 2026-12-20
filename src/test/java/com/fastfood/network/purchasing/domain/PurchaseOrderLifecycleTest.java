package com.fastfood.network.purchasing.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.fastfood.network.shared.domain.BusinessRuleViolationException;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PurchaseOrderLifecycleTest {

    @Test
    void acceptedDeliveryFollowsExpectedStateTransitions() {
        PurchaseOrder order = new PurchaseOrder(UUID.randomUUID());
        order.addLine(UUID.randomUUID(), new BigDecimal("10.000"));
        order.submit();
        order.confirmBySupplier();
        order.markShipped();
        order.markArrived();
        order.acceptAfterSuccessfulInspection();
        assertEquals(PurchaseOrderStatus.ACCEPTED, order.status());
    }

    @Test
    void supplierCannotRejectAfterShipment() {
        PurchaseOrder order = new PurchaseOrder(UUID.randomUUID());
        order.addLine(UUID.randomUUID(), new BigDecimal("10.000"));
        order.submit();
        order.confirmBySupplier();
        order.markShipped();
        assertThrows(BusinessRuleViolationException.class, order::rejectBySupplier);
    }

    @Test
    void cannotSubmitEmptyPurchaseOrder() {
        PurchaseOrder order = new PurchaseOrder(UUID.randomUUID());
        assertThrows(BusinessRuleViolationException.class, order::submit);
    }

    @Test
    void cannotChangeLinesAfterSubmittingOrder() {
        PurchaseOrder order = new PurchaseOrder(UUID.randomUUID());
        UUID productId = UUID.randomUUID();
        order.addLine(productId, new BigDecimal("2.000"));
        order.submit();

        assertThrows(BusinessRuleViolationException.class,
                () -> order.addLine(productId, new BigDecimal("1.000")));
    }

    @Test
    void failedInspectionReturnsTheWholeDelivery() {
        PurchaseOrder order = new PurchaseOrder(UUID.randomUUID());
        order.addLine(UUID.randomUUID(), new BigDecimal("3.000"));
        order.submit();
        order.confirmBySupplier();
        order.markShipped();
        order.markArrived();
        order.returnAfterFailedInspection();

        assertEquals(PurchaseOrderStatus.RETURNED, order.status());
    }

    @Test
    void draftLineCanBeRemoved() {
        PurchaseOrder order = new PurchaseOrder(UUID.randomUUID());
        UUID productId = UUID.randomUUID();
        order.addLine(productId, new BigDecimal("3.000"));
        order.removeLine(productId);

        assertEquals(0, order.lines().size());
    }

}
