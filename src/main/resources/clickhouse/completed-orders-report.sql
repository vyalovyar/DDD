-- Idempotent analytical projection: duplicate delivery of an outbox event does not
-- count the same order more than once. Period is based on the restaurant-local time
-- converted to UTC boundaries by the application.
SELECT
    count() AS order_count,
    ifNull(sum(order_amount), 0) AS total_amount,
    any(currency) AS currency
FROM
(
    SELECT
        order_id,
        max(total_amount) AS order_amount,
        any(currency) AS currency
    FROM fastfood_analytics.completed_order_events
    WHERE completed_at >= {from_utc:DateTime64(3, 'UTC')}
      AND completed_at <  {to_utc:DateTime64(3, 'UTC')}
    GROUP BY order_id
);
