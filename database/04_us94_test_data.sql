-- Test data for US-94. Run after docs/schema.sql on the development database.
-- Re-running this script refreshes these dedicated test lots.

START TRANSACTION;

INSERT INTO warehouses (warehouse_name, location, is_active)
SELECT 'US94 Test Warehouse', 'US-94 test data', TRUE
WHERE NOT EXISTS (
    SELECT 1
    FROM warehouses
    WHERE warehouse_name = 'US94 Test Warehouse'
);

INSERT INTO products (
    sku,
    product_name,
    unit,
    cost_price,
    sale_price,
    min_stock,
    max_stock,
    is_active
)
VALUES (
    'US94-TEST-001',
    'Sản phẩm kiểm thử hàng cận hạn US-94',
    'Hộp',
    10000.00,
    15000.00,
    0,
    100,
    TRUE
)
ON DUPLICATE KEY UPDATE
    product_name = 'Sản phẩm kiểm thử hàng cận hạn US-94',
    unit = 'Hộp',
    cost_price = 10000.00,
    sale_price = 15000.00,
    min_stock = 0,
    max_stock = 100,
    is_active = TRUE;

SELECT warehouse_id
INTO @us94_warehouse_id
FROM warehouses
WHERE warehouse_name = 'US94 Test Warehouse'
ORDER BY warehouse_id
LIMIT 1;

SELECT product_id
INTO @us94_product_id
FROM products
WHERE sku = 'US94-TEST-001'
LIMIT 1;

INSERT INTO inventory (
    warehouse_id,
    product_id,
    batch_code,
    manufacture_date,
    expiry_date,
    stock_quantity,
    reserved_quantity
)
VALUES
    (
        @us94_warehouse_id,
        @us94_product_id,
        'US94-NEAR-10D',
        DATE_SUB(CURDATE(), INTERVAL 60 DAY),
        DATE_ADD(CURDATE(), INTERVAL 10 DAY),
        12,
        0
    ),
    (
        @us94_warehouse_id,
        @us94_product_id,
        'US94-NEAR-TODAY',
        DATE_SUB(CURDATE(), INTERVAL 30 DAY),
        CURDATE(),
        5,
        0
    ),
    (
        @us94_warehouse_id,
        @us94_product_id,
        'US94-NEAR-30D',
        DATE_SUB(CURDATE(), INTERVAL 30 DAY),
        DATE_ADD(CURDATE(), INTERVAL 30 DAY),
        2,
        0
    ),
    (
        @us94_warehouse_id,
        @us94_product_id,
        'US94-EXPIRED-3D',
        DATE_SUB(CURDATE(), INTERVAL 90 DAY),
        DATE_SUB(CURDATE(), INTERVAL 3 DAY),
        7,
        0
    ),
    (
        @us94_warehouse_id,
        @us94_product_id,
        'US94-NO-EXPIRY',
        DATE_SUB(CURDATE(), INTERVAL 30 DAY),
        NULL,
        9,
        0
    ),
    (
        @us94_warehouse_id,
        @us94_product_id,
        'US94-OUTSIDE-30D',
        DATE_SUB(CURDATE(), INTERVAL 30 DAY),
        DATE_ADD(CURDATE(), INTERVAL 31 DAY),
        4,
        0
    ),
    (
        @us94_warehouse_id,
        @us94_product_id,
        'US94-ZERO-STOCK',
        DATE_SUB(CURDATE(), INTERVAL 30 DAY),
        DATE_ADD(CURDATE(), INTERVAL 5 DAY),
        0,
        0
    )
ON DUPLICATE KEY UPDATE
    manufacture_date = VALUES(manufacture_date),
    expiry_date = VALUES(expiry_date),
    stock_quantity = VALUES(stock_quantity),
    reserved_quantity = VALUES(reserved_quantity);

COMMIT;

-- Expected: NEAR_EXPIRY = 3 lots / 19 units; EXPIRED = 1 lot / 7 units.
-- NULL expiry, >30-day expiry, and zero-stock rows should not be counted.
SELECT
    @us94_warehouse_id AS us94_warehouse_id,
    @us94_product_id AS us94_product_id;

SELECT
    CASE
        WHEN expiry_date < CURDATE() THEN 'EXPIRED'
        ELSE 'NEAR_EXPIRY'
    END AS expiry_status,
    COUNT(*) AS lot_count,
    SUM(stock_quantity) AS product_quantity
FROM inventory
WHERE warehouse_id = @us94_warehouse_id
  AND product_id = @us94_product_id
  AND expiry_date IS NOT NULL
  AND stock_quantity > 0
  AND expiry_date <= DATE_ADD(CURDATE(), INTERVAL 30 DAY)
GROUP BY expiry_status
ORDER BY expiry_status;
