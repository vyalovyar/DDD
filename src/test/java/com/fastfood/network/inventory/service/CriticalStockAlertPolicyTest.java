package com.fastfood.network.inventory.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class CriticalStockAlertPolicyTest {
    private final CriticalStockAlertPolicy policy = new CriticalStockAlertPolicy();
    private final BigDecimal threshold = new BigDecimal("5.000");

    @Test
    void opensOnlyWhenStockCrossesBelowThreshold() {
        assertEquals(CriticalStockAlertPolicy.Action.OPEN,
                policy.action(new BigDecimal("5.000"), new BigDecimal("4.000"), threshold, false));
        assertEquals(CriticalStockAlertPolicy.Action.NONE,
                policy.action(new BigDecimal("6.000"), new BigDecimal("5.000"), threshold, false));
        assertEquals(CriticalStockAlertPolicy.Action.NONE,
                policy.action(new BigDecimal("4.000"), new BigDecimal("3.000"), threshold, true));
    }

    @Test
    void resolvesAfterRestockAndAllowsLaterRecrossing() {
        assertEquals(CriticalStockAlertPolicy.Action.RESOLVE,
                policy.action(new BigDecimal("4.000"), new BigDecimal("5.000"), threshold, true));
        assertEquals(CriticalStockAlertPolicy.Action.OPEN,
                policy.action(new BigDecimal("5.000"), new BigDecimal("4.000"), threshold, false));
    }

    @Test
    void startupAlreadyBelowThresholdDoesNotCreateDuplicateAlert() {
        assertEquals(CriticalStockAlertPolicy.Action.NONE,
                policy.action(new BigDecimal("3.000"), new BigDecimal("2.000"), threshold, false));
    }

    @Test
    void expiryAndWriteOffAreHandledAsAnyDecreaseInUsableStock() {
        assertEquals(CriticalStockAlertPolicy.Action.OPEN,
                policy.action(new BigDecimal("7.000"), new BigDecimal("4.000"), threshold, false));
    }
}
