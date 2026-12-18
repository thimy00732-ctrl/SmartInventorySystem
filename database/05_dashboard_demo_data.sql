-- Data demo cho Dashboard US-95, US-96 va US-97 (MySQL 8).
-- Chi tao san pham demo neu chua co va them phieu giao dich COMPLETED.
-- Khong thay doi inventory/stock_quantity; dung de kiem tra bieu do giao dich.
USE warehouse_db;

SET @demo_user_id := (
    SELECT user_id
    FROM users
    WHERE role = 'ADMIN' AND status = 'ACTIVE'
    ORDER BY user_id
    LIMIT 1
);
SET @demo_warehouse_id := (
    SELECT warehouse_id
    FROM warehouses
    WHERE is_active = TRUE
    ORDER BY warehouse_id
    LIMIT 1
);
SET @demo_category_id := (
    SELECT category_id
    FROM categories
    WHERE is_active = TRUE
    ORDER BY category_id
    LIMIT 1
);

-- Kiem tra cac ID duoc chon. Dung neu ca ba gia tri khac NULL.
SELECT
    @demo_user_id AS admin_user_id,
    @demo_warehouse_id AS warehouse_id,
    @demo_category_id AS category_id;

START TRANSACTION;

INSERT INTO products (
    sku, product_name, category_id, unit, cost_price, sale_price,
    min_stock, max_stock, is_active
)
SELECT
    'DEMO-DASHBOARD-US95-A',
    'Demo Dashboard - Mat hang A',
    @demo_category_id,
    'Cai',
    25000.00,
    35000.00,
    10,
    500,
    TRUE
FROM DUAL
WHERE @demo_category_id IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM products WHERE sku = 'DEMO-DASHBOARD-US95-A'
  );

INSERT INTO products (
    sku, product_name, category_id, unit, cost_price, sale_price,
    min_stock, max_stock, is_active
)
SELECT
    'DEMO-DASHBOARD-US95-B',
    'Demo Dashboard - Mat hang B',
    @demo_category_id,
    'Hop',
    40000.00,
    55000.00,
    10,
    500,
    TRUE
FROM DUAL
WHERE @demo_category_id IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM products WHERE sku = 'DEMO-DASHBOARD-US95-B'
  );

INSERT INTO transactions (
    warehouse_id, user_id, transaction_type, transaction_subtype,
    status, note, completed_at
)
SELECT
    @demo_warehouse_id, @demo_user_id, 'IMPORT', 'PURCHASE',
    'COMPLETED', 'DEMO-DASHBOARD-US95-IMPORT-1',
    CURRENT_TIMESTAMP - INTERVAL 3 DAY
FROM DUAL
WHERE @demo_warehouse_id IS NOT NULL
  AND @demo_user_id IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM transactions
      WHERE note = 'DEMO-DASHBOARD-US95-IMPORT-1'
  );

INSERT INTO transactions (
    warehouse_id, user_id, transaction_type, transaction_subtype,
    status, note, completed_at
)
SELECT
    @demo_warehouse_id, @demo_user_id, 'IMPORT', 'PURCHASE',
    'COMPLETED', 'DEMO-DASHBOARD-US95-IMPORT-2',
    CURRENT_TIMESTAMP - INTERVAL 2 DAY
FROM DUAL
WHERE @demo_warehouse_id IS NOT NULL
  AND @demo_user_id IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM transactions
      WHERE note = 'DEMO-DASHBOARD-US95-IMPORT-2'
  );

INSERT INTO transactions (
    warehouse_id, user_id, transaction_type, transaction_subtype,
    status, note, completed_at
)
SELECT
    @demo_warehouse_id, @demo_user_id, 'EXPORT', 'SALE',
    'COMPLETED', 'DEMO-DASHBOARD-US95-EXPORT-1',
    CURRENT_TIMESTAMP - INTERVAL 1 DAY
FROM DUAL
WHERE @demo_warehouse_id IS NOT NULL
  AND @demo_user_id IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM transactions
      WHERE note = 'DEMO-DASHBOARD-US95-EXPORT-1'
  );

INSERT INTO transaction_details (
    transaction_id, product_id, batch_code, quantity, unit_price
)
SELECT
    t.transaction_id,
    p.product_id,
    '',
    demo.quantity,
    p.cost_price
FROM (
    SELECT 'DEMO-DASHBOARD-US95-IMPORT-1' AS transaction_note,
           'DEMO-DASHBOARD-US95-A' AS product_sku, 120 AS quantity
    UNION ALL
    SELECT 'DEMO-DASHBOARD-US95-IMPORT-1',
           'DEMO-DASHBOARD-US95-B', 70
    UNION ALL
    SELECT 'DEMO-DASHBOARD-US95-IMPORT-2',
           'DEMO-DASHBOARD-US95-A', 40
    UNION ALL
    SELECT 'DEMO-DASHBOARD-US95-IMPORT-2',
           'DEMO-DASHBOARD-US95-B', 35
    UNION ALL
    SELECT 'DEMO-DASHBOARD-US95-EXPORT-1',
           'DEMO-DASHBOARD-US95-A', 15
    UNION ALL
    SELECT 'DEMO-DASHBOARD-US95-EXPORT-1',
           'DEMO-DASHBOARD-US95-B', 10
) AS demo
INNER JOIN transactions t ON t.note = demo.transaction_note
INNER JOIN products p ON p.sku = demo.product_sku
WHERE NOT EXISTS (
    SELECT 1
    FROM transaction_details existing
    WHERE existing.transaction_id = t.transaction_id
      AND existing.product_id = p.product_id
);

COMMIT;

-- Ket qua mong doi trong Dashboard (neu loc dung kho/danh muc da in o tren):
-- Nhap: 2 phieu, 265 san pham. Xuat: 1 phieu, 25 san pham.
-- Top: Mat hang A = 175; Mat hang B = 115.
SELECT
    t.transaction_type,
    COUNT(DISTINCT t.transaction_id) AS slip_count,
    SUM(d.quantity) AS total_quantity
FROM transactions t
INNER JOIN transaction_details d ON d.transaction_id = t.transaction_id
WHERE t.note LIKE 'DEMO-DASHBOARD-US95-%'
  AND t.status = 'COMPLETED'
  AND t.completed_at >= CURRENT_DATE - INTERVAL 30 DAY
GROUP BY t.transaction_type
ORDER BY t.transaction_type;

SELECT
    p.sku,
    p.product_name,
    SUM(d.quantity) AS total_quantity
FROM transactions t
INNER JOIN transaction_details d ON d.transaction_id = t.transaction_id
INNER JOIN products p ON p.product_id = d.product_id
WHERE t.note LIKE 'DEMO-DASHBOARD-US95-%'
  AND t.status = 'COMPLETED'
  AND t.completed_at >= CURRENT_DATE - INTERVAL 30 DAY
GROUP BY p.product_id, p.sku, p.product_name
ORDER BY total_quantity DESC, p.product_name;
