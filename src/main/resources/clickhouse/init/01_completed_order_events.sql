CREATE TABLE IF NOT EXISTS fastfood_analytics.completed_order_events
(
    event_id UUID,
    order_id UUID,
    completed_at DateTime64(3, 'UTC'),
    total_amount Decimal(14, 2),
    currency LowCardinality(String)
)
ENGINE = MergeTree
ORDER BY (order_id, completed_at, event_id);
