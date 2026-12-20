package com.fastfood.network.integration.outbox;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OutboxPublisherService {

    private static final String INSERT_COMPLETED_ORDER = """
            INSERT INTO completed_order_events
                (event_id, order_id, completed_at, total_amount, currency)
            VALUES (?, ?, ?, ?, ?)
            """;

    private final OutboxEventJpaRepository events;
    private final JdbcTemplate clickHouse;

    public OutboxPublisherService(OutboxEventJpaRepository events,
                                  @Qualifier("clickHouseJdbcTemplate") JdbcTemplate clickHouse) {
        this.events = events;
        this.clickHouse = clickHouse;
    }

    @Scheduled(fixedDelayString = "${app.analytics.outbox-poll-interval-ms:5000}")
    @Transactional
    public void publishPendingEvents() {
        List<OutboxEventEntity> pending = events.findPendingForUpdate(Instant.now(), PageRequest.of(0, 50));
        for (OutboxEventEntity event : pending) {
            try {
                publish(event);
                event.markProcessed(Instant.now());
            } catch (Exception exception) {
                event.markFailed(Instant.now(), exception.getMessage());
            }
        }
    }

    private void publish(OutboxEventEntity event) {
        if (!"CustomerOrderCompleted".equals(event.getEventType())) {
            throw new IllegalArgumentException("Неизвестный тип события Outbox: " + event.getEventType());
        }
        Map<String, Object> payload = event.getPayload();
        Instant completedAt = Instant.parse(String.valueOf(payload.get("completedAt")));
        BigDecimal totalAmount = new BigDecimal(String.valueOf(payload.get("totalAmount")));
        String currency = String.valueOf(payload.get("currency"));

        clickHouse.update(INSERT_COMPLETED_ORDER,
                event.getEventId(), event.getAggregateId(), Timestamp.from(completedAt), totalAmount, currency);
    }
}
