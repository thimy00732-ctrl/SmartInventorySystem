package com.sis.backend.repository

import com.sis.backend.dto.*
import com.sis.backend.service.ReportCalculations
import java.math.BigDecimal
import java.sql.Connection
import java.sql.PreparedStatement
import java.sql.ResultSet
import java.sql.Timestamp
import java.time.LocalDate
import java.time.LocalDateTime
import javax.sql.DataSource

class ReportRepository(private val dataSource: DataSource) {

    fun batchCodes(): List<String> = dataSource.connection.use { connection ->
        connection.prepareStatement(
            """
            SELECT batch_code FROM inventory WHERE batch_code IS NOT NULL AND TRIM(batch_code) <> ''
            UNION
            SELECT batch_code FROM transaction_details WHERE batch_code IS NOT NULL AND TRIM(batch_code) <> ''
            ORDER BY batch_code
            """.trimIndent()
        ).use { statement ->
            statement.executeQuery().use { rs ->
                buildList {
                    while (rs.next()) add(rs.getString("batch_code"))
                }
            }
        }
    }

    fun resolveFilterName(kind: String, id: Long): String? =
        dataSource.connection.use { connection ->
            val sql = when (kind) {
                "warehouse" -> "SELECT warehouse_name FROM warehouses WHERE warehouse_id=?"
                "product" -> "SELECT CONCAT(product_name,' (',sku,')') FROM products WHERE product_id=?"
                "category" -> "SELECT category_name FROM categories WHERE category_id=?"
                "supplier" -> "SELECT supplier_name FROM suppliers WHERE supplier_id=?"
                "user" -> "SELECT full_name FROM users WHERE user_id=?"
                else -> return@use null
            }
            connection.prepareStatement(sql).use { statement ->
                statement.setLong(1, id)
                statement.executeQuery().use { rs ->
                    if (rs.next()) rs.getString(1) else null
                }
            }
        }

    fun resolveUserName(userId: Long): String? = resolveFilterName("user", userId)

    fun inventorySummary(filter: ReportFilter, page: Int, size: Int): PageResult<InventorySummaryRow> =
        pagedPage(page, size,
            buildInventorySummaryCountSql(filter),
            buildInventorySummarySql(filter),
            summaryParameters(filter),
            countParameters = filterParameters(filter, includeDates = false)
        ) { rs ->
            InventorySummaryRow(
                sku = rs.getString("sku"),
                productName = rs.getString("product_name"),
                categoryName = rs.getString("category_name"),
                warehouseName = rs.getString("warehouse_name"),
                batchCode = rs.getString("batch_code"),
                openingStock = rs.getInt("opening_stock"),
                totalImport = rs.getInt("total_import"),
                totalExport = rs.getInt("total_export"),
                adjustmentIn = rs.getInt("adjustment_in"),
                adjustmentOut = rs.getInt("adjustment_out"),
                closingStock = ReportCalculations.closingStock(
                    rs.getInt("opening_stock"),
                    rs.getInt("total_import"),
                    rs.getInt("total_export"),
                    rs.getInt("adjustment_in"),
                    rs.getInt("adjustment_out")
                ),
                costPrice = rs.getBigDecimal("cost_price") ?: BigDecimal.ZERO,
                inventoryValue = rs.getBigDecimal("inventory_value") ?: BigDecimal.ZERO
            )
        }

    fun inventorySummaryAll(filter: ReportFilter): List<InventorySummaryRow> =
        allRows(buildInventorySummarySql(filter), summaryParameters(filter)) { rs ->
            InventorySummaryRow(
                sku = rs.getString("sku"),
                productName = rs.getString("product_name"),
                categoryName = rs.getString("category_name"),
                warehouseName = rs.getString("warehouse_name"),
                batchCode = rs.getString("batch_code"),
                openingStock = rs.getInt("opening_stock"),
                totalImport = rs.getInt("total_import"),
                totalExport = rs.getInt("total_export"),
                adjustmentIn = rs.getInt("adjustment_in"),
                adjustmentOut = rs.getInt("adjustment_out"),
                closingStock = ReportCalculations.closingStock(
                    rs.getInt("opening_stock"),
                    rs.getInt("total_import"),
                    rs.getInt("total_export"),
                    rs.getInt("adjustment_in"),
                    rs.getInt("adjustment_out")
                ),
                costPrice = rs.getBigDecimal("cost_price") ?: BigDecimal.ZERO,
                inventoryValue = rs.getBigDecimal("inventory_value") ?: BigDecimal.ZERO
            )
        }

    fun imports(filter: ReportFilter, page: Int, size: Int): PageResult<ImportReportRow> =
        pagedPage(page, size, buildImportCountSql(filter), buildImportSql(filter),
            importFilterParameters(filter)) { rs ->
            ImportReportRow(
                transactionId = rs.getLong("transaction_id"),
                completedAt = rs.getTimestamp("completed_at")?.toLocalDateTime()?.toString(),
                warehouseName = rs.getString("warehouse_name"),
                supplierId = rs.getObject("supplier_id")?.toString()?.toLongOrNull(),
                supplierName = rs.getString("supplier_name"),
                performerName = rs.getString("performer_name"),
                approverName = rs.getString("approver_name"),
                sku = rs.getString("sku"),
                productName = rs.getString("product_name"),
                batchCode = rs.getString("batch_code"),
                expiryDate = rs.getDate("expiry_date")?.toLocalDate()?.toString(),
                quantity = rs.getInt("quantity"),
                unitPrice = rs.getBigDecimal("unit_price") ?: BigDecimal.ZERO,
                lineTotal = ReportCalculations.lineTotal(
                    rs.getInt("quantity"),
                    rs.getBigDecimal("unit_price") ?: BigDecimal.ZERO
                )
            )
        }

    fun importsAll(filter: ReportFilter): List<ImportReportRow> =
        allRows(buildImportSql(filter), importFilterParameters(filter)) { rs ->
            ImportReportRow(
                transactionId = rs.getLong("transaction_id"),
                completedAt = rs.getTimestamp("completed_at")?.toLocalDateTime()?.toString(),
                warehouseName = rs.getString("warehouse_name"),
                supplierId = rs.getObject("supplier_id")?.toString()?.toLongOrNull(),
                supplierName = rs.getString("supplier_name"),
                performerName = rs.getString("performer_name"),
                approverName = rs.getString("approver_name"),
                sku = rs.getString("sku"),
                productName = rs.getString("product_name"),
                batchCode = rs.getString("batch_code"),
                expiryDate = rs.getDate("expiry_date")?.toLocalDate()?.toString(),
                quantity = rs.getInt("quantity"),
                unitPrice = rs.getBigDecimal("unit_price") ?: BigDecimal.ZERO,
                lineTotal = ReportCalculations.lineTotal(
                    rs.getInt("quantity"),
                    rs.getBigDecimal("unit_price") ?: BigDecimal.ZERO
                )
            )
        }

    fun exports(filter: ReportFilter, page: Int, size: Int): PageResult<ExportReportRow> =
        pagedPage(page, size, buildExportCountSql(filter), buildExportSql(filter),
            exportFilterParameters(filter)) { rs ->
            ExportReportRow(
                transactionId = rs.getLong("transaction_id"),
                completedAt = rs.getTimestamp("completed_at")?.toLocalDateTime()?.toString(),
                warehouseName = rs.getString("warehouse_name"),
                exportType = rs.getString("transaction_subtype"),
                performerName = rs.getString("performer_name"),
                approverName = rs.getString("approver_name"),
                sku = rs.getString("sku"),
                productName = rs.getString("product_name"),
                batchCode = rs.getString("batch_code"),
                quantity = rs.getInt("quantity"),
                unitPrice = rs.getBigDecimal("unit_price") ?: BigDecimal.ZERO,
                lineTotal = ReportCalculations.lineTotal(
                    rs.getInt("quantity"),
                    rs.getBigDecimal("unit_price") ?: BigDecimal.ZERO
                )
            )
        }

    fun exportsAll(filter: ReportFilter): List<ExportReportRow> =
        allRows(buildExportSql(filter), exportFilterParameters(filter)) { rs ->
            ExportReportRow(
                transactionId = rs.getLong("transaction_id"),
                completedAt = rs.getTimestamp("completed_at")?.toLocalDateTime()?.toString(),
                warehouseName = rs.getString("warehouse_name"),
                exportType = rs.getString("transaction_subtype"),
                performerName = rs.getString("performer_name"),
                approverName = rs.getString("approver_name"),
                sku = rs.getString("sku"),
                productName = rs.getString("product_name"),
                batchCode = rs.getString("batch_code"),
                quantity = rs.getInt("quantity"),
                unitPrice = rs.getBigDecimal("unit_price") ?: BigDecimal.ZERO,
                lineTotal = ReportCalculations.lineTotal(
                    rs.getInt("quantity"),
                    rs.getBigDecimal("unit_price") ?: BigDecimal.ZERO
                )
            )
        }

    fun movements(filter: ReportFilter, page: Int, size: Int): PageResult<InventoryMovementRow> =
        pagedPage(page, size, buildMovementCountSql(filter), buildMovementSql(filter),
            movementFilterParameters(filter)) { rs ->
            val quantityIn = rs.getInt("quantity_in")
            val quantityOut = rs.getInt("quantity_out")
            InventoryMovementRow(
                transactionId = rs.getLong("transaction_id"),
                transactionType = rs.getString("transaction_type"),
                transactionSubtype = rs.getString("transaction_subtype"),
                completedAt = rs.getTimestamp("completed_at")?.toLocalDateTime()?.toString(),
                warehouseName = rs.getString("warehouse_name"),
                sku = rs.getString("sku"),
                productName = rs.getString("product_name"),
                batchCode = rs.getString("batch_code"),
                quantityIn = quantityIn,
                quantityOut = quantityOut,
                netChange = ReportCalculations.netMovement(quantityIn, quantityOut),
                performerName = rs.getString("performer_name"),
                approverName = rs.getString("approver_name")
            )
        }

    fun movementsAll(filter: ReportFilter): List<InventoryMovementRow> =
        allRows(buildMovementSql(filter), movementFilterParameters(filter)) { rs ->
            val quantityIn = rs.getInt("quantity_in")
            val quantityOut = rs.getInt("quantity_out")
            InventoryMovementRow(
                transactionId = rs.getLong("transaction_id"),
                transactionType = rs.getString("transaction_type"),
                transactionSubtype = rs.getString("transaction_subtype"),
                completedAt = rs.getTimestamp("completed_at")?.toLocalDateTime()?.toString(),
                warehouseName = rs.getString("warehouse_name"),
                sku = rs.getString("sku"),
                productName = rs.getString("product_name"),
                batchCode = rs.getString("batch_code"),
                quantityIn = quantityIn,
                quantityOut = quantityOut,
                netChange = ReportCalculations.netMovement(quantityIn, quantityOut),
                performerName = rs.getString("performer_name"),
                approverName = rs.getString("approver_name")
            )
        }

    fun expiring(filter: ReportFilter, page: Int, size: Int): PageResult<ExpiringInventoryRow> =
        pagedPage(page, size, buildExpiringCountSql(filter), buildExpiringSql(filter),
            expiringFilterParameters(filter)) { rs ->
            ExpiringInventoryRow(
                warehouseName = rs.getString("warehouse_name"),
                sku = rs.getString("sku"),
                productName = rs.getString("product_name"),
                batchCode = rs.getString("batch_code"),
                manufactureDate = rs.getDate("manufacture_date")?.toLocalDate()?.toString(),
                expiryDate = rs.getDate("expiry_date")?.toLocalDate()?.toString(),
                stockQuantity = rs.getInt("stock_quantity"),
                reservedQuantity = rs.getInt("reserved_quantity"),
                availableQuantity = rs.getInt("available_quantity"),
                daysRemaining = rs.getInt("days_remaining")
            )
        }

    fun expiringAll(filter: ReportFilter): List<ExpiringInventoryRow> =
        allRows(buildExpiringSql(filter), expiringFilterParameters(filter)) { rs ->
            ExpiringInventoryRow(
                warehouseName = rs.getString("warehouse_name"),
                sku = rs.getString("sku"),
                productName = rs.getString("product_name"),
                batchCode = rs.getString("batch_code"),
                manufactureDate = rs.getDate("manufacture_date")?.toLocalDate()?.toString(),
                expiryDate = rs.getDate("expiry_date")?.toLocalDate()?.toString(),
                stockQuantity = rs.getInt("stock_quantity"),
                reservedQuantity = rs.getInt("reserved_quantity"),
                availableQuantity = rs.getInt("available_quantity"),
                daysRemaining = rs.getInt("days_remaining")
            )
        }

    fun stocktake(filter: ReportFilter, page: Int, size: Int): PageResult<StocktakeDiscrepancyRow> =
        pagedPage(page, size, buildStocktakeCountSql(filter), buildStocktakeSql(filter),
            stocktakeFilterParameters(filter)) { rs ->
            StocktakeDiscrepancyRow(
                transactionId = rs.getLong("transaction_id"),
                checkedAt = rs.getTimestamp("completed_at")?.toLocalDateTime()?.toString(),
                warehouseName = rs.getString("warehouse_name"),
                performerName = rs.getString("performer_name"),
                approverName = rs.getString("approver_name"),
                approvedAt = rs.getTimestamp("approved_at")?.toLocalDateTime()?.toString(),
                sku = rs.getString("sku"),
                productName = rs.getString("product_name"),
                batchCode = rs.getString("batch_code"),
                systemQuantity = rs.getObject("system_quantity")?.toString()?.toIntOrNull(),
                actualQuantity = rs.getObject("actual_quantity")?.toString()?.toIntOrNull(),
                differenceQuantity = ReportCalculations.stocktakeDifference(
                    rs.getObject("system_quantity")?.toString()?.toIntOrNull(),
                    rs.getObject("actual_quantity")?.toString()?.toIntOrNull()
                ),
                adjustmentTransactionId = rs.getObject("adjustment_transaction_id")?.toString()?.toLongOrNull(),
                status = rs.getString("status")
            )
        }

    fun stocktakeAll(filter: ReportFilter): List<StocktakeDiscrepancyRow> =
        allRows(buildStocktakeSql(filter), stocktakeFilterParameters(filter)) { rs ->
            StocktakeDiscrepancyRow(
                transactionId = rs.getLong("transaction_id"),
                checkedAt = rs.getTimestamp("completed_at")?.toLocalDateTime()?.toString(),
                warehouseName = rs.getString("warehouse_name"),
                performerName = rs.getString("performer_name"),
                approverName = rs.getString("approver_name"),
                approvedAt = rs.getTimestamp("approved_at")?.toLocalDateTime()?.toString(),
                sku = rs.getString("sku"),
                productName = rs.getString("product_name"),
                batchCode = rs.getString("batch_code"),
                systemQuantity = rs.getObject("system_quantity")?.toString()?.toIntOrNull(),
                actualQuantity = rs.getObject("actual_quantity")?.toString()?.toIntOrNull(),
                differenceQuantity = ReportCalculations.stocktakeDifference(
                    rs.getObject("system_quantity")?.toString()?.toIntOrNull(),
                    rs.getObject("actual_quantity")?.toString()?.toIntOrNull()
                ),
                adjustmentTransactionId = rs.getObject("adjustment_transaction_id")?.toString()?.toLongOrNull(),
                status = rs.getString("status")
            )
        }

    private fun buildInventorySummaryCountSql(filter: ReportFilter): String =
        "SELECT COUNT(*) FROM inventory i INNER JOIN products p ON p.product_id=i.product_id LEFT JOIN categories c ON c.category_id=p.category_id INNER JOIN warehouses w ON w.warehouse_id=i.warehouse_id " +
            inventoryOuterWhere(filter)

    private fun buildInventorySummarySql(filter: ReportFilter): String {
        return """
            WITH report_window AS (
                SELECT ? AS from_ts, ? AS to_exclusive
            ),
            ledger AS (
                SELECT t.warehouse_id, td.product_id, td.batch_code, t.completed_at,
                       CASE WHEN t.transaction_type='IMPORT' THEN td.quantity ELSE 0 END AS quantity_in,
                       CASE WHEN t.transaction_type='EXPORT' THEN td.quantity ELSE 0 END AS quantity_out,
                       CASE WHEN t.transaction_type='ADJUSTMENT' AND t.transaction_subtype='SURPLUS'
                            THEN td.quantity ELSE 0 END AS adjustment_in,
                       CASE WHEN t.transaction_type='ADJUSTMENT'
                                  AND t.transaction_subtype IN ('SHORTAGE','DAMAGE','OTHER')
                            THEN td.quantity ELSE 0 END AS adjustment_out
                FROM transactions t
                JOIN transaction_details td ON td.transaction_id=t.transaction_id
                WHERE t.status='COMPLETED'
                  AND t.transaction_type IN ('IMPORT','EXPORT','ADJUSTMENT')
                  AND t.completed_at < (SELECT to_exclusive FROM report_window)

                UNION ALL
                SELECT t.warehouse_id, td.product_id, td.batch_code, t.completed_at,
                       0, td.quantity, 0, 0
                FROM transactions t
                JOIN transaction_details td ON td.transaction_id=t.transaction_id
                WHERE t.status='COMPLETED' AND t.transaction_type='TRANSFER'
                  AND t.completed_at < (SELECT to_exclusive FROM report_window)

                UNION ALL
                SELECT t.target_warehouse_id, td.product_id, td.batch_code, t.completed_at,
                       td.quantity, 0, 0, 0
                FROM transactions t
                JOIN transaction_details td ON td.transaction_id=t.transaction_id
                WHERE t.status='COMPLETED' AND t.transaction_type='TRANSFER'
                  AND t.target_warehouse_id IS NOT NULL
                  AND t.completed_at < (SELECT to_exclusive FROM report_window)
            ),
            totals AS (
                SELECT l.warehouse_id, l.product_id, l.batch_code,
                       SUM(CASE WHEN l.completed_at < rw.from_ts
                                THEN l.quantity_in-l.quantity_out+l.adjustment_in-l.adjustment_out
                                ELSE 0 END) AS opening_stock,
                       SUM(CASE WHEN l.completed_at >= rw.from_ts AND l.completed_at < rw.to_exclusive
                                THEN l.quantity_in ELSE 0 END) AS total_import,
                       SUM(CASE WHEN l.completed_at >= rw.from_ts AND l.completed_at < rw.to_exclusive
                                THEN l.quantity_out ELSE 0 END) AS total_export,
                       SUM(CASE WHEN l.completed_at >= rw.from_ts AND l.completed_at < rw.to_exclusive
                                THEN l.adjustment_in ELSE 0 END) AS adjustment_in,
                       SUM(CASE WHEN l.completed_at >= rw.from_ts AND l.completed_at < rw.to_exclusive
                                THEN l.adjustment_out ELSE 0 END) AS adjustment_out
                FROM ledger l
                CROSS JOIN report_window rw
                GROUP BY l.warehouse_id, l.product_id, l.batch_code
            )
            SELECT i.warehouse_id, i.product_id, i.batch_code, p.sku, p.product_name,
                   c.category_name, w.warehouse_name,
                   COALESCE(t.opening_stock,0) AS opening_stock,
                   COALESCE(t.total_import,0) AS total_import,
                   COALESCE(t.total_export,0) AS total_export,
                   COALESCE(t.adjustment_in,0) AS adjustment_in,
                   COALESCE(t.adjustment_out,0) AS adjustment_out,
                   (COALESCE(t.opening_stock,0)+COALESCE(t.total_import,0)
                    -COALESCE(t.total_export,0)+COALESCE(t.adjustment_in,0)
                    -COALESCE(t.adjustment_out,0)) AS closing_stock,
                   p.cost_price,
                   (i.stock_quantity * p.cost_price) AS inventory_value
            FROM inventory i
            INNER JOIN products p ON p.product_id=i.product_id
            LEFT JOIN categories c ON c.category_id=p.category_id
            INNER JOIN warehouses w ON w.warehouse_id=i.warehouse_id
            LEFT JOIN totals t ON t.warehouse_id=i.warehouse_id
                               AND t.product_id=i.product_id
                               AND t.batch_code=i.batch_code
            ${inventoryOuterWhere(filter)}
            ORDER BY w.warehouse_name, p.sku, i.batch_code
            LIMIT ? OFFSET ?
        """.trimIndent()
    }

    private fun inventoryOuterWhere(filter: ReportFilter): String {
        val conditions = mutableListOf<String>()
        if (filter.warehouseId != null) conditions.add("i.warehouse_id=?")
        if (filter.productId != null) conditions.add("i.product_id=?")
        if (filter.categoryId != null) conditions.add("p.category_id=?")
        if (!filter.batchCode.isNullOrBlank()) conditions.add("i.batch_code=?")
        return if (conditions.isEmpty()) "" else "WHERE ${conditions.joinToString(" AND ")}"
    }

    private fun buildImportCountSql(filter: ReportFilter): String =
        "SELECT COUNT(*) FROM transactions t JOIN transaction_details td ON td.transaction_id=t.transaction_id " +
            "JOIN products p ON p.product_id=td.product_id LEFT JOIN categories c ON c.category_id=p.category_id " +
            "INNER JOIN warehouses w ON w.warehouse_id=t.warehouse_id LEFT JOIN suppliers s ON s.supplier_id=t.supplier_id " +
            "INNER JOIN users pu ON pu.user_id=t.user_id LEFT JOIN users au ON au.user_id=t.approved_by " +
            importWhere(filter)

    private fun buildImportSql(filter: ReportFilter): String = """
        SELECT t.transaction_id, t.completed_at, w.warehouse_name, t.supplier_id,
               s.supplier_name, pu.full_name AS performer_name, au.full_name AS approver_name,
               p.sku, p.product_name, td.batch_code, td.expiry_date, td.quantity,
               td.unit_price, (td.quantity * td.unit_price) AS line_total
        FROM transactions t
        JOIN transaction_details td ON td.transaction_id=t.transaction_id
        JOIN products p ON p.product_id=td.product_id
        LEFT JOIN categories c ON c.category_id=p.category_id
        INNER JOIN warehouses w ON w.warehouse_id=t.warehouse_id
        LEFT JOIN suppliers s ON s.supplier_id=t.supplier_id
        INNER JOIN users pu ON pu.user_id=t.user_id
        LEFT JOIN users au ON au.user_id=t.approved_by
        ${importWhere(filter)}
        ORDER BY t.completed_at DESC, t.transaction_id DESC, td.detail_id ASC
        LIMIT ? OFFSET ?
    """.trimIndent()

    private fun importWhere(filter: ReportFilter): String {
        val conditions = mutableListOf("t.status='COMPLETED'", "t.transaction_type='IMPORT'")
        filter.warehouseId?.let { conditions.add("t.warehouse_id=?") }
        filter.productId?.let { conditions.add("td.product_id=?") }
        filter.categoryId?.let { conditions.add("p.category_id=?") }
        filter.supplierId?.let { conditions.add("t.supplier_id=?") }
        filter.userId?.let { conditions.add("t.user_id=?") }
        filter.batchCode?.takeIf { it.isNotBlank() }?.let { conditions.add("td.batch_code=?") }
        if (filter.fromDate != null) conditions.add("t.completed_at >= ?")
        if (filter.toDate != null) conditions.add("t.completed_at < ?")
        return "WHERE ${conditions.joinToString(" AND ")}"
    }

    private fun buildExportCountSql(filter: ReportFilter): String =
        "SELECT COUNT(*) FROM transactions t JOIN transaction_details td ON td.transaction_id=t.transaction_id " +
            "JOIN products p ON p.product_id=td.product_id LEFT JOIN categories c ON c.category_id=p.category_id " +
            "INNER JOIN warehouses w ON w.warehouse_id=t.warehouse_id INNER JOIN users pu ON pu.user_id=t.user_id " +
            "LEFT JOIN users au ON au.user_id=t.approved_by " + exportWhere(filter)

    private fun buildExportSql(filter: ReportFilter): String = """
        SELECT t.transaction_id, t.completed_at, w.warehouse_name, t.transaction_subtype,
               pu.full_name AS performer_name, au.full_name AS approver_name,
               p.sku, p.product_name, td.batch_code, td.quantity, td.unit_price,
               (td.quantity * td.unit_price) AS line_total
        FROM transactions t
        JOIN transaction_details td ON td.transaction_id=t.transaction_id
        JOIN products p ON p.product_id=td.product_id
        LEFT JOIN categories c ON c.category_id=p.category_id
        INNER JOIN warehouses w ON w.warehouse_id=t.warehouse_id
        INNER JOIN users pu ON pu.user_id=t.user_id
        LEFT JOIN users au ON au.user_id=t.approved_by
        ${exportWhere(filter)}
        ORDER BY t.completed_at DESC, t.transaction_id DESC, td.detail_id ASC
        LIMIT ? OFFSET ?
    """.trimIndent()

    private fun exportWhere(filter: ReportFilter): String {
        val conditions = mutableListOf(
            "t.status='COMPLETED'",
            "(t.transaction_type='EXPORT' OR (t.transaction_type='TRANSFER' AND t.transaction_subtype='INTERNAL'))"
        )
        filter.warehouseId?.let { conditions.add("t.warehouse_id=?") }
        filter.productId?.let { conditions.add("td.product_id=?") }
        filter.categoryId?.let { conditions.add("p.category_id=?") }
        filter.userId?.let { conditions.add("t.user_id=?") }
        filter.transactionSubtype?.takeIf { it.isNotBlank() }?.let { conditions.add("t.transaction_subtype=?") }
        filter.batchCode?.takeIf { it.isNotBlank() }?.let { conditions.add("td.batch_code=?") }
        if (filter.fromDate != null) conditions.add("t.completed_at >= ?")
        if (filter.toDate != null) conditions.add("t.completed_at < ?")
        return "WHERE ${conditions.joinToString(" AND ")}"
    }

    private fun buildMovementCountSql(filter: ReportFilter): String =
        "SELECT COUNT(*) FROM (" +
            buildMovementRowsSql(filter) +
            ") movement_count"

    private fun buildMovementSql(filter: ReportFilter): String =
        buildMovementRowsSql(filter) + "\nORDER BY completed_at DESC, transaction_id DESC\nLIMIT ? OFFSET ?"

    private fun buildMovementRowsSql(filter: ReportFilter): String {
        val outer = mutableListOf<String>()
        filter.transactionId?.let { outer.add("transaction_id=?") }
        filter.warehouseId?.let { outer.add("warehouse_id=?") }
        filter.productId?.let { outer.add("product_id=?") }
        filter.categoryId?.let { outer.add("category_id=?") }
        filter.userId?.let { outer.add("user_id=?") }
        filter.batchCode?.takeIf { it.isNotBlank() }?.let { outer.add("batch_code=?") }
        filter.transactionType?.takeIf { it.isNotBlank() }?.let { outer.add("transaction_type=?") }
        filter.transactionSubtype?.takeIf { it.isNotBlank() }?.let { outer.add("transaction_subtype=?") }
        if (filter.fromDate != null) outer.add("completed_at >= ?")
        if (filter.toDate != null) outer.add("completed_at < ?")
        val outerWhere = if (outer.isEmpty()) "" else "WHERE ${outer.joinToString(" AND ")}"

        return """
            SELECT * FROM (
              SELECT t.transaction_id,t.transaction_type,t.transaction_subtype,t.completed_at,
                     t.warehouse_id,w.warehouse_name,t.user_id,
                     td.product_id,p.sku,p.product_name,p.category_id,td.batch_code,
                     CASE
                       WHEN t.transaction_type='IMPORT' THEN td.quantity
                       WHEN t.transaction_type='ADJUSTMENT' AND t.transaction_subtype='SURPLUS' THEN td.quantity
                       ELSE 0
                     END AS quantity_in,
                     CASE
                       WHEN t.transaction_type='EXPORT' THEN td.quantity
                       WHEN t.transaction_type='ADJUSTMENT' AND t.transaction_subtype IN ('SHORTAGE','DAMAGE','OTHER') THEN td.quantity
                       ELSE 0
                     END AS quantity_out,
                     pu.full_name AS performer_name, au.full_name AS approver_name
              FROM transactions t
              JOIN transaction_details td ON td.transaction_id=t.transaction_id
              JOIN products p ON p.product_id=td.product_id
              JOIN warehouses w ON w.warehouse_id=t.warehouse_id
              JOIN users pu ON pu.user_id=t.user_id
              LEFT JOIN users au ON au.user_id=t.approved_by
              WHERE t.status='COMPLETED'
                AND t.transaction_type IN ('IMPORT','EXPORT','ADJUSTMENT')

              UNION ALL
              SELECT t.transaction_id,t.transaction_type,t.transaction_subtype,t.completed_at,
                     t.warehouse_id,w.warehouse_name,t.user_id,
                     td.product_id,p.sku,p.product_name,p.category_id,td.batch_code,
                     0 AS quantity_in,td.quantity AS quantity_out,
                     pu.full_name AS performer_name,au.full_name AS approver_name
              FROM transactions t
              JOIN transaction_details td ON td.transaction_id=t.transaction_id
              JOIN products p ON p.product_id=td.product_id
              JOIN warehouses w ON w.warehouse_id=t.warehouse_id
              JOIN users pu ON pu.user_id=t.user_id
              LEFT JOIN users au ON au.user_id=t.approved_by
              WHERE t.status='COMPLETED' AND t.transaction_type='TRANSFER'

              UNION ALL
              SELECT t.transaction_id,t.transaction_type,t.transaction_subtype,t.completed_at,
                     t.target_warehouse_id,w2.warehouse_name,t.user_id,
                     td.product_id,p.sku,p.product_name,p.category_id,td.batch_code,
                     td.quantity AS quantity_in,0 AS quantity_out,
                     pu.full_name AS performer_name,au.full_name AS approver_name
              FROM transactions t
              JOIN transaction_details td ON td.transaction_id=t.transaction_id
              JOIN products p ON p.product_id=td.product_id
              JOIN warehouses w2 ON w2.warehouse_id=t.target_warehouse_id
              JOIN users pu ON pu.user_id=t.user_id
              LEFT JOIN users au ON au.user_id=t.approved_by
              WHERE t.status='COMPLETED' AND t.transaction_type='TRANSFER'
            ) movement
            $outerWhere
        """.trimIndent()
    }

    private fun buildExpiringCountSql(filter: ReportFilter): String =
        "SELECT COUNT(*) FROM inventory i JOIN products p ON p.product_id=i.product_id " +
            "LEFT JOIN categories c ON c.category_id=p.category_id JOIN warehouses w ON w.warehouse_id=i.warehouse_id " +
            expiringWhere(filter)

    private fun buildExpiringSql(filter: ReportFilter): String = """
        SELECT w.warehouse_name,p.sku,p.product_name,i.batch_code,i.manufacture_date,i.expiry_date,
               i.stock_quantity,i.reserved_quantity,i.available_quantity,
               DATEDIFF(i.expiry_date,CURDATE()) AS days_remaining
        FROM inventory i
        JOIN products p ON p.product_id=i.product_id
        LEFT JOIN categories c ON c.category_id=p.category_id
        JOIN warehouses w ON w.warehouse_id=i.warehouse_id
        ${expiringWhere(filter)}
        ORDER BY i.expiry_date ASC,w.warehouse_name ASC,p.sku ASC,i.batch_code ASC
        LIMIT ? OFFSET ?
    """.trimIndent()

    private fun expiringWhere(filter: ReportFilter): String {
        val conditions = mutableListOf("i.stock_quantity > 0", "i.expiry_date IS NOT NULL")
        conditions.add("i.expiry_date >= CURDATE()")
        if (!filter.expiryFrom.isNullOrBlank()) conditions.add("i.expiry_date >= ?")
        if (!filter.expiryTo.isNullOrBlank()) {
            conditions.add("i.expiry_date <= ?")
        } else {
            val days = filter.expiringDays?.coerceIn(1, 3650) ?: 30
            conditions.add("i.expiry_date <= DATE_ADD(CURDATE(), INTERVAL $days DAY)")
        }
        filter.warehouseId?.let { conditions.add("i.warehouse_id=?") }
        filter.productId?.let { conditions.add("i.product_id=?") }
        filter.categoryId?.let { conditions.add("p.category_id=?") }
        filter.batchCode?.takeIf { it.isNotBlank() }?.let { conditions.add("i.batch_code=?") }
        return "WHERE ${conditions.joinToString(" AND ")}"
    }

    private fun buildStocktakeCountSql(filter: ReportFilter): String =
        "SELECT COUNT(*) FROM transactions t JOIN transaction_details td ON td.transaction_id=t.transaction_id " +
            "JOIN products p ON p.product_id=td.product_id JOIN warehouses w ON w.warehouse_id=t.warehouse_id " +
            "JOIN users pu ON pu.user_id=t.user_id LEFT JOIN users au ON au.user_id=t.approved_by " +
            stocktakeWhere(filter)

    private fun buildStocktakeSql(filter: ReportFilter): String = """
        SELECT t.transaction_id,t.completed_at,w.warehouse_name,pu.full_name AS performer_name,
               au.full_name AS approver_name,t.approved_at,p.sku,p.product_name,td.batch_code,
               td.system_quantity,td.actual_quantity,td.difference_quantity,
               NULL AS adjustment_transaction_id,
               t.status
        FROM transactions t
        JOIN transaction_details td ON td.transaction_id=t.transaction_id
        JOIN products p ON p.product_id=td.product_id
        JOIN warehouses w ON w.warehouse_id=t.warehouse_id
        JOIN users pu ON pu.user_id=t.user_id
        LEFT JOIN users au ON au.user_id=t.approved_by
        ${stocktakeWhere(filter)}
        ORDER BY COALESCE(t.completed_at,t.approved_at) DESC,t.transaction_id DESC,td.detail_id ASC
        LIMIT ? OFFSET ?
    """.trimIndent()

    private fun stocktakeWhere(filter: ReportFilter): String {
        val conditions = mutableListOf("t.transaction_type='STOCKTAKE'",
            "(t.status='APPROVED' OR t.status='COMPLETED')")
        filter.warehouseId?.let { conditions.add("t.warehouse_id=?") }
        filter.productId?.let { conditions.add("td.product_id=?") }
        filter.categoryId?.let { conditions.add("p.category_id=?") }
        filter.status?.takeIf { it.isNotBlank() }?.let { conditions.add("t.status=?") }
        filter.batchCode?.takeIf { it.isNotBlank() }?.let { conditions.add("td.batch_code=?") }
        filter.userId?.let { conditions.add("t.user_id=?") }
        if (filter.fromDate != null) conditions.add("COALESCE(t.completed_at,t.approved_at) >= ?")
        if (filter.toDate != null) conditions.add("COALESCE(t.completed_at,t.approved_at) < ?")
        return "WHERE ${conditions.joinToString(" AND ")}"
    }

    private fun importFilterParameters(filter: ReportFilter): MutableList<Any> =
        mutableListOf<Any>().apply {
            filter.warehouseId?.let(::add)
            filter.productId?.let(::add)
            filter.categoryId?.let(::add)
            filter.supplierId?.let(::add)
            filter.userId?.let(::add)
            filter.batchCode?.takeIf { it.isNotBlank() }?.let(::add)
            filter.fromDate?.let { add(startOfDay(it)) }
            filter.toDate?.let { add(nextDay(it)) }
        }

    private fun exportFilterParameters(filter: ReportFilter): MutableList<Any> =
        mutableListOf<Any>().apply {
            filter.warehouseId?.let(::add)
            filter.productId?.let(::add)
            filter.categoryId?.let(::add)
            filter.userId?.let(::add)
            filter.transactionSubtype?.takeIf { it.isNotBlank() }?.let(::add)
            filter.batchCode?.takeIf { it.isNotBlank() }?.let(::add)
            filter.fromDate?.let { add(startOfDay(it)) }
            filter.toDate?.let { add(nextDay(it)) }
        }

    private fun movementFilterParameters(filter: ReportFilter): MutableList<Any> =
        mutableListOf<Any>().apply {
            filter.transactionId?.let(::add)
            filter.warehouseId?.let(::add)
            filter.productId?.let(::add)
            filter.categoryId?.let(::add)
            filter.userId?.let(::add)
            filter.batchCode?.takeIf { it.isNotBlank() }?.let(::add)
            filter.transactionType?.takeIf { it.isNotBlank() }?.let(::add)
            filter.transactionSubtype?.takeIf { it.isNotBlank() }?.let(::add)
            filter.fromDate?.let { add(startOfDay(it)) }
            filter.toDate?.let { add(nextDay(it)) }
        }

    private fun expiringFilterParameters(filter: ReportFilter): MutableList<Any> =
        mutableListOf<Any>().apply {
            if (!filter.expiryFrom.isNullOrBlank()) add(LocalDate.parse(filter.expiryFrom))
            if (!filter.expiryTo.isNullOrBlank()) add(LocalDate.parse(filter.expiryTo))
            filter.warehouseId?.let(::add)
            filter.productId?.let(::add)
            filter.categoryId?.let(::add)
            filter.batchCode?.takeIf { it.isNotBlank() }?.let(::add)
        }

    private fun stocktakeFilterParameters(filter: ReportFilter): MutableList<Any> =
        mutableListOf<Any>().apply {
            filter.warehouseId?.let(::add)
            filter.productId?.let(::add)
            filter.categoryId?.let(::add)
            filter.status?.takeIf { it.isNotBlank() }?.let(::add)
            filter.batchCode?.takeIf { it.isNotBlank() }?.let(::add)
            filter.userId?.let(::add)
            filter.fromDate?.let { add(startOfDay(it)) }
            filter.toDate?.let { add(nextDay(it)) }
        }

    private fun filterParameters(filter: ReportFilter, includeDates: Boolean): MutableList<Any> =
        mutableListOf<Any>().apply {
            filter.warehouseId?.let(::add)
            filter.productId?.let(::add)
            filter.categoryId?.let(::add)
            filter.batchCode?.takeIf { it.isNotBlank() }?.let(::add)
            if (includeDates) {
                filter.fromDate?.let { add(startOfDay(it)) }
                filter.toDate?.let { add(nextDay(it)) }
            }
        }

    private fun summaryParameters(filter: ReportFilter): MutableList<Any> =
        mutableListOf<Any>().apply {
            add(filter.fromDate?.let { startOfDay(it) } ?: Timestamp.valueOf("1000-01-01 00:00:00"))
            add(filter.toDate?.let { nextDay(it) } ?: Timestamp.valueOf("9999-12-31 23:59:59"))
            filter.warehouseId?.let(::add)
            filter.productId?.let(::add)
            filter.categoryId?.let(::add)
            filter.batchCode?.takeIf { it.isNotBlank() }?.let(::add)
        }

    private fun startOfDay(value: String): Timestamp =
        Timestamp.valueOf(LocalDate.parse(value).atStartOfDay())

    private fun nextDay(value: String): Timestamp =
        Timestamp.valueOf(LocalDate.parse(value).plusDays(1).atStartOfDay())

    private fun <T> pagedPage(
        page: Int,
        size: Int,
        countSql: String,
        selectSql: String,
        parameters: List<Any>,
        countParameters: List<Any> = parameters,
        mapper: (ResultSet) -> T
    ): PageResult<T> {
        require(page >= 1) { "Số trang phải lớn hơn hoặc bằng 1." }
        require(size in 1..100) { "Kích thước trang phải nằm trong khoảng từ 1 đến 100." }

        val offset = (page.toLong() - 1L) * size.toLong()
        return dataSource.connection.use { connection ->
            val totalItems = connection.prepareStatement(countSql).use { statement ->
                bindParameters(statement, countParameters)
                statement.executeQuery().use { rs ->
                    if (rs.next()) rs.getLong(1) else 0L
                }
            }
            val items = connection.prepareStatement(selectSql).use { statement ->
                bindParameters(statement, parameters)
                statement.setInt(parameters.size + 1, size)
                statement.setLong(parameters.size + 2, offset)
                statement.executeQuery().use { rs ->
                    buildList {
                        while (rs.next()) add(mapper(rs))
                    }
                }
            }
            val totalPages = if (totalItems == 0L) 0 else ((totalItems - 1L) / size + 1L).toInt()
            PageResult(items, page, size, totalItems, totalPages)
        }
    }

    private fun <T> allRows(
        sql: String,
        parameters: List<Any>,
        mapper: (ResultSet) -> T
    ): List<T> = dataSource.connection.use { connection ->
        connection.prepareStatement(sql.substringBefore("\nLIMIT ? OFFSET ?")).use { statement ->
            bindParameters(statement, parameters)
            statement.executeQuery().use { rs ->
                buildList {
                    while (rs.next()) add(mapper(rs))
                }
            }
        }
    }

    private fun bindParameters(statement: PreparedStatement, parameters: List<Any>) {
        parameters.forEachIndexed { index, value ->
            if (value is LocalDate) statement.setDate(index + 1, java.sql.Date.valueOf(value))
            else statement.setObject(index + 1, value)
        }
    }
}
