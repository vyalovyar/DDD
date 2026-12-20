package com.fastfood.network.purchasing.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fastfood.network.purchasing.domain.PurchaseOrder;
import com.fastfood.network.purchasing.domain.PurchaseOrderStatus;
import com.fastfood.network.purchasing.dto.DeliveryLineInfo;
import com.fastfood.network.purchasing.dto.InspectDeliveryRequest;
import com.fastfood.network.purchasing.dto.InspectionLineRequest;
import com.fastfood.network.purchasing.repository.PurchaseRepository;
import com.fastfood.network.shared.domain.BusinessRuleViolationException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class PurchasingServiceTest {

    private static final UUID ORDER_ID = UUID.randomUUID();
    private static final UUID PRODUCT_ID = UUID.randomUUID();
    private static final UUID DELIVERY_LINE_ID = UUID.randomUUID();
    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("UTC"));

    @Test
    void successfulInspectionAcceptsEveryLineAndUpdatesOrderStatus() {
        PurchaseRepository repository = arrivedOrderRepository();
        PurchasingService service = new PurchasingService(repository, "UTC");
        LocalDate expirationDate = TODAY.plusDays(5);

        service.inspect(ORDER_ID, new InspectDeliveryRequest(true,
                List.of(new InspectionLineRequest(DELIVERY_LINE_ID, expirationDate))));

        verify(repository).acceptDeliveryLine(DELIVERY_LINE_ID, expirationDate);
        verify(repository).updateStatus(ORDER_ID, PurchaseOrderStatus.ACCEPTED);
        verify(repository, never()).returnDelivery(ORDER_ID);
    }

    @Test
    void failedInspectionReturnsDeliveryWithoutCreatingStockReceipt() {
        PurchaseRepository repository = arrivedOrderRepository();
        PurchasingService service = new PurchasingService(repository, "UTC");

        service.inspect(ORDER_ID, new InspectDeliveryRequest(false, null));

        verify(repository).returnDelivery(ORDER_ID);
        verify(repository).updateStatus(ORDER_ID, PurchaseOrderStatus.RETURNED);
        verify(repository, never()).acceptDeliveryLine(eq(DELIVERY_LINE_ID), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void expiredProductCannotBeAccepted() {
        PurchaseRepository repository = arrivedOrderRepository();
        PurchasingService service = new PurchasingService(repository, "UTC");

        assertThrows(BusinessRuleViolationException.class,
                () -> service.inspect(ORDER_ID, new InspectDeliveryRequest(true,
                        List.of(new InspectionLineRequest(DELIVERY_LINE_ID, TODAY.minusDays(1))))));

        verify(repository, never()).acceptDeliveryLine(eq(DELIVERY_LINE_ID), org.mockito.ArgumentMatchers.any());
        verify(repository, never()).updateStatus(eq(ORDER_ID), eq(PurchaseOrderStatus.ACCEPTED));
    }

    private PurchaseRepository arrivedOrderRepository() {
        PurchaseRepository repository = mock(PurchaseRepository.class);
        PurchaseOrder order = new PurchaseOrder(ORDER_ID, PurchaseOrderStatus.ARRIVED,
                Map.of(PRODUCT_ID, new BigDecimal("10.000")));
        DeliveryLineInfo line = new DeliveryLineInfo(DELIVERY_LINE_ID, PRODUCT_ID,
                "Картофель", new BigDecimal("10.000"), BigDecimal.ZERO,
                "кг", null, "PENDING");
        when(repository.findOrderForUpdate(ORDER_ID)).thenReturn(order);
        when(repository.findDeliveryLines(ORDER_ID)).thenReturn(List.of(line));
        return repository;
    }
}
