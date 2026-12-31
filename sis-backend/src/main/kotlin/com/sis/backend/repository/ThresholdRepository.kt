package com.sis.backend.repository

import com.sis.backend.dto.ProductThresholdResponse
import javax.sql.DataSource

class ThresholdRepository(
    private val dataSource: DataSource
) {
    private data class ThresholdFilter(
        val clause: String,
        val parameters: List<Any>
    )

    fun findProductsWithThresholds(
        warehouseId: Long? = null,
        categoryId: Long? = null,
        keyword: String? = null,
        productId: Long? = null
    ): List<ProductThresholdResponse> =
        queryProductsWithThresholds(
            warehouseId = warehouseId,
            categoryId = categoryId,
            keyword = keyword,
            productId = productId
        )

    fun findProductsWithThresholdsPage(
        warehouseId: Long?,
        categoryId: Long?,
        keyword: String?,
        page: Int,
        size: Int
    ): Pair<List<ProductThresholdResponse>, Long> {
        require(page >= 1) { "Số trang phải >= 1." }
        require(size in 1..100) { "Kích thước trang phải từ 1 đến 100." }

        val filter = buildFilter(warehouseId, categoryId, keyword, null)
        val countSql = """
            SELECT COUNT(DISTINCT p.product_id)
            FROM products p
            LEFT JOIN inventory i ON p.product_id = i.product_id
            LEFT JOIN warehouses w ON i.warehouse_id = w.warehouse_id
            WHERE p.is_active = TRUE
            ${filter.clause}
        """.trimIndent()
        val totalItems = dataSource.connection.use { connection ->
            connection.prepareStatement(countSql).use { statement ->
                bindParameters(statement, filter.parameters)
                statement.executeQuery().use { resultSet ->
                    if (resultSet.next()) resultSet.getLong(1) else 0L
                }
            }
        }

        val items = queryProductsWithThresholds(
            warehouseId = warehouseId,
            categoryId = categoryId,
            keyword = keyword,
            page = page,
            size = size
        )
        return items to totalItems
    }

    private fun queryProductsWithThresholds(
        warehouseId: Long?,
        categoryId: Long?,
        keyword: String?,
        productId: Long? = null,
        page: Int? = null,
        size: Int = 10
    ): List<ProductThresholdResponse> {
        val filter = buildFilter(warehouseId, categoryId, keyword, productId)
        val pagination = if (page == null) "" else "LIMIT ? OFFSET ?"
        val sql = """
            SELECT
                p.product_id,
                p.sku,
                p.product_name,
                p.unit,
                p.min_stock,
                p.max_stock,
                COALESCE(SUM(
                    CASE WHEN w.is_active = TRUE THEN i.stock_quantity ELSE 0 END
                ), 0) AS total_stock,
                COALESCE(SUM(
                    CASE WHEN w.is_active = TRUE THEN i.reserved_quantity ELSE 0 END
                ), 0) AS total_reserved,
                COALESCE(SUM(
                    CASE WHEN w.is_active = TRUE THEN i.available_quantity ELSE 0 END
                ), 0) AS total_available
            FROM products p
            LEFT JOIN inventory i ON p.product_id = i.product_id
            LEFT JOIN warehouses w ON i.warehouse_id = w.warehouse_id
            WHERE p.is_active = TRUE
            ${filter.clause}
            GROUP BY p.product_id, p.sku, p.product_name, p.unit, p.min_stock, p.max_stock
            ORDER BY p.product_name
            $pagination
        """.trimIndent()

        return dataSource.connection.use { connection ->
            connection.prepareStatement(sql).use { statement ->
                bindParameters(statement, filter.parameters)
                if (page != null) {
                    statement.setInt(filter.parameters.size + 1, size)
                    statement.setInt(filter.parameters.size + 2, (page - 1) * size)
                }
                statement.executeQuery().use { resultSet ->
                    buildList {
                        while (resultSet.next()) {
                            val totalStock = resultSet.getInt("total_stock")
                            val minStock = resultSet.getInt("min_stock")
                            val maxStock = resultSet.getInt("max_stock")
                            add(
                                ProductThresholdResponse(
                                    productId = resultSet.getLong("product_id"),
                                    sku = resultSet.getString("sku"),
                                    productName = resultSet.getString("product_name"),
                                    unit = resultSet.getString("unit"),
                                    totalStock = totalStock,
                                    totalReserved = resultSet.getInt("total_reserved"),
                                    totalAvailable = resultSet.getInt("total_available"),
                                    minStock = minStock,
                                    maxStock = maxStock,
                                    alertLevel = calculateAlertLevel(totalStock, minStock, maxStock)
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    private fun buildFilter(
        warehouseId: Long?,
        categoryId: Long?,
        keyword: String?,
        productId: Long?
    ): ThresholdFilter {
        val conditions = mutableListOf<String>()
        val parameters = mutableListOf<Any>()
        warehouseId?.let {
            conditions += "(i.warehouse_id = ? OR i.warehouse_id IS NULL)"
            parameters += it
        }
        categoryId?.let {
            conditions += "p.category_id = ?"
            parameters += it
        }
        productId?.let {
            conditions += "p.product_id = ?"
            parameters += it
        }
        keyword?.trim()?.takeIf(String::isNotEmpty)?.let {
            val escaped = it.replace("!", "!!").replace("%", "!%").replace("_", "!_")
            conditions += "(p.sku LIKE ? ESCAPE '!' OR p.product_name LIKE ? ESCAPE '!')"
            parameters += "%$escaped%"
            parameters += "%$escaped%"
        }
        val clause = if (conditions.isEmpty()) "" else "AND ${conditions.joinToString(" AND ")}"
        return ThresholdFilter(clause, parameters)
    }

    private fun bindParameters(statement: java.sql.PreparedStatement, parameters: List<Any>) {
        parameters.forEachIndexed { index, value ->
            when (value) {
                is Long -> statement.setLong(index + 1, value)
                is String -> statement.setString(index + 1, value)
            }
        }
    }

    fun calculateAlertLevel(totalStock: Int, minStock: Int, maxStock: Int): String =
        when {
            totalStock == 0 && totalStock < minStock -> "OUT_OF_STOCK"
            totalStock < minStock -> "LOW"
            totalStock > maxStock -> "OVER"
            else -> "NORMAL"
        }
}
