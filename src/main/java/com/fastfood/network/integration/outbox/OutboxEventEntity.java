package com.fastfood.network.integration.outbox;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(schema = "integration", name = "outbox_event")
public class OutboxEventEntity {

    @Id
    @Column(name = "event_id")
    private UUID eventId;

    @Column(name = "aggregate_type", nullable = false, length = 80)
    private String aggregateType;

    @Column(name = "aggregate_id", nullable = false)
    private UUID aggregateId;

    @Column(name = "event_type", nullable = false, length = 120)
    private String eventType;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "payload", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> payload;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Column(name = "available_at", nullable = false)
    private Instant availableAt;

    @Column(name = "claimed_at")
    private Instant claimedAt;

    @Column(name = "processed_at")
    private Instant processedAt;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "last_error", length = 2000)
    private String lastError;

    protected OutboxEventEntity() { }

    public OutboxEventEntity(UUID eventId, String aggregateType, UUID aggregateId,
                             String eventType, Map<String, Object> payload, Instant occurredAt) {
        this.eventId = eventId;
        this.aggregateType = aggregateType;
        this.aggregateId = aggregateId;
        this.eventType = eventType;
        this.payload = payload;
        this.occurredAt = occurredAt;
        this.availableAt = occurredAt;
        this.attempts = 0;
    }

    public UUID getEventId() { return eventId; }
    public UUID getAggregateId() { return aggregateId; }
    public String getEventType() { return eventType; }
    public Map<String, Object> getPayload() { return payload; }
    public Instant getOccurredAt() { return occurredAt; }
    public Instant getAvailableAt() { return availableAt; }
    public Instant getProcessedAt() { return processedAt; }
    public String getLastError() { return lastError; }
    public int getAttempts() { return attempts; }

    public void markProcessed(Instant now) {
        processedAt = now;
        claimedAt = null;
        lastError = null;
    }

    public void markFailed(Instant now, String error) {
        attempts++;
        claimedAt = null;
        availableAt = now.plusSeconds(Math.min(300L, 5L * attempts));
        lastError = error == null ? "Неизвестная ошибка" : error.substring(0, Math.min(error.length(), 1900));
    }
}
