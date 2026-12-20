package com.fastfood.network.integration.outbox;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;

class OutboxPublisherServiceTest {

    private static final Instant COMPLETED_AT = Instant.parse("2026-12-20T12:00:00Z");

    @Test
    void marksEventProcessedAfterSuccessfulClickHouseInsert() {
        OutboxEventJpaRepository repository = mock(OutboxEventJpaRepository.class);
        JdbcTemplate clickHouse = mock(JdbcTemplate.class);
        UUID eventId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        OutboxEventEntity event = event(eventId, orderId);
        when(repository.findPendingForUpdate(any(Instant.class), any(Pageable.class)))
                .thenReturn(List.of(event));

        new OutboxPublisherService(repository, clickHouse).publishPendingEvents();

        assertNotNull(event.getProcessedAt());
        assertEquals(0, event.getAttempts());
        assertNull(event.getLastError());
        verify(clickHouse).update(anyString(), eq(eventId), eq(orderId), any(),
                eq(new BigDecimal("1250.00")), eq("RUB"));
    }

    @Test
    void schedulesRetryWhenClickHouseIsUnavailable() {
        OutboxEventJpaRepository repository = mock(OutboxEventJpaRepository.class);
        JdbcTemplate clickHouse = mock(JdbcTemplate.class);
        OutboxEventEntity event = event(UUID.randomUUID(), UUID.randomUUID());
        when(repository.findPendingForUpdate(any(Instant.class), any(Pageable.class)))
                .thenReturn(List.of(event));
        doThrow(new DataAccessResourceFailureException("ClickHouse is unavailable"))
                .when(clickHouse).update(anyString(), any(), any(), any(), any(), any());

        new OutboxPublisherService(repository, clickHouse).publishPendingEvents();

        assertNull(event.getProcessedAt());
        assertEquals(1, event.getAttempts());
        assertEquals("ClickHouse is unavailable", event.getLastError());
        assertNotNull(event.getAvailableAt());
    }

    @Test
    void retriesFailedEventAfterBackoffAndMarksItProcessedAfterRecovery() {
        OutboxEventJpaRepository repository = mock(OutboxEventJpaRepository.class);
        JdbcTemplate clickHouse = mock(JdbcTemplate.class);
        OutboxEventEntity event = event(UUID.randomUUID(), UUID.randomUUID());
        when(repository.findPendingForUpdate(any(Instant.class), any(Pageable.class)))
                .thenReturn(List.of(event), List.of(event));
        doThrow(new DataAccessResourceFailureException("offline"))
                .doReturn(1).when(clickHouse).update(anyString(), any(), any(), any(), any(), any());
        OutboxPublisherService publisher = new OutboxPublisherService(repository, clickHouse);

        publisher.publishPendingEvents();
        assertNull(event.getProcessedAt());
        assertEquals(1, event.getAttempts());
        assertNotNull(event.getAvailableAt());
        org.springframework.test.util.ReflectionTestUtils.setField(event, "availableAt", Instant.now().minusSeconds(1));
        publisher.publishPendingEvents();

        assertNotNull(event.getProcessedAt());
        assertEquals(1, event.getAttempts());
        assertNull(event.getLastError());
        verify(clickHouse, org.mockito.Mockito.times(2)).update(anyString(), any(), any(), any(), any(), any());
    }

    private OutboxEventEntity event(UUID eventId, UUID orderId) {
        return new OutboxEventEntity(eventId, "CustomerOrder", orderId,
                "CustomerOrderCompleted", Map.of(
                        "orderId", orderId.toString(),
                        "completedAt", COMPLETED_AT.toString(),
                        "totalAmount", "1250.00",
                        "currency", "RUB"), Instant.now());
    }
}
