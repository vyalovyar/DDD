package com.fastfood.network.orders.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.fastfood.network.shared.domain.BusinessRuleViolationException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CustomerOrderLifecycleTest {

    @Test
    void orderBecomesReadyOnlyAfterEveryLineIsReady() {
        CustomerOrder order = new CustomerOrder(UUID.randomUUID(), Instant.parse("2026-01-01T10:00:00Z"));
        order.addLine(UUID.randomUUID(), "Бургер", 1, new BigDecimal("350.00"));
        order.addLine(UUID.randomUUID(), "Картофель", 1, new BigDecimal("150.00"));
        order.submitToKitchen();
        order.startPreparation();

        order.markLineReady(order.lines().getFirst().id());
        assertEquals(OrderStatus.PREPARING, order.status());

        order.markLineReady(order.lines().get(1).id());
        assertEquals(OrderStatus.READY, order.status());
        order.complete();
        assertEquals(OrderStatus.COMPLETED, order.status());
        assertEquals(new BigDecimal("500.00"), order.totalAmount());
    }

    @Test
    void cannotSubmitEmptyOrder() {
        CustomerOrder order = CustomerOrder.create();
        assertThrows(BusinessRuleViolationException.class, order::submitToKitchen);
    }

    @Test
    void cannotChangeOrderAfterItWasSubmitted() {
        CustomerOrder order = CustomerOrder.create();
        order.addLine(UUID.randomUUID(), "Бургер", 1, new BigDecimal("350.00"));
        order.submitToKitchen();
        assertThrows(BusinessRuleViolationException.class,
                () -> order.addLine(UUID.randomUUID(), "Напиток", 1, new BigDecimal("100.00")));
    }

    @Test
    void cancellationIsForbiddenAfterPreparationStarts() {
        CustomerOrder order = CustomerOrder.create();
        order.addLine(UUID.randomUUID(), "Бургер", 1, new BigDecimal("350.00"));
        order.submitToKitchen();
        order.startPreparation();
        assertThrows(BusinessRuleViolationException.class, order::cancel);
    }

    @Test
    void cancellationIsAllowedBeforePreparationStarts() {
        CustomerOrder order = CustomerOrder.create();
        order.addLine(UUID.randomUUID(), "Бургер", 1, new BigDecimal("350.00"));
        order.submitToKitchen();
        order.cancel();
        assertEquals(OrderStatus.CANCELLED, order.status());
    }
}
