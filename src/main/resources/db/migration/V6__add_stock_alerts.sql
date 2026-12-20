CREATE TABLE inventory.stock_alerts (
    id UUID PRIMARY KEY,
    product_id UUID NOT NULL REFERENCES inventory.products(id),
    product_name VARCHAR(160) NOT NULL,
    usable_quantity NUMERIC(14,3) NOT NULL,
    critical_stock_level NUMERIC(14,3) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    resolved_at TIMESTAMPTZ
);
CREATE UNIQUE INDEX uq_stock_alert_active_product
    ON inventory.stock_alerts(product_id) WHERE resolved_at IS NULL;
