package com.fastfood.network.inventory.service;

import java.math.BigDecimal;

/** Decides whether a stock change opens or resolves a manager alert. */
public final class CriticalStockAlertPolicy {
    public enum Action { NONE, OPEN, RESOLVE }

    public Action action(BigDecimal before, BigDecimal after, BigDecimal threshold, boolean alertActive) {
        boolean wasCritical = before.compareTo(threshold) < 0;
        boolean isCritical = after.compareTo(threshold) < 0;
        if (isCritical && !wasCritical && !alertActive) return Action.OPEN;
        if (!isCritical && alertActive) return Action.RESOLVE;
        return Action.NONE;
    }
}
