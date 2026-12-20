-- Keep the physical PostgreSQL type aligned with the JPA String mapping.
ALTER TABLE orders.customer_orders
    ALTER COLUMN currency TYPE VARCHAR(3)
    USING BTRIM(currency)::VARCHAR(3);
