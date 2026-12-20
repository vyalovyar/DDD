CREATE TABLE orders.menu_items (
    id UUID PRIMARY KEY,
    name VARCHAR(160) NOT NULL,
    unit VARCHAR(24) NOT NULL DEFAULT 'порц.',
    price NUMERIC(12,2) NOT NULL CHECK (price >= 0),
    active BOOLEAN NOT NULL DEFAULT TRUE
);

INSERT INTO orders.menu_items (id, name, unit, price) VALUES
    ('33333333-3333-4333-8333-333333333331', 'Бургер классический', 'шт', 450.00),
    ('33333333-3333-4333-8333-333333333332', 'Картофель фри', 'порц.', 180.00),
    ('33333333-3333-4333-8333-333333333333', 'Чизбургер', 'шт', 390.00),
    ('33333333-3333-4333-8333-333333333334', 'Куриный бургер', 'шт', 410.00),
    ('33333333-3333-4333-8333-333333333335', 'Лимонад', 'шт', 140.00);

-- Orders use a small demo menu only; the full Menu context is outside the required scope.
ALTER TABLE orders.order_lines RENAME COLUMN product_id TO menu_item_id;
ALTER TABLE orders.order_lines RENAME COLUMN product_name_snapshot TO menu_item_name_snapshot;

ALTER TABLE orders.order_lines
    ADD CONSTRAINT fk_order_lines_menu_item
    FOREIGN KEY (menu_item_id) REFERENCES orders.menu_items(id);
