package com.sis.backend.fixture

import javax.sql.DataSource

object DashboardFixture {
    fun setupTestData(dataSource: DataSource) {
        dataSource.connection.use { connection ->
            connection.createStatement().use { statement ->
                statement.execute(
                    """
                    INSERT INTO users (user_id, full_name, email, password_hash, role, status)
                    VALUES (301, 'Dashboard Test', 'dashboard@example.com', 'hash', 'ADMIN', 'ACTIVE')
                    """.trimIndent()
                )
                statement.execute(
                    """
                    INSERT INTO warehouses (warehouse_id, warehouse_name, is_active) VALUES
                    (301, 'Kho A', TRUE),
                    (302, 'Kho B', TRUE),
                    (303, 'Kho đóng', FALSE)
                    """.trimIndent()
                )
                statement.execute(
                    """
                    INSERT INTO categories (category_id, category_name, is_active) VALUES
                    (301, 'Danh mục A', TRUE),
                    (302, 'Danh mục B', TRUE)
                    """.trimIndent()
                )
                statement.execute(
                    """
                    INSERT INTO suppliers (supplier_id, supplier_name, is_active)
                    VALUES (301, 'Nhà cung cấp Dashboard', TRUE)
                    """.trimIndent()
                )
                statement.execute(
                    """
                    INSERT INTO products
                    (product_id, sku, product_name, category_id, supplier_id, unit, cost_price,
                     min_stock, max_stock, is_active)
                    VALUES
                    (301, 'DASH-001', 'Sản phẩm sắp hết', 301, 301, 'Hộp', 10000, 10, 100, TRUE),
                    (302, 'DASH-002', 'Sản phẩm vượt mức', 301, 301, 'Cái', 25000, 10, 50, TRUE),
                    (303, 'DASH-003', 'Sản phẩm không tồn', 302, 301, 'Cái', 5000, 5, 50, TRUE),
                    (304, 'DASH-004', 'Sản phẩm ngừng kinh doanh', 301, 301, 'Cái', 1000, 1, 50, FALSE),
                    (305, 'DASH-005', 'Sản phẩm cận hạn', 302, 301, 'Cái', 7500, 0, 100, TRUE)
                    """.trimIndent()
                )
                statement.execute(
                    """
                    INSERT INTO inventory
                    (warehouse_id, product_id, batch_code, manufacture_date, expiry_date,
                     stock_quantity, reserved_quantity)
                    VALUES
                    (301, 301, 'LOT-A1', '2026-01-01', CURRENT_DATE + INTERVAL 10 DAY, 5, 1),
                    (302, 301, 'LOT-A2', '2026-01-02', CURRENT_DATE + INTERVAL 45 DAY, 0, 0),
                    (301, 302, 'LOT-B1', '2026-01-03', CURRENT_DATE + INTERVAL 60 DAY, 80, 10),
                    (302, 302, 'LOT-B2', '2026-01-04', NULL, 20, 0),
                    (301, 304, 'LOT-X1', '2026-01-05', CURRENT_DATE - INTERVAL 1 DAY, 40, 0),
                    (303, 301, 'LOT-DISABLED', '2026-01-06', CURRENT_DATE + INTERVAL 5 DAY, 100, 0),
                    (301, 305, 'LOT-E1', '2026-01-07', CURRENT_DATE, 4, 0),
                    (302, 305, 'LOT-E2', '2026-01-08', CURRENT_DATE - INTERVAL 1 DAY, 3, 0),
                    (301, 305, 'LOT-E3', '2026-01-09', NULL, 2, 0),
                    (301, 305, 'LOT-E4', '2026-01-10', CURRENT_DATE + INTERVAL 31 DAY, 1, 0),
                    (301, 305, 'LOT-E5', '2026-01-11', CURRENT_DATE + INTERVAL 30 DAY, 6, 0),
                    (301, 305, 'LOT-E0', '2026-01-12', CURRENT_DATE + INTERVAL 5 DAY, 0, 0)
                    """.trimIndent()
                )
                statement.execute(
                    """
                    INSERT INTO transactions
                    (transaction_id, warehouse_id, user_id, transaction_type, status, completed_at)
                    VALUES
                    (301, 301, 301, 'IMPORT', 'COMPLETED', CURRENT_TIMESTAMP - INTERVAL 1 DAY),
                    (302, 301, 301, 'EXPORT', 'COMPLETED', CURRENT_TIMESTAMP - INTERVAL 1 DAY),
                    (303, 301, 301, 'IMPORT', 'DRAFT', CURRENT_TIMESTAMP)
                    """.trimIndent()
                )
                statement.execute(
                    """
                    INSERT INTO transaction_details
                    (transaction_id, product_id, batch_code, quantity, unit_price)
                    VALUES
                    (301, 301, 'LOT-A1', 12, 10000),
                    (302, 301, 'LOT-A1', 7, 10000),
                    (303, 301, 'LOT-A1', 999, 10000)
                    """.trimIndent()
                )
            }
        }
    }
}
