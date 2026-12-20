-- A purchase order may contain a product only once. Repeated additions increase its quantity.
CREATE UNIQUE INDEX IF NOT EXISTS uq_purchase_order_lines_order_product
    ON purchasing.purchase_order_lines (purchase_order_id, product_id);

-- Demo data makes the first purchasing scenario immediately testable in the web API.
INSERT INTO purchasing.suppliers (id, name, contact_name, phone, email)
VALUES ('11111111-1111-4111-8111-111111111111', 'ООО «Продукты Сервис»', 'Иван Петров', '+7 900 000-00-01', 'supplier@example.test')
ON CONFLICT (id) DO NOTHING;

INSERT INTO inventory.products (id, name, unit, critical_stock_level)
VALUES
    ('22222222-2222-4222-8222-222222222221', 'Картофель', 'кг', 10),
    ('22222222-2222-4222-8222-222222222222', 'Говядина', 'кг', 8),
    ('22222222-2222-4222-8222-222222222223', 'Булочка для бургера', 'шт', 30)
ON CONFLICT DO NOTHING;
