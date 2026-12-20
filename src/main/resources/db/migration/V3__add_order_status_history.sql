CREATE TABLE orders.customer_order_status_history (
    id UUID PRIMARY KEY,
    order_id UUID NOT NULL REFERENCES orders.customer_orders(id) ON DELETE CASCADE,
    old_status VARCHAR(24),
    new_status VARCHAR(24) NOT NULL,
    changed_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    note VARCHAR(300)
);
CREATE INDEX ix_order_status_history_order_time
    ON orders.customer_order_status_history(order_id, changed_at);

CREATE INDEX IF NOT EXISTS ix_stock_batches_expiration
    ON inventory.stock_batches(expiration_date, received_at)
    WHERE remaining_quantity > 0;
