package com.sis.backend.repository

import com.sis.backend.dto.*
import java.math.BigDecimal
import java.time.LocalDate
import javax.sql.DataSource

class DashboardRepository(
    private val dataSource: DataSource
) {
    fun getFilterOptions(): DashboardFiltersResponse {
        val warehouses = dataSource.connection.use { connection ->
            connection.prepareStatement(
                """
                SELECT warehouse_id, warehouse_name
                FROM warehouses
                WHERE is_active = TRUE
                ORDER BY warehouse_name
                """.trimIndent()
            ).use { statement ->
                statement.executeQuery().use { resultSet ->
                    buildList {
                        while (resultSet.next()) {
                            add(
                                DashboardWarehouseOptionResponse(
                                    warehouseId = resultSet.getLong("warehouse_id"),
                                    warehouseName = resultSet.getString("warehouse_name")
                                )
                            )
                        }
                    }
                }
            }
        }

        val categories = dataSource.connection.use { connection ->
            connection.prepareStatement(
                """
                SELECT category_id, category_name
                FROM categories
                WHERE is_active = TRUE
                ORDER BY category_name
                """.trimIndent()
            ).use { statement ->
                statement.executeQuery().use { resultSet ->
                    buildList {
                        while (resultSet.next()) {
                            add(
                                DashboardCategoryOptionResponse(
                                    categoryId = resultSet.getLong("category_id"),
                                    categoryName = resultSet.getString("category_name")
                                )
                            )
                        }
                    }
                }
            }
        }

        return DashboardFiltersResponse(warehouses, categories)
    }

    fun getKpis(
        warehouseId: Long?,
        categoryId: Long?,
        nearExpiryDays: Int
    ): DashboardKpisResponse {
        val warehouseCondition = if (warehouseId == null) "" else "AND w.warehouse_id = ?"
        val categoryCondition = if (categoryId == null) "" else "AND p.category_id = ?"
        val parameters = mutableListOf<Any>()
        categoryId?.let(parameters::add)
        warehouseId?.let(parameters::add)
        val activeProductCountSql = if (warehouseId == null) {
            "(SELECT COUNT(*) FROM scoped_products)"
        } else {
            """
            (SELECT COUNT(DISTINCT i.product_id)
             FROM inventory i
             INNER JOIN scoped_products p ON p.product_id = i.product_id
             INNER JOIN scoped_warehouses w ON w.warehouse_id = i.warehouse_id)
            """
        }

        val sql = """
            WITH scoped_products AS (
                SELECT p.product_id, p.min_stock, p.max_stock
                FROM products p
                WHERE p.is_active = TRUE
                $categoryCondition
            ),
            scoped_warehouses AS (
                SELECT w.warehouse_id
                FROM warehouses w
                WHERE w.is_active = TRUE
                $warehouseCondition
            ),
            product_warehouse_stock AS (
                SELECT
                    p.product_id,
                    p.min_stock,
                    p.max_stock,
                    COALESCE(SUM(
                        CASE WHEN w.warehouse_id IS NOT NULL THEN i.stock_quantity ELSE 0 END
                    ), 0) AS total_stock
                FROM scoped_products p
                LEFT JOIN inventory i
                    ON i.product_id = p.product_id
                LEFT JOIN scoped_warehouses w
                    ON w.warehouse_id = i.warehouse_id
                GROUP BY p.product_id, p.min_stock, p.max_stock
                ${
                    if (warehouseId != null) {
                        "HAVING COUNT(CASE WHEN w.warehouse_id IS NOT NULL THEN i.inventory_id END) > 0"
                    } else {
                        ""
                    }
                }
            ),
            expiring AS (
                SELECT i.inventory_id, i.stock_quantity, i.expiry_date
                FROM inventory i
                INNER JOIN scoped_products p ON p.product_id = i.product_id
                INNER JOIN scoped_warehouses w ON w.warehouse_id = i.warehouse_id
                WHERE i.expiry_date IS NOT NULL
                  AND i.stock_quantity > 0
            )
            SELECT
                $activeProductCountSql
                    AS active_product_count,
                (SELECT COUNT(DISTINCT i.product_id)
                 FROM inventory i
                 INNER JOIN scoped_products p ON p.product_id = i.product_id
                 INNER JOIN scoped_warehouses w ON w.warehouse_id = i.warehouse_id
                 WHERE i.stock_quantity > 0)
                    AS inventory_product_count,
                (SELECT COUNT(*) FROM product_warehouse_stock WHERE total_stock < min_stock)
                    AS low_stock_count,
                (SELECT COUNT(*) FROM product_warehouse_stock WHERE total_stock > max_stock)
                    AS over_stock_count,
                (SELECT COUNT(*) FROM expiring
                 WHERE expiry_date >= CURDATE()
                   AND expiry_date <= DATE_ADD(CURDATE(), INTERVAL ? DAY))
                    AS expiring_lot_count,
                (SELECT COALESCE(SUM(stock_quantity), 0) FROM expiring
                 WHERE expiry_date >= CURDATE()
                   AND expiry_date <= DATE_ADD(CURDATE(), INTERVAL ? DAY))
                    AS expiring_product_quantity,
                (SELECT COUNT(*) FROM expiring WHERE expiry_date < CURDATE())
                    AS expired_lot_count,
                (SELECT COALESCE(SUM(stock_quantity), 0) FROM expiring WHERE expiry_date < CURDATE())
                    AS expired_product_quantity
        """.trimIndent()

        return dataSource.connection.use { connection ->
            connection.prepareStatement(sql).use { statement ->
                bindParameters(statement, parameters)
                statement.setInt(parameters.size + 1, nearExpiryDays)
                statement.setInt(parameters.size + 2, nearExpiryDays)
                statement.executeQuery().use { resultSet ->
                    resultSet.next()
                    DashboardKpisResponse(
                        activeProductCount = resultSet.getInt("active_product_count"),
                        inventoryProductCount = resultSet.getInt("inventory_product_count"),
                        lowStockCount = resultSet.getInt("low_stock_count"),
                        overStockCount = resultSet.getInt("over_stock_count"),
                        expiringLotCount = resultSet.getInt("expiring_lot_count"),
                        expiringProductQuantity = resultSet.getInt("expiring_product_quantity"),
                        expiredLotCount = resultSet.getInt("expired_lot_count"),
                        expiredProductQuantity = resultSet.getInt("expired_product_quantity"),
                        nearExpiryDays = nearExpiryDays
                    )
                }
            }
        }
    }

    fun getInventoryValue(
        warehouseId: Long?,
        categoryId: Long?
    ): DashboardInventoryValueResponse {
        val conditions = mutableListOf("w.is_active = TRUE", "p.is_active = TRUE")
        val parameters = mutableListOf<Any>()
        warehouseId?.let {
            conditions.add("w.warehouse_id = ?")
            parameters.add(it)
        }
        categoryId?.let {
            conditions.add("p.category_id = ?")
            parameters.add(it)
        }

        val sql = """
            SELECT
                COALESCE(SUM(i.stock_quantity * p.cost_price), 0) AS total_value,
                COALESCE(SUM(i.stock_quantity), 0) AS total_quantity,
                COUNT(DISTINCT CASE WHEN i.stock_quantity > 0 THEN p.product_id END) AS product_count
            FROM inventory i
            INNER JOIN warehouses w ON w.warehouse_id = i.warehouse_id
            INNER JOIN products p ON p.product_id = i.product_id
            WHERE ${conditions.joinToString(" AND ")}
        """.trimIndent()

        return dataSource.connection.use { connection ->
            connection.prepareStatement(sql).use { statement ->
                bindParameters(statement, parameters)
                statement.executeQuery().use { resultSet ->
                    resultSet.next()
                    DashboardInventoryValueResponse(
                        totalValue = resultSet.getBigDecimal("total_value") ?: BigDecimal.ZERO,
                        totalQuantity = resultSet.getInt("total_quantity"),
                        productCount = resultSet.getInt("product_count")
                    )
                }
            }
        }
    }

    fun getLowStockProducts(
        warehouseId: Long?,
        categoryId: Long?,
        limit: Int = 10
    ): List<DashboardLowStockResponse> {
        val conditions = mutableListOf("p.is_active = TRUE")
        val parameters = mutableListOf<Any>()
        categoryId?.let {
            conditions.add("p.category_id = ?")
            parameters.add(it)
        }

        val sql = if (warehouseId == null) {
            """
            SELECT
                p.product_id,
                p.sku,
                p.product_name,
                0 AS warehouse_id,
                'Tất cả kho' AS warehouse_name,
                COALESCE(SUM(
                    CASE WHEN w.is_active = TRUE THEN i.stock_quantity ELSE 0 END
                ), 0) AS stock_quantity,
                COALESCE(SUM(
                    CASE WHEN w.is_active = TRUE THEN i.available_quantity ELSE 0 END
                ), 0) AS available_quantity,
                p.min_stock
            FROM products p
            LEFT JOIN inventory i ON i.product_id = p.product_id
            LEFT JOIN warehouses w ON w.warehouse_id = i.warehouse_id
            WHERE ${conditions.joinToString(" AND ")}
            GROUP BY p.product_id, p.sku, p.product_name, p.min_stock
            HAVING COALESCE(SUM(
                CASE WHEN w.is_active = TRUE THEN i.stock_quantity ELSE 0 END
            ), 0) < p.min_stock
            ORDER BY (p.min_stock - COALESCE(SUM(
                CASE WHEN w.is_active = TRUE THEN i.stock_quantity ELSE 0 END
            ), 0)) DESC, p.product_name
            LIMIT ?
            """.trimIndent()
        } else {
            parameters.add(0, warehouseId)
            """
            SELECT
                p.product_id,
                p.sku,
                p.product_name,
                w.warehouse_id,
                w.warehouse_name,
                COALESCE(SUM(i.stock_quantity), 0) AS stock_quantity,
                COALESCE(SUM(i.available_quantity), 0) AS available_quantity,
                p.min_stock
            FROM products p
            CROSS JOIN warehouses w
            LEFT JOIN inventory i
                ON i.product_id = p.product_id AND i.warehouse_id = w.warehouse_id
            WHERE w.is_active = TRUE
              AND w.warehouse_id = ?
              AND ${conditions.joinToString(" AND ")}
            GROUP BY p.product_id, p.sku, p.product_name, w.warehouse_id, w.warehouse_name, p.min_stock
            HAVING COUNT(i.inventory_id) > 0
               AND COALESCE(SUM(i.stock_quantity), 0) < p.min_stock
            ORDER BY (p.min_stock - COALESCE(SUM(i.stock_quantity), 0)) DESC, p.product_name
            LIMIT ?
            """.trimIndent()
        }

        return dataSource.connection.use { connection ->
            connection.prepareStatement(sql).use { statement ->
                bindParameters(statement, parameters)
                statement.setInt(parameters.size + 1, limit)
                statement.executeQuery().use { resultSet ->
                    buildList {
                        while (resultSet.next()) {
                            val stockQuantity = resultSet.getInt("stock_quantity")
                            val minStock = resultSet.getInt("min_stock")
                            add(
                                DashboardLowStockResponse(
                                    productId = resultSet.getLong("product_id"),
                                    sku = resultSet.getString("sku"),
                                    productName = resultSet.getString("product_name"),
                                    warehouseId = resultSet.getLong("warehouse_id"),
                                    warehouseName = resultSet.getString("warehouse_name"),
                                    stockQuantity = stockQuantity,
                                    availableQuantity = resultSet.getInt("available_quantity"),
                                    minStock = minStock,
                                    shortageQuantity = minStock - stockQuantity
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    fun getOverStockProducts(
        warehouseId: Long?,
        categoryId: Long?,
        includeValue: Boolean,
        limit: Int = 10
    ): List<DashboardOverStockResponse> {
        val conditions = mutableListOf("p.is_active = TRUE")
        val parameters = mutableListOf<Any>()
        categoryId?.let {
            conditions.add("p.category_id = ?")
            parameters.add(it)
        }

        val sql = if (warehouseId == null) {
            """
            SELECT
                p.product_id,
                p.sku,
                p.product_name,
                0 AS warehouse_id,
                'Tất cả kho' AS warehouse_name,
                COALESCE(SUM(
                    CASE WHEN w.is_active = TRUE THEN i.stock_quantity ELSE 0 END
                ), 0) AS stock_quantity,
                p.max_stock,
                p.cost_price
            FROM products p
            LEFT JOIN inventory i
                ON i.product_id = p.product_id
            LEFT JOIN warehouses w ON w.warehouse_id = i.warehouse_id
            WHERE ${conditions.joinToString(" AND ")}
            GROUP BY p.product_id, p.sku, p.product_name, p.max_stock, p.cost_price
            HAVING COALESCE(SUM(
                CASE WHEN w.is_active = TRUE THEN i.stock_quantity ELSE 0 END
            ), 0) > p.max_stock
            ORDER BY (COALESCE(SUM(
                CASE WHEN w.is_active = TRUE THEN i.stock_quantity ELSE 0 END
            ), 0) - p.max_stock) DESC, p.product_name
            LIMIT ?
            """.trimIndent()
        } else {
            parameters.add(0, warehouseId)
            """
            SELECT
                p.product_id,
                p.sku,
                p.product_name,
                w.warehouse_id,
                w.warehouse_name,
                COALESCE(SUM(i.stock_quantity), 0) AS stock_quantity,
                p.max_stock,
                p.cost_price
            FROM products p
            CROSS JOIN warehouses w
            LEFT JOIN inventory i
                ON i.product_id = p.product_id AND i.warehouse_id = w.warehouse_id
            WHERE w.is_active = TRUE
              AND w.warehouse_id = ?
              AND ${conditions.joinToString(" AND ")}
            GROUP BY p.product_id, p.sku, p.product_name, w.warehouse_id, w.warehouse_name,
                     p.max_stock, p.cost_price
            HAVING COALESCE(SUM(i.stock_quantity), 0) > p.max_stock
            ORDER BY (COALESCE(SUM(i.stock_quantity), 0) - p.max_stock) DESC,
                     p.product_name
            LIMIT ?
            """.trimIndent()
        }

        return dataSource.connection.use { connection ->
            connection.prepareStatement(sql).use { statement ->
                bindParameters(statement, parameters)
                statement.setInt(parameters.size + 1, limit)
                statement.executeQuery().use { resultSet ->
                    buildList {
                        while (resultSet.next()) {
                            val stockQuantity = resultSet.getInt("stock_quantity")
                            val maxStock = resultSet.getInt("max_stock")
                            val excessQuantity = stockQuantity - maxStock
                            val stockValue = if (includeValue) {
                                resultSet.getBigDecimal("cost_price")
                                    ?.multiply(BigDecimal(excessQuantity))
                                    ?.setScale(2, java.math.RoundingMode.HALF_UP)
                                    ?: BigDecimal.ZERO.setScale(2)
                            } else {
                                null
                            }
                            add(
                                DashboardOverStockResponse(
                                    productId = resultSet.getLong("product_id"),
                                    sku = resultSet.getString("sku"),
                                    productName = resultSet.getString("product_name"),
                                    warehouseId = resultSet.getLong("warehouse_id"),
                                    warehouseName = resultSet.getString("warehouse_name"),
                                    stockQuantity = stockQuantity,
                                    maxStock = maxStock,
                                    excessQuantity = excessQuantity,
                                    stockValue = stockValue
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    fun getExpiringLots(
        warehouseId: Long?,
        categoryId: Long?,
        nearExpiryDays: Int,
        limit: Int = 10
    ): List<DashboardExpiringLotResponse> {
        val conditions = mutableListOf(
            "w.is_active = TRUE",
            "p.is_active = TRUE",
            "i.expiry_date IS NOT NULL",
            "i.stock_quantity > 0"
        )
        val parameters = mutableListOf<Any>()
        warehouseId?.let {
            conditions.add("w.warehouse_id = ?")
            parameters.add(it)
        }
        categoryId?.let {
            conditions.add("p.category_id = ?")
            parameters.add(it)
        }

        val sql = """
            SELECT
                i.inventory_id,
                i.batch_code,
                i.manufacture_date,
                i.expiry_date,
                i.stock_quantity,
                i.available_quantity,
                p.product_id,
                p.sku,
                p.product_name,
                w.warehouse_id,
                w.warehouse_name,
                DATEDIFF(i.expiry_date, CURDATE()) AS days_until_expiry
            FROM inventory i
            INNER JOIN products p ON p.product_id = i.product_id
            INNER JOIN warehouses w ON w.warehouse_id = i.warehouse_id
            WHERE ${conditions.joinToString(" AND ")}
              AND i.expiry_date <= DATE_ADD(CURDATE(), INTERVAL ? DAY)
            ORDER BY i.expiry_date, p.product_name, w.warehouse_name
            LIMIT ?
        """.trimIndent()

        return dataSource.connection.use { connection ->
            connection.prepareStatement(sql).use { statement ->
                bindParameters(statement, parameters)
                statement.setInt(parameters.size + 1, nearExpiryDays)
                statement.setInt(parameters.size + 2, limit)
                statement.executeQuery().use { resultSet ->
                    buildList {
                        while (resultSet.next()) {
                            val daysUntilExpiry = resultSet.getLong("days_until_expiry")
                            val batchCode = resultSet.getString("batch_code")
                            add(
                                DashboardExpiringLotResponse(
                                    inventoryId = resultSet.getLong("inventory_id"),
                                    batchCode = batchCode,
                                    noBatch = batchCode.isBlank(),
                                    productId = resultSet.getLong("product_id"),
                                    sku = resultSet.getString("sku"),
                                    productName = resultSet.getString("product_name"),
                                    warehouseId = resultSet.getLong("warehouse_id"),
                                    warehouseName = resultSet.getString("warehouse_name"),
                                    manufactureDate = resultSet.getDate("manufacture_date")?.toString(),
                                    expiryDate = resultSet.getDate("expiry_date").toString(),
                                    daysUntilExpiry = daysUntilExpiry,
                                    stockQuantity = resultSet.getInt("stock_quantity"),
                                    availableQuantity = resultSet.getInt("available_quantity"),
                                    status = if (daysUntilExpiry < 0) "EXPIRED" else "NEAR_EXPIRY"
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    fun getTransactionStatistics(
        warehouseId: Long?,
        categoryId: Long?,
        fromDate: LocalDate,
        toExclusive: LocalDate
    ): DashboardTransactionStatisticsResponse {
        val conditions = mutableListOf(
            "t.status = 'COMPLETED'",
            "t.transaction_type IN ('IMPORT', 'EXPORT')",
            "t.completed_at >= ?",
            "t.completed_at < ?",
            "w.is_active = TRUE"
        )
        val parameters = mutableListOf<Any>(fromDate.toString(), toExclusive.toString())
        warehouseId?.let {
            conditions.add("w.warehouse_id = ?")
            parameters.add(it)
        }
        categoryId?.let {
            conditions.add("p.category_id = ?")
            parameters.add(it)
        }

        val sql = """
            SELECT
                COUNT(DISTINCT CASE WHEN t.transaction_type = 'IMPORT' THEN t.transaction_id END)
                    AS import_slip_count,
                COALESCE(SUM(CASE WHEN t.transaction_type = 'IMPORT' THEN d.quantity ELSE 0 END), 0)
                    AS import_quantity,
                COUNT(DISTINCT CASE WHEN t.transaction_type = 'EXPORT' THEN t.transaction_id END)
                    AS export_slip_count,
                COALESCE(SUM(CASE WHEN t.transaction_type = 'EXPORT' THEN d.quantity ELSE 0 END), 0)
                    AS export_quantity
            FROM transactions t
            INNER JOIN transaction_details d ON d.transaction_id = t.transaction_id
            INNER JOIN products p ON p.product_id = d.product_id
            INNER JOIN warehouses w ON w.warehouse_id = t.warehouse_id
            WHERE ${conditions.joinToString(" AND ")}
        """.trimIndent()

        return dataSource.connection.use { connection ->
            connection.prepareStatement(sql).use { statement ->
                bindParameters(statement, parameters)
                statement.executeQuery().use { resultSet ->
                    resultSet.next()
                    DashboardTransactionStatisticsResponse(
                        importSlipCount = resultSet.getInt("import_slip_count"),
                        importQuantity = resultSet.getInt("import_quantity"),
                        exportSlipCount = resultSet.getInt("export_slip_count"),
                        exportQuantity = resultSet.getInt("export_quantity")
                    )
                }
            }
        }
    }

    fun getMovementSeries(
        warehouseId: Long?,
        categoryId: Long?,
        fromDate: LocalDate,
        toExclusive: LocalDate
    ): List<DashboardMovementPointResponse> {
        val conditions = mutableListOf(
            "t.status = 'COMPLETED'",
            "t.transaction_type IN ('IMPORT', 'EXPORT')",
            "t.completed_at >= ?",
            "t.completed_at < ?",
            "w.is_active = TRUE"
        )
        val parameters = mutableListOf<Any>(fromDate.toString(), toExclusive.toString())
        warehouseId?.let {
            conditions.add("w.warehouse_id = ?")
            parameters.add(it)
        }
        categoryId?.let {
            conditions.add("p.category_id = ?")
            parameters.add(it)
        }

        val sql = """
            SELECT
                DATE(t.completed_at) AS movement_date,
                COALESCE(SUM(CASE WHEN t.transaction_type = 'IMPORT' THEN d.quantity ELSE 0 END), 0)
                    AS import_quantity,
                COALESCE(SUM(CASE WHEN t.transaction_type = 'EXPORT' THEN d.quantity ELSE 0 END), 0)
                    AS export_quantity
            FROM transactions t
            INNER JOIN transaction_details d ON d.transaction_id = t.transaction_id
            INNER JOIN products p ON p.product_id = d.product_id
            INNER JOIN warehouses w ON w.warehouse_id = t.warehouse_id
            WHERE ${conditions.joinToString(" AND ")}
            GROUP BY DATE(t.completed_at)
            ORDER BY movement_date
        """.trimIndent()

        return dataSource.connection.use { connection ->
            connection.prepareStatement(sql).use { statement ->
                bindParameters(statement, parameters)
                statement.executeQuery().use { resultSet ->
                    buildList {
                        while (resultSet.next()) {
                            add(
                                DashboardMovementPointResponse(
                                    date = resultSet.getDate("movement_date").toString(),
                                    importQuantity = resultSet.getInt("import_quantity"),
                                    exportQuantity = resultSet.getInt("export_quantity")
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    fun getTopMovingProducts(
        warehouseId: Long?,
        categoryId: Long?,
        fromDate: LocalDate,
        toExclusive: LocalDate,
        limit: Int = 7
    ): List<DashboardTopMovingProductResponse> {
        val conditions = mutableListOf(
            "t.status = 'COMPLETED'",
            "t.transaction_type IN ('IMPORT', 'EXPORT')",
            "t.completed_at >= ?",
            "t.completed_at < ?",
            "w.is_active = TRUE",
            "p.is_active = TRUE"
        )
        val parameters = mutableListOf<Any>(fromDate.toString(), toExclusive.toString())
        warehouseId?.let {
            conditions.add("w.warehouse_id = ?")
            parameters.add(it)
        }
        categoryId?.let {
            conditions.add("p.category_id = ?")
            parameters.add(it)
        }

        val sql = """
            SELECT
                p.product_id,
                p.sku,
                p.product_name,
                SUM(CASE WHEN t.transaction_type = 'IMPORT' THEN d.quantity ELSE 0 END)
                    AS import_quantity,
                SUM(CASE WHEN t.transaction_type = 'EXPORT' THEN d.quantity ELSE 0 END)
                    AS export_quantity
            FROM transactions t
            INNER JOIN transaction_details d ON d.transaction_id = t.transaction_id
            INNER JOIN products p ON p.product_id = d.product_id
            INNER JOIN warehouses w ON w.warehouse_id = t.warehouse_id
            WHERE ${conditions.joinToString(" AND ")}
            GROUP BY p.product_id, p.sku, p.product_name
            ORDER BY (SUM(d.quantity)) DESC, p.product_name
            LIMIT ?
        """.trimIndent()

        return dataSource.connection.use { connection ->
            connection.prepareStatement(sql).use { statement ->
                bindParameters(statement, parameters)
                statement.setInt(parameters.size + 1, limit)
                statement.executeQuery().use { resultSet ->
                    buildList {
                        while (resultSet.next()) {
                            val importQuantity = resultSet.getInt("import_quantity")
                            val exportQuantity = resultSet.getInt("export_quantity")
                            add(
                                DashboardTopMovingProductResponse(
                                    productId = resultSet.getLong("product_id"),
                                    sku = resultSet.getString("sku"),
                                    productName = resultSet.getString("product_name"),
                                    importQuantity = importQuantity,
                                    exportQuantity = exportQuantity,
                                    totalQuantity = importQuantity + exportQuantity
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    fun getWarehouseMovementSeries(
        warehouseId: Long?,
        categoryId: Long?,
        fromDate: LocalDate,
        toExclusive: LocalDate
    ): List<DashboardWarehouseMovementResponse> {
        val conditions = mutableListOf(
            "t.status = 'COMPLETED'",
            "t.transaction_type IN ('IMPORT', 'EXPORT')",
            "t.completed_at >= ?",
            "t.completed_at < ?",
            "w.is_active = TRUE"
        )
        val parameters = mutableListOf<Any>(fromDate.toString(), toExclusive.toString())
        warehouseId?.let {
            conditions.add("w.warehouse_id = ?")
            parameters.add(it)
        }
        categoryId?.let {
            conditions.add("p.category_id = ?")
            parameters.add(it)
        }

        val sql = """
            SELECT
                w.warehouse_id,
                w.warehouse_name,
                COALESCE(SUM(CASE WHEN t.transaction_type = 'IMPORT' THEN d.quantity ELSE 0 END), 0)
                    AS import_quantity,
                COALESCE(SUM(CASE WHEN t.transaction_type = 'EXPORT' THEN d.quantity ELSE 0 END), 0)
                    AS export_quantity
            FROM transactions t
            INNER JOIN transaction_details d ON d.transaction_id = t.transaction_id
            INNER JOIN products p ON p.product_id = d.product_id
            INNER JOIN warehouses w ON w.warehouse_id = t.warehouse_id
            WHERE ${conditions.joinToString(" AND ")}
            GROUP BY w.warehouse_id, w.warehouse_name
            ORDER BY (SUM(d.quantity)) DESC, w.warehouse_name
        """.trimIndent()

        return dataSource.connection.use { connection ->
            connection.prepareStatement(sql).use { statement ->
                bindParameters(statement, parameters)
                statement.executeQuery().use { resultSet ->
                    buildList {
                        while (resultSet.next()) {
                            add(
                                DashboardWarehouseMovementResponse(
                                    warehouseId = resultSet.getLong("warehouse_id"),
                                    warehouseName = resultSet.getString("warehouse_name"),
                                    importQuantity = resultSet.getInt("import_quantity"),
                                    exportQuantity = resultSet.getInt("export_quantity")
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    private fun bindParameters(statement: java.sql.PreparedStatement, parameters: List<Any>, offset: Int = 1) {
        parameters.forEachIndexed { index, value ->
            val parameterIndex = offset + index
            when (value) {
                is Long -> statement.setLong(parameterIndex, value)
                is Int -> statement.setInt(parameterIndex, value)
                is String -> statement.setString(parameterIndex, value)
                else -> throw IllegalArgumentException("Unsupported dashboard parameter type: ${value::class.simpleName}")
            }
        }
    }
}
