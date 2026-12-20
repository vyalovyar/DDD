CREATE SCHEMA IF NOT EXISTS purchasing;
CREATE SCHEMA IF NOT EXISTS inventory;
CREATE SCHEMA IF NOT EXISTS orders;
CREATE SCHEMA IF NOT EXISTS integration;

CREATE TABLE purchasing.suppliers (
    id UUID PRIMARY KEY,
    name VARCHAR(160) NOT NULL,
    contact_name VARCHAR(160),
    phone VARCHAR(40),
    email VARCHAR(254),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE inventory.products (
    id UUID PRIMARY KEY,
    name VARCHAR(160) NOT NULL,
    unit VARCHAR(24) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    critical_stock_level NUMERIC(14,3) NOT NULL DEFAULT 0 CHECK (critical_stock_level >= 0),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_products_name UNIQUE (name)
);

CREATE TABLE purchasing.purchase_orders (
    id UUID PRIMARY KEY,
    supplier_id UUID NOT NULL REFERENCES purchasing.suppliers(id),
    status VARCHAR(24) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    submitted_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_purchase_order_status CHECK (status IN ('DRAFT','SUBMITTED','CONFIRMED','REJECTED','SHIPPED','ARRIVED','ACCEPTED','RETURNED'))
);

CREATE TABLE purchasing.purchase_order_lines (
    id UUID PRIMARY KEY,
    purchase_order_id UUID NOT NULL REFERENCES purchasing.purchase_orders(id) ON DELETE CASCADE,
    product_id UUID NOT NULL REFERENCES inventory.products(id),
    requested_quantity NUMERIC(14,3) NOT NULL CHECK (requested_quantity > 0),
    unit VARCHAR(24) NOT NULL
);
CREATE INDEX ix_purchase_order_lines_order ON purchasing.purchase_order_lines(purchase_order_id);

CREATE TABLE purchasing.deliveries (
    id UUID PRIMARY KEY,
    purchase_order_id UUID NOT NULL UNIQUE REFERENCES purchasing.purchase_orders(id),
    shipped_at TIMESTAMPTZ,
    arrived_at TIMESTAMPTZ,
    status VARCHAR(24) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE purchasing.delivery_lines (
    id UUID PRIMARY KEY,
    delivery_id UUID NOT NULL REFERENCES purchasing.deliveries(id) ON DELETE CASCADE,
    purchase_order_line_id UUID NOT NULL REFERENCES purchasing.purchase_order_lines(id),
    delivered_quantity NUMERIC(14,3) NOT NULL CHECK (delivered_quantity > 0),
    accepted_quantity NUMERIC(14,3) NOT NULL DEFAULT 0 CHECK (accepted_quantity >= 0),
    expiration_date DATE,
    inspection_result VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    CONSTRAINT ck_inspection_result CHECK (inspection_result IN ('PENDING','ACCEPTED','REJECTED')),
    CONSTRAINT ck_accepted_not_more_than_delivered CHECK (accepted_quantity <= delivered_quantity),
    CONSTRAINT ck_delivery_line_all_or_nothing CHECK (accepted_quantity = 0 OR accepted_quantity = delivered_quantity)
);

CREATE TABLE inventory.stock_batches (
    id UUID PRIMARY KEY,
    product_id UUID NOT NULL REFERENCES inventory.products(id),
    source_delivery_line_id UUID UNIQUE REFERENCES purchasing.delivery_lines(id),
    received_quantity NUMERIC(14,3) NOT NULL CHECK (received_quantity > 0),
    remaining_quantity NUMERIC(14,3) NOT NULL CHECK (remaining_quantity >= 0 AND remaining_quantity <= received_quantity),
    expiration_date DATE NOT NULL,
    received_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    version BIGINT NOT NULL DEFAULT 0
);
CREATE INDEX ix_stock_batches_fefo ON inventory.stock_batches(product_id, expiration_date, received_at)
    WHERE remaining_quantity > 0;

CREATE TABLE inventory.stock_movements (
    id UUID PRIMARY KEY,
    batch_id UUID NOT NULL REFERENCES inventory.stock_batches(id),
    movement_type VARCHAR(24) NOT NULL,
    quantity NUMERIC(14,3) NOT NULL CHECK (quantity > 0),
    reference_id UUID,
    occurred_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    note VARCHAR(500),
    CONSTRAINT ck_stock_movement_type CHECK (movement_type IN ('RECEIPT','CONSUMPTION','EXPIRY_WRITE_OFF','COUNT_ADJUSTMENT'))
);
CREATE INDEX ix_stock_movements_batch_time ON inventory.stock_movements(batch_id, occurred_at);

CREATE TABLE inventory.inventory_counts (
    id UUID PRIMARY KEY,
    status VARCHAR(16) NOT NULL,
    started_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    completed_at TIMESTAMPTZ,
    CONSTRAINT ck_inventory_count_status CHECK (status IN ('IN_PROGRESS','COMPLETED','CANCELLED'))
);

CREATE TABLE inventory.inventory_count_lines (
    id UUID PRIMARY KEY,
    inventory_count_id UUID NOT NULL REFERENCES inventory.inventory_counts(id) ON DELETE CASCADE,
    batch_id UUID NOT NULL REFERENCES inventory.stock_batches(id),
    expected_quantity NUMERIC(14,3) NOT NULL CHECK (expected_quantity >= 0),
    counted_quantity NUMERIC(14,3) CHECK (counted_quantity >= 0),
    batch_version_at_count BIGINT NOT NULL,
    applied_at TIMESTAMPTZ,
    CONSTRAINT uq_inventory_count_batch UNIQUE (inventory_count_id, batch_id)
);

CREATE TABLE orders.customer_orders (
    id UUID PRIMARY KEY,
    status VARCHAR(24) NOT NULL,
    currency CHAR(3) NOT NULL DEFAULT 'RUB',
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    submitted_at TIMESTAMPTZ,
    preparation_started_at TIMESTAMPTZ,
    completed_at TIMESTAMPTZ,
    cancelled_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT ck_customer_order_status CHECK (status IN ('DRAFT','SUBMITTED','PREPARING','READY','COMPLETED','CANCELLED'))
);
CREATE INDEX ix_customer_orders_status_created ON orders.customer_orders(status, created_at);
CREATE INDEX ix_customer_orders_completed_at ON orders.customer_orders(completed_at) WHERE status = 'COMPLETED';

CREATE TABLE orders.order_lines (
    id UUID PRIMARY KEY,
    order_id UUID NOT NULL REFERENCES orders.customer_orders(id) ON DELETE CASCADE,
    product_id UUID NOT NULL,
    product_name_snapshot VARCHAR(160) NOT NULL,
    quantity INTEGER NOT NULL CHECK (quantity > 0),
    unit_price_snapshot NUMERIC(12,2) NOT NULL CHECK (unit_price_snapshot >= 0),
    ready_at TIMESTAMPTZ
);
CREATE INDEX ix_order_lines_order ON orders.order_lines(order_id);

-- Transactional Outbox: write the business change and its event in one PostgreSQL transaction.
CREATE TABLE integration.outbox_event (
    event_id UUID PRIMARY KEY,
    aggregate_type VARCHAR(80) NOT NULL,
    aggregate_id UUID NOT NULL,
    event_type VARCHAR(120) NOT NULL,
    payload JSONB NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL,
    available_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    claimed_at TIMESTAMPTZ,
    processed_at TIMESTAMPTZ,
    attempts INTEGER NOT NULL DEFAULT 0 CHECK (attempts >= 0),
    last_error VARCHAR(2000),
    CONSTRAINT uq_outbox_aggregate_event UNIQUE (event_type, aggregate_id)
);
CREATE INDEX ix_outbox_pending ON integration.outbox_event(available_at, occurred_at)
    WHERE processed_at IS NULL;
