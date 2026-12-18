-- ============================================================
-- warehouse_db development seed data (MySQL 8 / MariaDB)
-- Idempotent: running this script again does not duplicate records.
-- Passwords are demo-only; change them before using outside development.
-- The supplied notes conflict about the plaintext passwords; verify these hashes
-- against the password strings expected by the local authentication implementation.
-- ============================================================

USE warehouse_db;
SET NAMES utf8mb4;
START TRANSACTION;

INSERT INTO users (full_name, email, phone, password_hash, role, status)
VALUES
    ('Nguyễn Văn Admin', 'admin@warehouse.vn', '0901234567',
     '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'ADMIN', 'ACTIVE'),
    ('Trần Thị Nhân Viên', 'staff@warehouse.vn', '0907654321',
     '$2a$10$Ie0B15M3gZxIAi49kxmmC.RAuxyJ31tdA4XQ1cFtAH9M60NfVLeW.', 'WAREHOUSE_STAFF', 'ACTIVE')
ON DUPLICATE KEY UPDATE
    full_name = VALUES(full_name),
    phone = VALUES(phone),
    role = VALUES(role),
    status = VALUES(status);

INSERT INTO categories (category_name, description)
SELECT seed.category_name, seed.description
FROM (
    SELECT 'Điện tử' AS category_name, 'Thiết bị điện tử, máy tính, phụ kiện' AS description
    UNION ALL SELECT 'Văn phòng phẩm', 'Đồ dùng văn phòng, giấy tờ, bút viết'
    UNION ALL SELECT 'Thực phẩm', 'Thực phẩm khô, đóng hộp, bảo quản lâu'
    UNION ALL SELECT 'Dược phẩm', 'Thuốc, dược liệu, vật tư y tế'
    UNION ALL SELECT 'Hóa chất', 'Hóa chất công nghiệp, vệ sinh'
) seed
WHERE NOT EXISTS (
    SELECT 1 FROM categories c WHERE c.category_name = seed.category_name
);

INSERT INTO suppliers (supplier_name, phone, email, address)
SELECT seed.supplier_name, seed.phone, seed.email, seed.address
FROM (
    SELECT 'Công ty TNHH Điện Tử ABC' AS supplier_name, '0281234567' AS phone,
           'contact@abc-electronics.vn' AS email, '123 Nguyễn Huệ, Q1, TP.HCM' AS address
    UNION ALL SELECT 'Công ty Cổ Phần Văn Phòng Phẩm XYZ', '0287654321',
           'info@xyz-office.vn', '456 Lê Lợi, Q3, TP.HCM'
    UNION ALL SELECT 'Tổng Công Ty Thực Phẩm Việt Nam', '0289876543',
           'sales@vietnamfood.vn', '789 Trần Hưng Đạo, Q5, TP.HCM'
    UNION ALL SELECT 'Công ty Dược Phẩm Sài Gòn', '0283456789',
           'info@sgpharma.vn', '321 Võ Văn Tần, Q3, TP.HCM'
) seed
WHERE NOT EXISTS (
    SELECT 1 FROM suppliers s WHERE s.supplier_name = seed.supplier_name
);

INSERT INTO warehouses (warehouse_name, location)
SELECT seed.warehouse_name, seed.location
FROM (
    SELECT 'Kho chính' AS warehouse_name, 'TP. Hồ Chí Minh' AS location
    UNION ALL SELECT 'Kho chi nhánh', 'Hà Nội'
) seed
WHERE NOT EXISTS (
    SELECT 1 FROM warehouses w WHERE w.warehouse_name = seed.warehouse_name
);

SET @admin_id = (SELECT user_id FROM users WHERE email = 'admin@warehouse.vn');
SET @staff_id = (SELECT user_id FROM users WHERE email = 'staff@warehouse.vn');
SET @warehouse_id = (SELECT warehouse_id FROM warehouses WHERE warehouse_name = 'Kho chính' ORDER BY warehouse_id LIMIT 1);
SET @branch_warehouse_id = (SELECT warehouse_id FROM warehouses WHERE warehouse_name = 'Kho chi nhánh' ORDER BY warehouse_id LIMIT 1);
SET @electronics_category_id = (SELECT category_id FROM categories WHERE category_name = 'Điện tử' ORDER BY category_id LIMIT 1);
SET @office_category_id = (SELECT category_id FROM categories WHERE category_name = 'Văn phòng phẩm' ORDER BY category_id LIMIT 1);
SET @food_category_id = (SELECT category_id FROM categories WHERE category_name = 'Thực phẩm' ORDER BY category_id LIMIT 1);
SET @medicine_category_id = (SELECT category_id FROM categories WHERE category_name = 'Dược phẩm' ORDER BY category_id LIMIT 1);
SET @electronics_supplier_id = (SELECT supplier_id FROM suppliers WHERE supplier_name = 'Công ty TNHH Điện Tử ABC' ORDER BY supplier_id LIMIT 1);
SET @office_supplier_id = (SELECT supplier_id FROM suppliers WHERE supplier_name = 'Công ty Cổ Phần Văn Phòng Phẩm XYZ' ORDER BY supplier_id LIMIT 1);
SET @food_supplier_id = (SELECT supplier_id FROM suppliers WHERE supplier_name = 'Tổng Công Ty Thực Phẩm Việt Nam' ORDER BY supplier_id LIMIT 1);
SET @medicine_supplier_id = (SELECT supplier_id FROM suppliers WHERE supplier_name = 'Công ty Dược Phẩm Sài Gòn' ORDER BY supplier_id LIMIT 1);

INSERT INTO products
    (sku, barcode, product_name, category_id, supplier_id, unit, cost_price, sale_price, min_stock, max_stock)
VALUES
    ('LAPTOP-001', '8901234567890', 'Laptop Dell Latitude 5420', @electronics_category_id, @electronics_supplier_id, 'Cái', 12000000, 15000000, 10, 100),
    ('MOUSE-001', '8901234567891', 'Chuột Logitech M331', @electronics_category_id, @electronics_supplier_id, 'Cái', 180000, 250000, 50, 500),
    ('KEYBOARD-001', '8901234567892', 'Bàn phím Logitech K380', @electronics_category_id, @electronics_supplier_id, 'Cái', 550000, 750000, 30, 300),
    ('PAPER-001', '8901234567893', 'Giấy A4 Double A', @office_category_id, @office_supplier_id, 'Ream', 65000, 85000, 100, 1000),
    ('PEN-001', '8901234567894', 'Bút bi Thiên Long TL-027', @office_category_id, @office_supplier_id, 'Cây', 1800, 3000, 200, 2000),
    ('FOLDER-001', '8901234567895', 'Bìa còng A4', @office_category_id, @office_supplier_id, 'Cái', 8000, 12000, 50, 500),
    ('RICE-001', '8901234567896', 'Gạo ST25', @food_category_id, @food_supplier_id, 'Kg', 28000, 35000, 200, 2000),
    ('OIL-001', '8901234567897', 'Dầu ăn Simply', @food_category_id, @food_supplier_id, 'Chai', 36000, 45000, 100, 1000),
    ('MED-001', '8901234567898', 'Paracetamol 500mg', @medicine_category_id, @medicine_supplier_id, 'Hộp', 10000, 15000, 50, 500),
    ('MED-002', '8901234567899', 'Vitamin C 1000mg', @medicine_category_id, @medicine_supplier_id, 'Hộp', 90000, 120000, 40, 400)
ON DUPLICATE KEY UPDATE
    product_name = VALUES(product_name),
    category_id = VALUES(category_id),
    supplier_id = VALUES(supplier_id),
    unit = VALUES(unit),
    cost_price = VALUES(cost_price),
    sale_price = VALUES(sale_price),
    min_stock = VALUES(min_stock),
    max_stock = VALUES(max_stock);

SET @laptop_id = (SELECT product_id FROM products WHERE sku = 'LAPTOP-001');
SET @mouse_id = (SELECT product_id FROM products WHERE sku = 'MOUSE-001');
SET @keyboard_id = (SELECT product_id FROM products WHERE sku = 'KEYBOARD-001');
SET @paper_id = (SELECT product_id FROM products WHERE sku = 'PAPER-001');
SET @pen_id = (SELECT product_id FROM products WHERE sku = 'PEN-001');
SET @folder_id = (SELECT product_id FROM products WHERE sku = 'FOLDER-001');
SET @rice_id = (SELECT product_id FROM products WHERE sku = 'RICE-001');
SET @oil_id = (SELECT product_id FROM products WHERE sku = 'OIL-001');
SET @med1_id = (SELECT product_id FROM products WHERE sku = 'MED-001');
SET @med2_id = (SELECT product_id FROM products WHERE sku = 'MED-002');

INSERT INTO inventory
    (warehouse_id, product_id, batch_code, manufacture_date, expiry_date, stock_quantity, reserved_quantity)
VALUES
    (@warehouse_id, @laptop_id, 'LAP-LOT-001', '2026-01-01', NULL, 45, 2),
    (@warehouse_id, @mouse_id, 'MOUSE-LOT-001', NULL, NULL, 200, 5),
    (@warehouse_id, @keyboard_id, 'KEYBOARD-LOT-001', NULL, NULL, 150, 0),
    (@warehouse_id, @paper_id, 'PAPER-LOT-001', NULL, NULL, 500, 10),
    (@warehouse_id, @pen_id, 'PEN-LOT-001', NULL, NULL, 1000, 20),
    (@warehouse_id, @folder_id, 'FOLDER-LOT-001', NULL, NULL, 300, 0),
    (@warehouse_id, @rice_id, 'RICE-LOT-001', '2026-10-01', DATE_ADD(CURDATE(), INTERVAL 180 DAY), 950, 10),
    (@branch_warehouse_id, @rice_id, 'RICE-LOT-001', '2026-10-01', DATE_ADD(CURDATE(), INTERVAL 180 DAY), 50, 0),
    (@warehouse_id, @oil_id, 'OIL-LOT-001', '2026-10-01', DATE_ADD(CURDATE(), INTERVAL 15 DAY), 500, 5),
    (@warehouse_id, @med1_id, 'MED-LOT-001', '2026-10-01', DATE_ADD(CURDATE(), INTERVAL 30 DAY), 300, 0),
    (@warehouse_id, @med2_id, 'MED-LOT-001', '2026-10-01', DATE_ADD(CURDATE(), INTERVAL 60 DAY), 200, 0)
ON DUPLICATE KEY UPDATE
    manufacture_date = VALUES(manufacture_date),
    expiry_date = VALUES(expiry_date),
    stock_quantity = VALUES(stock_quantity),
    reserved_quantity = VALUES(reserved_quantity);

-- Import histories for each supplier. Notes act as stable seed identifiers.
INSERT INTO transactions
    (warehouse_id, supplier_id, user_id, approved_by, transaction_type, transaction_subtype,
     status, note, submitted_at, approved_at, completed_at)
SELECT @warehouse_id, @electronics_supplier_id, @admin_id, @admin_id, 'IMPORT', 'PURCHASE',
       'COMPLETED', 'SEED: electronics import', NOW(), NOW(), TIMESTAMP(CURDATE(), '09:00:00')
WHERE NOT EXISTS (SELECT 1 FROM transactions WHERE note = 'SEED: electronics import');
SET @electronics_import_id = (SELECT transaction_id FROM transactions WHERE note = 'SEED: electronics import' ORDER BY transaction_id LIMIT 1);
INSERT INTO transaction_details (transaction_id, product_id, batch_code, manufacture_date, quantity, unit_price)
SELECT @electronics_import_id, @laptop_id, 'LAP-LOT-001', '2026-01-01', 50, 12000000
WHERE NOT EXISTS (SELECT 1 FROM transaction_details WHERE transaction_id=@electronics_import_id AND product_id=@laptop_id AND batch_code='LAP-LOT-001');
INSERT INTO transaction_details (transaction_id, product_id, batch_code, quantity, unit_price)
SELECT @electronics_import_id, @mouse_id, 'MOUSE-LOT-001', 200, 180000
WHERE NOT EXISTS (SELECT 1 FROM transaction_details WHERE transaction_id=@electronics_import_id AND product_id=@mouse_id AND batch_code='MOUSE-LOT-001');
INSERT INTO transaction_details (transaction_id, product_id, batch_code, quantity, unit_price)
SELECT @electronics_import_id, @keyboard_id, 'KEYBOARD-LOT-001', 150, 550000
WHERE NOT EXISTS (SELECT 1 FROM transaction_details WHERE transaction_id=@electronics_import_id AND product_id=@keyboard_id AND batch_code='KEYBOARD-LOT-001');

INSERT INTO transactions
    (warehouse_id, supplier_id, user_id, approved_by, transaction_type, transaction_subtype,
     status, note, submitted_at, approved_at, completed_at)
SELECT @warehouse_id, @office_supplier_id, @admin_id, @admin_id, 'IMPORT', 'PURCHASE',
       'COMPLETED', 'SEED: office import', NOW(), NOW(), TIMESTAMP(CURDATE(), '09:10:00')
WHERE NOT EXISTS (SELECT 1 FROM transactions WHERE note = 'SEED: office import');
SET @office_import_id = (SELECT transaction_id FROM transactions WHERE note = 'SEED: office import' ORDER BY transaction_id LIMIT 1);
INSERT INTO transaction_details (transaction_id, product_id, batch_code, quantity, unit_price)
SELECT @office_import_id, @paper_id, 'PAPER-LOT-001', 500, 65000
WHERE NOT EXISTS (SELECT 1 FROM transaction_details WHERE transaction_id=@office_import_id AND product_id=@paper_id AND batch_code='PAPER-LOT-001');
INSERT INTO transaction_details (transaction_id, product_id, batch_code, quantity, unit_price)
SELECT @office_import_id, @pen_id, 'PEN-LOT-001', 1000, 1800
WHERE NOT EXISTS (SELECT 1 FROM transaction_details WHERE transaction_id=@office_import_id AND product_id=@pen_id AND batch_code='PEN-LOT-001');
INSERT INTO transaction_details (transaction_id, product_id, batch_code, quantity, unit_price)
SELECT @office_import_id, @folder_id, 'FOLDER-LOT-001', 300, 8000
WHERE NOT EXISTS (SELECT 1 FROM transaction_details WHERE transaction_id=@office_import_id AND product_id=@folder_id AND batch_code='FOLDER-LOT-001');

INSERT INTO transactions
    (warehouse_id, supplier_id, user_id, approved_by, transaction_type, transaction_subtype,
     status, note, submitted_at, approved_at, completed_at)
SELECT @warehouse_id, @food_supplier_id, @admin_id, @admin_id, 'IMPORT', 'PURCHASE',
       'COMPLETED', 'SEED: food import', NOW(), NOW(), TIMESTAMP(CURDATE(), '09:20:00')
WHERE NOT EXISTS (SELECT 1 FROM transactions WHERE note = 'SEED: food import');
SET @food_import_id = (SELECT transaction_id FROM transactions WHERE note = 'SEED: food import' ORDER BY transaction_id LIMIT 1);
INSERT INTO transaction_details (transaction_id, product_id, batch_code, manufacture_date, expiry_date, quantity, unit_price)
SELECT @food_import_id, @rice_id, 'RICE-LOT-001', '2026-10-01', DATE_ADD(CURDATE(), INTERVAL 180 DAY), 1000, 28000
WHERE NOT EXISTS (SELECT 1 FROM transaction_details WHERE transaction_id=@food_import_id AND product_id=@rice_id AND batch_code='RICE-LOT-001');
INSERT INTO transaction_details (transaction_id, product_id, batch_code, manufacture_date, expiry_date, quantity, unit_price)
SELECT @food_import_id, @oil_id, 'OIL-LOT-001', '2026-10-01', DATE_ADD(CURDATE(), INTERVAL 15 DAY), 500, 36000
WHERE NOT EXISTS (SELECT 1 FROM transaction_details WHERE transaction_id=@food_import_id AND product_id=@oil_id AND batch_code='OIL-LOT-001');

INSERT INTO transactions
    (warehouse_id, supplier_id, user_id, approved_by, transaction_type, transaction_subtype,
     status, note, submitted_at, approved_at, completed_at)
SELECT @warehouse_id, @medicine_supplier_id, @admin_id, @admin_id, 'IMPORT', 'PURCHASE',
       'COMPLETED', 'SEED: medicine import', NOW(), NOW(), TIMESTAMP(CURDATE(), '09:30:00')
WHERE NOT EXISTS (SELECT 1 FROM transactions WHERE note = 'SEED: medicine import');
SET @medicine_import_id = (SELECT transaction_id FROM transactions WHERE note = 'SEED: medicine import' ORDER BY transaction_id LIMIT 1);
INSERT INTO transaction_details (transaction_id, product_id, batch_code, manufacture_date, expiry_date, quantity, unit_price)
SELECT @medicine_import_id, @med1_id, 'MED-LOT-001', '2026-10-01', DATE_ADD(CURDATE(), INTERVAL 30 DAY), 300, 10000
WHERE NOT EXISTS (SELECT 1 FROM transaction_details WHERE transaction_id=@medicine_import_id AND product_id=@med1_id AND batch_code='MED-LOT-001');
INSERT INTO transaction_details (transaction_id, product_id, batch_code, manufacture_date, expiry_date, quantity, unit_price)
SELECT @medicine_import_id, @med2_id, 'MED-LOT-001', '2026-10-01', DATE_ADD(CURDATE(), INTERVAL 60 DAY), 200, 90000
WHERE NOT EXISTS (SELECT 1 FROM transaction_details WHERE transaction_id=@medicine_import_id AND product_id=@med2_id AND batch_code='MED-LOT-001');

-- One completed export demonstrates US-100; inventory reflects 50 - 5 = 45.
INSERT INTO transactions
    (warehouse_id, user_id, approved_by, transaction_type, transaction_subtype,
     status, note, submitted_at, approved_at, completed_at)
SELECT @warehouse_id, @staff_id, @admin_id, 'EXPORT', 'SALE', 'COMPLETED',
       'SEED: laptop sale', NOW(), NOW(), TIMESTAMP(CURDATE(), '10:00:00')
WHERE NOT EXISTS (SELECT 1 FROM transactions WHERE note = 'SEED: laptop sale');
SET @laptop_export_id = (SELECT transaction_id FROM transactions WHERE note = 'SEED: laptop sale' ORDER BY transaction_id LIMIT 1);
INSERT INTO transaction_details (transaction_id, product_id, batch_code, quantity, unit_price)
SELECT @laptop_export_id, @laptop_id, 'LAP-LOT-001', 5, 15000000
WHERE NOT EXISTS (SELECT 1 FROM transaction_details WHERE transaction_id=@laptop_export_id AND product_id=@laptop_id AND batch_code='LAP-LOT-001');

-- Internal transfer; both source and target warehouse balances are seeded.
INSERT INTO transactions
    (warehouse_id, target_warehouse_id, user_id, approved_by, transaction_type, transaction_subtype,
     status, note, submitted_at, approved_at, completed_at)
SELECT @warehouse_id, @branch_warehouse_id, @admin_id, @admin_id, 'TRANSFER', 'INTERNAL',
       'COMPLETED', 'SEED: rice transfer', NOW(), NOW(), TIMESTAMP(CURDATE(), '10:10:00')
WHERE NOT EXISTS (SELECT 1 FROM transactions WHERE note = 'SEED: rice transfer');
SET @rice_transfer_id = (SELECT transaction_id FROM transactions WHERE note = 'SEED: rice transfer' ORDER BY transaction_id LIMIT 1);
INSERT INTO transaction_details (transaction_id, product_id, batch_code, manufacture_date, expiry_date, quantity, unit_price)
SELECT @rice_transfer_id, @rice_id, 'RICE-LOT-001', '2026-10-01', DATE_ADD(CURDATE(), INTERVAL 180 DAY), 50, 28000
WHERE NOT EXISTS (SELECT 1 FROM transaction_details WHERE transaction_id=@rice_transfer_id AND product_id=@rice_id AND batch_code='RICE-LOT-001');

-- Completed stocktake with a discrepancy. No adjustment relation is implied.
INSERT INTO transactions
    (warehouse_id, user_id, approved_by, transaction_type, transaction_subtype,
     status, note, submitted_at, approved_at, completed_at)
SELECT @warehouse_id, @staff_id, @admin_id, 'STOCKTAKE', 'COUNT', 'COMPLETED',
       'SEED: rice stocktake', NOW(), NOW(), TIMESTAMP(CURDATE(), '10:20:00')
WHERE NOT EXISTS (SELECT 1 FROM transactions WHERE note = 'SEED: rice stocktake');
SET @stocktake_id = (SELECT transaction_id FROM transactions WHERE note = 'SEED: rice stocktake' ORDER BY transaction_id LIMIT 1);
INSERT INTO transaction_details
    (transaction_id, product_id, batch_code, quantity, unit_price, system_quantity, actual_quantity)
SELECT @stocktake_id, @rice_id, 'RICE-LOT-001', 2, 28000, 950, 948
WHERE NOT EXISTS (SELECT 1 FROM transaction_details WHERE transaction_id=@stocktake_id AND product_id=@rice_id AND batch_code='RICE-LOT-001');

COMMIT;