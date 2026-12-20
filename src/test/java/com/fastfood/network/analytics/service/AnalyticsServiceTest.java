package com.fastfood.network.analytics.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fastfood.network.analytics.dto.CompletedOrdersReport;
import com.fastfood.network.analytics.dto.OutboxStatusInfo;
import com.fastfood.network.integration.outbox.OutboxEventJpaRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;

class AnalyticsServiceTest {

    @Test
    void reportUsesClickHouseAndCountsOneRowPerOrder() {
        JdbcTemplate clickHouse = mock(JdbcTemplate.class);
        OutboxEventJpaRepository outbox = mock(OutboxEventJpaRepository.class);
        when(clickHouse.queryForMap(anyString(), any(Object[].class))).thenReturn(Map.of(
                "order_count", 3L,
                "total_amount", new BigDecimal("1250.00")));
        AnalyticsService service = new AnalyticsService(clickHouse, outbox, "Europe/Moscow");

        CompletedOrdersReport report = service.getCompletedOrders(
                LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 20));

        assertEquals(3L, report.orderCount());
        assertEquals(new BigDecimal("1250.00"), report.totalAmount());
        assertEquals("RUB", report.currency());
        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object[]> parameters = ArgumentCaptor.forClass(Object[].class);
        verify(clickHouse).queryForMap(sql.capture(), parameters.capture());
        assertTrue(sql.getValue().contains("GROUP BY order_id"));
        assertEquals(2, parameters.getValue().length);
    }

    @Test
    void rejectsInvalidReportPeriod() {
        AnalyticsService service = new AnalyticsService(mock(JdbcTemplate.class),
                mock(OutboxEventJpaRepository.class), "Europe/Moscow");
        assertThrows(IllegalArgumentException.class,
                () -> service.getCompletedOrders(LocalDate.of(2026, 12, 21), LocalDate.of(2026, 12, 20)));
    }

    @Test
    void usesRestaurantLocalDayAsHalfOpenUtcRangeAcrossDstBoundary() {
        JdbcTemplate clickHouse = mock(JdbcTemplate.class);
        when(clickHouse.queryForMap(anyString(), any(Object[].class))).thenReturn(Map.of(
                "order_count", 0L, "total_amount", BigDecimal.ZERO));
        AnalyticsService service = new AnalyticsService(clickHouse,
                mock(OutboxEventJpaRepository.class), "America/New_York");

        service.getCompletedOrders(LocalDate.of(2026, 3, 8), LocalDate.of(2026, 3, 8));

        ArgumentCaptor<Object[]> args = ArgumentCaptor.forClass(Object[].class);
        verify(clickHouse).queryForMap(anyString(), args.capture());
        assertEquals(Instant.parse("2026-03-08T05:00:00Z"), ((Timestamp) args.getValue()[0]).toInstant());
        assertEquals(Instant.parse("2026-03-09T04:00:00Z"), ((Timestamp) args.getValue()[1]).toInstant());
    }

    @Test
    void reportsOutboxDeliveryState() {
        OutboxEventJpaRepository outbox = mock(OutboxEventJpaRepository.class);
        when(outbox.countByProcessedAtIsNull()).thenReturn(2L);
        when(outbox.countByProcessedAtIsNotNull()).thenReturn(7L);
        when(outbox.countByProcessedAtIsNullAndAttemptsGreaterThan(0)).thenReturn(1L);
        AnalyticsService service = new AnalyticsService(mock(JdbcTemplate.class), outbox, "Europe/Moscow");

        OutboxStatusInfo status = service.getOutboxStatus();

        assertEquals(new OutboxStatusInfo(2L, 7L, 1L), status);
    }
}
