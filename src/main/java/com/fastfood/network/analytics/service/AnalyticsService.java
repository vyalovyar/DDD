package com.fastfood.network.analytics.service;

import com.fastfood.network.analytics.dto.CompletedOrdersReport;
import com.fastfood.network.analytics.dto.OutboxStatusInfo;
import com.fastfood.network.integration.outbox.OutboxEventJpaRepository;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class AnalyticsService {

    private static final String COMPLETED_ORDERS_REPORT = """
            SELECT count() AS order_count, sum(order_total) AS total_amount
            FROM (
                SELECT order_id, max(total_amount) AS order_total
                FROM completed_order_events
                WHERE completed_at >= ? AND completed_at < ?
                GROUP BY order_id
            )
            """;

    private final JdbcTemplate clickHouse;
    private final OutboxEventJpaRepository outbox;
    private final ZoneId restaurantZone;

    public AnalyticsService(@Qualifier("clickHouseJdbcTemplate") JdbcTemplate clickHouse,
                            OutboxEventJpaRepository outbox,
                            @Value("${app.restaurant.timezone:UTC}") String timezone) {
        this.clickHouse = clickHouse;
        this.outbox = outbox;
        this.restaurantZone = ZoneId.of(timezone);
    }

    public OutboxStatusInfo getOutboxStatus() {
        return new OutboxStatusInfo(outbox.countByProcessedAtIsNull(),
                outbox.countByProcessedAtIsNotNull(), outbox.countByProcessedAtIsNullAndAttemptsGreaterThan(0));
    }

    public CompletedOrdersReport getCompletedOrders(LocalDate from, LocalDate to) {
        if (from == null || to == null || from.isAfter(to)) {
            throw new IllegalArgumentException("Укажите корректный период: дата начала не должна быть позже даты окончания.");
        }
        Timestamp start = Timestamp.from(from.atStartOfDay(restaurantZone).toInstant());
        Timestamp end = Timestamp.from(to.plusDays(1).atStartOfDay(restaurantZone).toInstant());
        Map<String, Object> row = clickHouse.queryForMap(COMPLETED_ORDERS_REPORT, new Object[]{start, end});
        long count = numberValue(row, "order_count").longValue();
        Object amount = valueIgnoreCase(row, "total_amount");
        BigDecimal total = amount == null ? BigDecimal.ZERO : new BigDecimal(amount.toString());
        return new CompletedOrdersReport(from, to, count, total, "RUB");
    }

    private Number numberValue(Map<String, Object> row, String column) {
        Object value = valueIgnoreCase(row, column);
        if (value instanceof Number number) {
            return number;
        }
        if (value == null) {
            return 0L;
        }
        throw new IllegalStateException("ClickHouse вернул некорректное значение для " + column);
    }

    private Object valueIgnoreCase(Map<String, Object> row, String column) {
        return row.entrySet().stream()
                .filter(entry -> entry.getKey().equalsIgnoreCase(column))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse(null);
    }
}
