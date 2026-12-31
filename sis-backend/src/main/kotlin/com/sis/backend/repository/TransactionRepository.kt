package com.sis.backend.repository

import com.sis.backend.dto.*
import com.sis.backend.exception.ForbiddenException
import com.sis.backend.exception.ResourceNotFoundException
import com.sis.backend.exception.ValidationException
import com.sis.backend.util.DeltaCalculator
import com.sis.backend.util.StocktakeAdjustmentMarker
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.sql.DataSource

/**
 * Repository xử lý truy vấn transactions (UC37, UC38).
 * 
 * @property dataSource Nguồn kết nối cơ sở dữ liệu.
 */
class TransactionRepository(
    private val dataSource: DataSource
) {
    
    private val dateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss")

    fun createDraft(request: CreateTransactionRequest, userId: Long): Long {
        val insertHeaderSql = """
            INSERT INTO transactions (
                warehouse_id, supplier_id, user_id, transaction_type,
                transaction_subtype, status, note
            ) VALUES (?, ?, ?, 'IMPORT', 'PURCHASE', 'DRAFT', ?)
        """.trimIndent()
        val insertDetailSql = """
            INSERT INTO transaction_details (
                transaction_id, product_id, batch_code, manufacture_date,
                expiry_date, quantity, unit_price, note
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
        """.trimIndent()

        return dataSource.connection.use { connection ->
            connection.autoCommit = false
            try {
                val transactionId = connection.prepareStatement(
                    insertHeaderSql,
                    java.sql.Statement.RETURN_GENERATED_KEYS
                ).use { statement ->
                    statement.setLong(1, request.warehouseId)
                    if (request.supplierId == null) statement.setNull(2, java.sql.Types.INTEGER)
                    else statement.setLong(2, request.supplierId)
                    statement.setLong(3, userId)
                    statement.setString(4, request.note)
                    statement.executeUpdate()
                    statement.generatedKeys.use { keys ->
                        if (!keys.next()) error("Không lấy được ID phiếu nhập vừa tạo.")
                        keys.getLong(1)
                    }
                }

                connection.prepareStatement(insertDetailSql).use { statement ->
                    request.details.forEach { detail ->
                        statement.setLong(1, transactionId)
                        statement.setLong(2, detail.productId)
                        statement.setString(3, detail.batchCode.orEmpty())
                        if (detail.manufactureDate == null) statement.setNull(4, java.sql.Types.DATE)
                        else statement.setDate(4, java.sql.Date.valueOf(detail.manufactureDate))
                        if (detail.expiryDate == null) statement.setNull(5, java.sql.Types.DATE)
                        else statement.setDate(5, java.sql.Date.valueOf(detail.expiryDate))
                        statement.setInt(6, detail.quantity.intValueExact())
                        statement.setBigDecimal(7, detail.unitPrice ?: BigDecimal.ZERO)
                        statement.setString(8, detail.note)
                        statement.addBatch()
                    }
                    statement.executeBatch()
                }
                connection.commit()
                transactionId
            } catch (e: Exception) {
                connection.rollback()
                throw e
            } finally {
                connection.autoCommit = true
            }
        }
    }

    fun updateImportDraft(
        transactionId: Long,
        userId: Long,
        isAdmin: Boolean,
        request: UpdateImportDraftRequest
    ) {
        dataSource.connection.use { connection ->
            connection.autoCommit = false
            try {
                val header = lockTransaction(connection, transactionId)
                requireImportDraftOwner(header, userId, isAdmin)
                connection.prepareStatement(
                    "UPDATE transactions SET warehouse_id = ?, supplier_id = ?, note = ? WHERE transaction_id = ?"
                ).use { statement ->
                    statement.setLong(1, request.warehouseId)
                    if (request.supplierId == null) statement.setNull(2, java.sql.Types.INTEGER)
                    else statement.setLong(2, request.supplierId)
                    statement.setString(3, request.note)
                    statement.setLong(4, transactionId)
                    statement.executeUpdate()
                }
                request.details?.let { details ->
                    connection.prepareStatement("DELETE FROM transaction_details WHERE transaction_id = ?").use {
                        it.setLong(1, transactionId)
                        it.executeUpdate()
                    }
                    insertDetails(connection, transactionId, details)
                }
                connection.commit()
            } catch (e: Exception) {
                connection.rollback()
                throw e
            } finally {
                connection.autoCommit = true
            }
        }
    }

    fun submitImportDraft(transactionId: Long, userId: Long, isAdmin: Boolean) {
        withLockedTransaction(transactionId) { connection, header ->
            requireImportDraftOwner(header, userId, isAdmin)
            val detailCount = connection.prepareStatement(
                "SELECT COUNT(*) FROM transaction_details WHERE transaction_id = ?"
            ).use { statement ->
                statement.setLong(1, transactionId)
                statement.executeQuery().use { result -> result.next(); result.getInt(1) }
            }
            if (detailCount == 0) throw ValidationException("Phiếu nhập phải có ít nhất một dòng sản phẩm trước khi gửi duyệt.")
            connection.prepareStatement(
                "UPDATE transactions SET status = 'PENDING', submitted_at = CURRENT_TIMESTAMP WHERE transaction_id = ?"
            ).use { statement ->
                statement.setLong(1, transactionId)
                statement.executeUpdate()
            }
        }
    }

    fun approveImport(transactionId: Long, approverId: Long) {
        withLockedTransaction(transactionId) { connection, header ->
            requireImportStatus(header, "PENDING")
            if (header.userId == approverId) throw ValidationException("Người lập phiếu không được tự phê duyệt phiếu của mình.")
            connection.prepareStatement(
                "UPDATE transactions SET status = 'APPROVED', approved_by = ?, approved_at = CURRENT_TIMESTAMP, rejection_reason = NULL WHERE transaction_id = ?"
            ).use { statement ->
                statement.setLong(1, approverId)
                statement.setLong(2, transactionId)
                statement.executeUpdate()
            }
        }
    }

    fun rejectImport(transactionId: Long, approverId: Long, reason: String) {
        withLockedTransaction(transactionId) { connection, header ->
            requireImportStatus(header, "PENDING")
            if (header.userId == approverId) throw ValidationException("Người lập phiếu không được tự từ chối phiếu của mình.")
            connection.prepareStatement(
                "UPDATE transactions SET status = 'REJECTED', approved_by = ?, approved_at = CURRENT_TIMESTAMP, rejection_reason = ? WHERE transaction_id = ?"
            ).use { statement ->
                statement.setLong(1, approverId)
                statement.setString(2, reason)
                statement.setLong(3, transactionId)
                statement.executeUpdate()
            }
        }
    }

    fun confirmImport(transactionId: Long) {
        withLockedTransaction(transactionId) { connection, header ->
            requireImportStatus(header, "APPROVED")
            val details = connection.prepareStatement(
                "SELECT product_id, batch_code, manufacture_date, expiry_date, quantity, unit_price FROM transaction_details WHERE transaction_id = ? ORDER BY product_id, detail_id FOR UPDATE"
            ).use { statement ->
                statement.setLong(1, transactionId)
                statement.executeQuery().use { result ->
                    buildList {
                        while (result.next()) {
                            add(
                                ImportLine(
                                    productId = result.getLong("product_id"),
                                    batchCode = result.getString("batch_code"),
                                    manufactureDate = result.getDate("manufacture_date"),
                                    expiryDate = result.getDate("expiry_date"),
                                    quantity = result.getInt("quantity"),
                                    unitPrice = result.getBigDecimal("unit_price")
                                )
                            )
                        }
                    }
                }
            }
            if (details.isEmpty()) throw ValidationException("Không thể xác nhận phiếu nhập chưa có sản phẩm.")

            val averageByProduct = mutableMapOf<Long, Pair<Int, BigDecimal>>()
            details.forEach { line ->
                val current = averageByProduct[line.productId] ?: run {
                    val product = connection.prepareStatement(
                        "SELECT cost_price FROM products WHERE product_id = ? FOR UPDATE"
                    ).use { statement ->
                        statement.setLong(1, line.productId)
                        statement.executeQuery().use { result ->
                            if (!result.next()) throw ResourceNotFoundException("Sản phẩm", line.productId)
                            result.getBigDecimal("cost_price")
                        }
                    }
                    val currentQuantity = connection.prepareStatement(
                        "SELECT stock_quantity FROM inventory WHERE product_id = ? ORDER BY inventory_id FOR UPDATE"
                    ).use { statement ->
                        statement.setLong(1, line.productId)
                        statement.executeQuery().use { result ->
                            var total = 0
                            while (result.next()) total = Math.addExact(total, result.getInt(1))
                            total
                        }
                    }
                    currentQuantity to product
                }
                val newQuantity = Math.addExact(current.first, line.quantity)
                val newCost = if (newQuantity == 0) current.second else
                    (current.second.multiply(BigDecimal.valueOf(current.first.toLong()))
                        .add(line.unitPrice.multiply(BigDecimal.valueOf(line.quantity.toLong()))))
                        .divide(BigDecimal.valueOf(newQuantity.toLong()), 2, java.math.RoundingMode.HALF_UP)
                averageByProduct[line.productId] = newQuantity to newCost

                connection.prepareStatement(
                    """INSERT INTO inventory (warehouse_id, product_id, batch_code, manufacture_date, expiry_date, stock_quantity)
                       VALUES (?, ?, ?, ?, ?, ?)
                       ON DUPLICATE KEY UPDATE stock_quantity = stock_quantity + VALUES(stock_quantity),
                         manufacture_date = COALESCE(manufacture_date, VALUES(manufacture_date)),
                         expiry_date = COALESCE(expiry_date, VALUES(expiry_date))"""
                ).use { statement ->
                    statement.setLong(1, header.warehouseId)
                    statement.setLong(2, line.productId)
                    statement.setString(3, line.batchCode)
                    if (line.manufactureDate == null) statement.setNull(4, java.sql.Types.DATE)
                    else statement.setDate(4, line.manufactureDate)
                    if (line.expiryDate == null) statement.setNull(5, java.sql.Types.DATE)
                    else statement.setDate(5, line.expiryDate)
                    statement.setInt(6, line.quantity)
                    statement.executeUpdate()
                }
            }
            averageByProduct.forEach { (productId, average) ->
                connection.prepareStatement("UPDATE products SET cost_price = ? WHERE product_id = ?").use { statement ->
                    statement.setBigDecimal(1, average.second)
                    statement.setLong(2, productId)
                    statement.executeUpdate()
                }
            }
            connection.prepareStatement(
                "UPDATE transactions SET status = 'COMPLETED', completed_at = CURRENT_TIMESTAMP WHERE transaction_id = ? AND status = 'APPROVED'"
            ).use { statement ->
                statement.setLong(1, transactionId)
                if (statement.executeUpdate() != 1) throw ValidationException("Trạng thái phiếu đã thay đổi; vui lòng tải lại.")
            }
        }
    }

    fun cancelImport(transactionId: Long, userId: Long, isAdmin: Boolean) {
        withLockedTransaction(transactionId) { connection, header ->
            if (header.transactionType != "IMPORT") throw ValidationException("Chỉ hỗ trợ hủy phiếu nhập.")
            if (header.status !in setOf("DRAFT", "PENDING", "APPROVED")) {
                throw ValidationException("Chỉ có thể hủy phiếu chưa hoàn tất.")
            }
            if (!isAdmin && header.userId != userId) throw ForbiddenException("Bạn chỉ được hủy phiếu do mình lập.")
            connection.prepareStatement(
                "UPDATE transactions SET status = 'CANCELLED', cancelled_at = CURRENT_TIMESTAMP WHERE transaction_id = ?"
            ).use { statement ->
                statement.setLong(1, transactionId)
                statement.executeUpdate()
            }
        }
    }

    fun listImports(
        warehouseId: Long?, supplierId: Long?, productId: Long?, status: String?, userId: Long?,
        fromDate: LocalDate?, toDate: LocalDate?, page: Int, size: Int
    ): Pair<List<TransactionImportListItem>, Long> {
        require(page >= 1) { "Số trang phải >= 1." }
        require(size in 1..100) { "Kích thước trang phải từ 1 đến 100." }
        val conditions = mutableListOf("t.transaction_type = 'IMPORT'")
        val parameters = mutableListOf<Any>()
        warehouseId?.let { conditions += "t.warehouse_id = ?"; parameters += it }
        supplierId?.let { conditions += "t.supplier_id = ?"; parameters += it }
        productId?.let { conditions += "EXISTS (SELECT 1 FROM transaction_details fd WHERE fd.transaction_id = t.transaction_id AND fd.product_id = ?)"; parameters += it }
        status?.let { conditions += "t.status = ?"; parameters += it }
        userId?.let { conditions += "t.user_id = ?"; parameters += it }
        fromDate?.let { conditions += "t.created_at >= ?"; parameters += java.sql.Date.valueOf(it) }
        toDate?.let { conditions += "t.created_at < ?"; parameters += java.sql.Date.valueOf(it.plusDays(1)) }
        val whereClause = "WHERE ${conditions.joinToString(" AND ")}"
        val countSql = "SELECT COUNT(*) FROM transactions t $whereClause"
        val dataSql = """
            SELECT t.transaction_id, t.transaction_type, t.transaction_subtype, t.status, t.created_at,
                   t.submitted_at, t.approved_at, t.completed_at, t.warehouse_id, w.warehouse_name,
                   t.supplier_id, s.supplier_name, t.user_id, u.full_name AS created_by_name, t.note,
                   COUNT(d.detail_id) AS detail_count, COALESCE(SUM(d.quantity), 0) AS total_quantity,
                   GROUP_CONCAT(DISTINCT p.product_name ORDER BY p.product_name SEPARATOR ', ') AS products
            FROM transactions t
            INNER JOIN warehouses w ON w.warehouse_id = t.warehouse_id
            LEFT JOIN suppliers s ON s.supplier_id = t.supplier_id
            INNER JOIN users u ON u.user_id = t.user_id
            LEFT JOIN transaction_details d ON d.transaction_id = t.transaction_id
            LEFT JOIN products p ON p.product_id = d.product_id
            $whereClause
            GROUP BY t.transaction_id
            ORDER BY t.created_at DESC, t.transaction_id DESC
            LIMIT ? OFFSET ?
        """.trimIndent()
        return dataSource.connection.use { connection ->
            val total = connection.prepareStatement(countSql).use { statement ->
                bindParameters(statement, parameters)
                statement.executeQuery().use { result -> result.next(); result.getLong(1) }
            }
            val items = connection.prepareStatement(dataSql).use { statement ->
                bindParameters(statement, parameters)
                statement.setInt(parameters.size + 1, size)
                statement.setLong(parameters.size + 2, (page - 1L) * size)
                statement.executeQuery().use { result ->
                    buildList {
                        while (result.next()) {
                            add(TransactionImportListItem(
                                transactionId = result.getLong("transaction_id"),
                                transactionType = result.getString("transaction_type"),
                                transactionSubtype = result.getString("transaction_subtype"),
                                status = result.getString("status"),
                                createdAt = result.getTimestamp("created_at").toLocalDateTime().format(dateTimeFormatter),
                                submittedAt = result.getTimestamp("submitted_at")?.toLocalDateTime()?.format(dateTimeFormatter),
                                approvedAt = result.getTimestamp("approved_at")?.toLocalDateTime()?.format(dateTimeFormatter),
                                completedAt = result.getTimestamp("completed_at")?.toLocalDateTime()?.format(dateTimeFormatter),
                                warehouseId = result.getLong("warehouse_id"),
                                warehouseName = result.getString("warehouse_name"),
                                supplierId = result.getLong("supplier_id").let { if (result.wasNull()) null else it },
                                supplierName = result.getString("supplier_name"),
                                createdById = result.getLong("user_id"),
                                createdByName = result.getString("created_by_name"),
                                note = result.getString("note"),
                                detailCount = result.getInt("detail_count"),
                                totalQuantity = result.getBigDecimal("total_quantity"),
                                products = result.getString("products")
                            ))
                        }
                    }
                }
            }
            items to total
        }
    }

    private data class ImportLine(
        val productId: Long, val batchCode: String,
        val manufactureDate: java.sql.Date?, val expiryDate: java.sql.Date?,
        val quantity: Int, val unitPrice: BigDecimal
    )

    private data class LockedTransaction(
        val userId: Long, val transactionType: String, val status: String, val warehouseId: Long
    )

    private fun lockTransaction(connection: java.sql.Connection, transactionId: Long): LockedTransaction =
        connection.prepareStatement(
            "SELECT user_id, transaction_type, status, warehouse_id FROM transactions WHERE transaction_id = ? FOR UPDATE"
        ).use { statement ->
            statement.setLong(1, transactionId)
            statement.executeQuery().use { result ->
                if (!result.next()) throw ResourceNotFoundException("Phiếu", transactionId)
                LockedTransaction(result.getLong("user_id"), result.getString("transaction_type"), result.getString("status"), result.getLong("warehouse_id"))
            }
        }

    private fun withLockedTransaction(transactionId: Long, action: (java.sql.Connection, LockedTransaction) -> Unit) {
        dataSource.connection.use { connection ->
            connection.autoCommit = false
            try {
                val header = lockTransaction(connection, transactionId)
                action(connection, header)
                connection.commit()
            } catch (e: Exception) {
                connection.rollback()
                throw e
            } finally {
                connection.autoCommit = true
            }
        }
    }

    private fun requireImportDraftOwner(header: LockedTransaction, userId: Long, isAdmin: Boolean) {
        requireImportStatus(header, "DRAFT")
        if (!isAdmin && header.userId != userId) throw ForbiddenException("Bạn chỉ được sửa phiếu nhập do mình lập.")
    }

    private fun requireImportStatus(header: LockedTransaction, expectedStatus: String) {
        if (header.transactionType != "IMPORT") throw ValidationException("Chỉ hỗ trợ phiếu nhập kho.")
        if (header.status != expectedStatus) throw ValidationException("Phiếu phải ở trạng thái $expectedStatus để thực hiện thao tác này.")
    }

    private fun insertDetails(
        connection: java.sql.Connection, transactionId: Long, details: List<CreateTransactionDetailRequest>
    ) {
        if (details.isEmpty()) return
        val sql = """INSERT INTO transaction_details (transaction_id, product_id, batch_code, manufacture_date, expiry_date, quantity, unit_price, note) VALUES (?, ?, ?, ?, ?, ?, ?, ?)"""
        connection.prepareStatement(sql).use { statement ->
            details.forEach { detail ->
                statement.setLong(1, transactionId)
                statement.setLong(2, detail.productId)
                statement.setString(3, detail.batchCode.orEmpty())
                if (detail.manufactureDate == null) statement.setNull(4, java.sql.Types.DATE) else statement.setDate(4, java.sql.Date.valueOf(detail.manufactureDate))
                if (detail.expiryDate == null) statement.setNull(5, java.sql.Types.DATE) else statement.setDate(5, java.sql.Date.valueOf(detail.expiryDate))
                statement.setInt(6, detail.quantity.intValueExact())
                statement.setBigDecimal(7, detail.unitPrice ?: BigDecimal.ZERO)
                statement.setString(8, detail.note)
                statement.addBatch()
            }
            statement.executeBatch()
        }
    }

    /**
     * Lấy lịch sử biến động với phân trang (UC37).
     * 
     * Mỗi dòng = 1 transaction_detail.
     * Không ép COMPLETED, mặc định mọi trạng thái.
     * 
     * @param productId Lọc theo sản phẩm.
     * @param warehouseId Lọc theo kho (source hoặc target).
     * @param type Transaction type (IMPORT, EXPORT, TRANSFER, STOCKTAKE, ADJUSTMENT).
     * @param status Transaction status (6 giá trị).
     * @param userId Lọc theo người tạo hoặc người duyệt.
     * @param fromDate Ngày bắt đầu (không bắt buộc).
     * @param toDate Ngày kết thúc (không bắt buộc).
     * @param sortBy Cột sắp xếp (whitelist: txTime, productName, quantity, transactionType).
     * @param sortDir ASC hoặc DESC.
     * @param page Trang hiện tại.
     * @param size Số dòng mỗi trang.
     * @return Danh sách movements và tổng số dòng.
     */
    fun getTransactionMovements(
        productId: Long? = null,
        warehouseId: Long? = null,
        type: String? = null,
        status: String? = null,
        userId: Long? = null,
        fromDate: LocalDate? = null,
        toDate: LocalDate? = null,
        sortBy: String = "txTime",
        sortDir: String = "DESC",
        page: Int = 1,
        size: Int = 10
    ): Pair<List<TransactionMovementResponse>, Long> {
        
        require(page >= 1) { "Page phải >= 1" }
        require(size in 1..100) { "Size phải từ 1-100" }
        
        val baseSql = """
            SELECT 
                t.transaction_id,
                t.transaction_type,
                t.transaction_subtype,
                t.status,
                COALESCE(t.completed_at, t.created_at) AS tx_time,
                d.product_id,
                p.sku,
                p.product_name,
                p.unit,
                d.batch_code,
                d.quantity,
                d.difference_quantity,
                t.warehouse_id,
                w.warehouse_name,
                t.target_warehouse_id,
                tw.warehouse_name AS target_warehouse_name,
                t.user_id AS created_by_id,
                u.full_name AS created_by_name
            FROM transaction_details d
            INNER JOIN transactions t ON d.transaction_id = t.transaction_id
            INNER JOIN products p ON d.product_id = p.product_id
            INNER JOIN warehouses w ON t.warehouse_id = w.warehouse_id
            LEFT JOIN warehouses tw ON t.target_warehouse_id = tw.warehouse_id
            LEFT JOIN users u ON t.user_id = u.user_id
        """.trimIndent()
        
        val conditions = mutableListOf(
            "NOT (t.transaction_type = 'ADJUSTMENT' AND t.note LIKE '${StocktakeAdjustmentMarker.NOTE_PREFIX}%')"
        )
        val parameters = mutableListOf<Any>()
        
        productId?.let {
            conditions.add("d.product_id = ?")
            parameters.add(it)
        }
        
        warehouseId?.let {
            conditions.add("(t.warehouse_id = ? OR t.target_warehouse_id = ?)")
            parameters.add(it)
            parameters.add(it)
        }
        
        type?.let {
            conditions.add("t.transaction_type = ?")
            parameters.add(it)
        }
        
        status?.let {
            conditions.add("t.status = ?")
            parameters.add(it)
        }
        
        userId?.let {
            conditions.add("(t.user_id = ? OR t.approved_by = ?)")
            parameters.add(it)
            parameters.add(it)
        }
        
        fromDate?.let {
            conditions.add("COALESCE(t.completed_at, t.created_at) >= ?")
            parameters.add(it.toString())
        }
        
        toDate?.let {
            // Inclusive, không exclusive như UC36
            conditions.add("COALESCE(t.completed_at, t.created_at) <= ?")
            parameters.add(it.toString())
        }
        
        val whereClause = if (conditions.isEmpty()) "" 
            else "WHERE ${conditions.joinToString(" AND ")}"
        
        // Whitelist sort
        val allowedSortColumns = mapOf(
            "txTime" to "tx_time",
            "productName" to "p.product_name",
            "quantity" to "d.quantity",
            "transactionType" to "t.transaction_type"
        )
        
        val sortColumn = allowedSortColumns[sortBy] ?: "tx_time"
        val sortDirection = if (sortDir.uppercase() == "ASC") "ASC" else "DESC"
        
        // Count query
        val countSql = """
            SELECT COUNT(*) FROM (
                $baseSql
                $whereClause
            ) AS subquery
        """.trimIndent()
        
        // Data query
        val offset = (page - 1) * size
        val dataSql = """
            $baseSql
            $whereClause
            ORDER BY $sortColumn $sortDirection, t.transaction_id DESC
            LIMIT ? OFFSET ?
        """.trimIndent()
        
        return dataSource.connection.use { conn ->
            // Count
            val totalItems = conn.prepareStatement(countSql).use { stmt ->
                bindParameters(stmt, parameters)
                stmt.executeQuery().use { rs ->
                    if (rs.next()) rs.getLong(1) else 0L
                }
            }
            
            // Data
            val items = conn.prepareStatement(dataSql).use { stmt ->
                bindParameters(stmt, parameters)
                stmt.setInt(parameters.size + 1, size)
                stmt.setInt(parameters.size + 2, offset)
                
                stmt.executeQuery().use { rs ->
                    buildList {
                        while (rs.next()) {
                            val transactionType = rs.getString("transaction_type")
                            val transactionSubtype = rs.getString("transaction_subtype")
                            val quantity = rs.getBigDecimal("quantity")
                            val differenceQuantity = rs.getBigDecimal("difference_quantity")
                            val statusValue = rs.getString("status")
                            val warehouseName = rs.getString("warehouse_name")
                            val targetWarehouseName = rs.getString("target_warehouse_name")
                            
                            // Tính delta bằng DeltaCalculator
                            val delta = DeltaCalculator.calculate(
                                transactionType = transactionType,
                                adjustmentReason = transactionSubtype,
                                quantity = quantity,
                                differenceQuantity = differenceQuantity,
                                isSource = true
                            )
                            
                            // Movement label
                            val movementLabel = DeltaCalculator.getMovementLabel(
                                transactionType = transactionType,
                                adjustmentReason = transactionSubtype
                            )
                            
                            // affectsStock = true if COMPLETED
                            val affectsStock = (statusValue == "COMPLETED")
                            
                            val txTime = rs.getTimestamp("tx_time")?.toLocalDateTime()
                                ?.format(dateTimeFormatter) ?: ""
                            
                            add(
                                TransactionMovementResponse(
                                    transactionId = rs.getLong("transaction_id"),
                                    transactionType = transactionType,
                                    transactionSubtype = transactionSubtype,
                                    status = statusValue,
                                    txTime = txTime,
                                    productId = rs.getLong("product_id"),
                                    sku = rs.getString("sku"),
                                    productName = rs.getString("product_name"),
                                    unit = rs.getString("unit"),
                                    batchCode = rs.getString("batch_code"),
                                    quantity = quantity,
                                    differenceQuantity = differenceQuantity,
                                    warehouseId = rs.getLong("warehouse_id"),
                                    warehouseName = warehouseName,
                                    targetWarehouseId = rs.getLong("target_warehouse_id").let {
                                        if (rs.wasNull()) null else it
                                    },
                                    targetWarehouseName = targetWarehouseName,
                                    createdById = rs.getLong("created_by_id").let {
                                        if (rs.wasNull()) null else it
                                    },
                                    createdByName = rs.getString("created_by_name"),
                                    delta = delta,
                                    movementLabel = movementLabel,
                                    affectsStock = affectsStock
                                )
                            )
                        }
                    }
                }
            }
            
            Pair(items, totalItems)
        }
    }
    
    /**
     * Lấy chi tiết giao dịch theo ID (UC38).
     * 
     * @param transactionId ID giao dịch.
     * @return Chi tiết giao dịch hoặc null nếu không tồn tại.
     */
    fun getTransactionDetail(transactionId: Long): TransactionDetailResponse? {
        // Query header
        val headerSql = """
            SELECT 
                t.transaction_id,
                t.transaction_type,
                t.transaction_subtype,
                t.status,
                t.note,
                t.rejection_reason,
                t.created_at,
                t.submitted_at,
                t.approved_at,
                t.completed_at,
                t.cancelled_at,
                t.warehouse_id,
                w.warehouse_name,
                t.target_warehouse_id,
                tw.warehouse_name AS target_warehouse_name,
                t.supplier_id,
                s.supplier_name,
                t.user_id AS created_by_id,
                u1.full_name AS created_by_name,
                t.approved_by AS approved_by_id,
                u2.full_name AS approved_by_name
            FROM transactions t
            INNER JOIN warehouses w ON t.warehouse_id = w.warehouse_id
            LEFT JOIN warehouses tw ON t.target_warehouse_id = tw.warehouse_id
            LEFT JOIN suppliers s ON t.supplier_id = s.supplier_id
            LEFT JOIN users u1 ON t.user_id = u1.user_id
            LEFT JOIN users u2 ON t.approved_by = u2.user_id
            WHERE t.transaction_id = ?
        """.trimIndent()
        
        // Query details
        val detailsSql = """
            SELECT 
                d.detail_id,
                d.product_id,
                p.sku,
                p.product_name,
                p.unit,
                d.batch_code,
                d.manufacture_date,
                d.expiry_date,
                d.quantity,
                d.unit_price,
                d.system_quantity,
                d.actual_quantity,
                d.difference_quantity,
                d.note
            FROM transaction_details d
            INNER JOIN products p ON d.product_id = p.product_id
            WHERE d.transaction_id = ?
            ORDER BY d.detail_id
        """.trimIndent()
        
        return dataSource.connection.use { conn ->
            // Get header
            val header = conn.prepareStatement(headerSql).use { stmt ->
                stmt.setLong(1, transactionId)
                stmt.executeQuery().use { rs ->
                    if (!rs.next()) return@use null
                    
                    mapOf(
                        "transactionId" to rs.getLong("transaction_id"),
                        "transactionType" to rs.getString("transaction_type"),
                        "transactionSubtype" to rs.getString("transaction_subtype"),
                        "status" to rs.getString("status"),
                        "note" to rs.getString("note"),
                        "rejectionReason" to rs.getString("rejection_reason"),
                        "createdAt" to rs.getTimestamp("created_at")?.toLocalDateTime()?.format(dateTimeFormatter),
                        "submittedAt" to rs.getTimestamp("submitted_at")?.toLocalDateTime()?.format(dateTimeFormatter),
                        "approvedAt" to rs.getTimestamp("approved_at")?.toLocalDateTime()?.format(dateTimeFormatter),
                        "completedAt" to rs.getTimestamp("completed_at")?.toLocalDateTime()?.format(dateTimeFormatter),
                        "cancelledAt" to rs.getTimestamp("cancelled_at")?.toLocalDateTime()?.format(dateTimeFormatter),
                        "warehouseId" to rs.getLong("warehouse_id"),
                        "warehouseName" to rs.getString("warehouse_name"),
                        "targetWarehouseId" to rs.getLong("target_warehouse_id").let { if (rs.wasNull()) null else it },
                        "targetWarehouseName" to rs.getString("target_warehouse_name"),
                        "supplierId" to rs.getLong("supplier_id").let { if (rs.wasNull()) null else it },
                        "supplierName" to rs.getString("supplier_name"),
                        "createdById" to rs.getLong("created_by_id").let { if (rs.wasNull()) null else it },
                        "createdByName" to rs.getString("created_by_name"),
                        "approvedById" to rs.getLong("approved_by_id").let { if (rs.wasNull()) null else it },
                        "approvedByName" to rs.getString("approved_by_name")
                    )
                }
            } ?: return@use null
            
            // Get details
            val details = conn.prepareStatement(detailsSql).use { stmt ->
                stmt.setLong(1, transactionId)
                stmt.executeQuery().use { rs ->
                    buildList {
                        while (rs.next()) {
                            val unitPrice = rs.getBigDecimal("unit_price")
                            val quantity = rs.getBigDecimal("quantity")
                            val lineValue = if (unitPrice != null && quantity != null) {
                                unitPrice.multiply(quantity)
                            } else {
                                null
                            }
                            
                            add(
                                TransactionDetailItemResponse(
                                    detailId = rs.getLong("detail_id"),
                                    productId = rs.getLong("product_id"),
                                    sku = rs.getString("sku"),
                                    productName = rs.getString("product_name"),
                                    unit = rs.getString("unit"),
                                    batchCode = rs.getString("batch_code"),
                                    manufactureDate = rs.getDate("manufacture_date")?.toLocalDate()?.toString(),
                                    expiryDate = rs.getDate("expiry_date")?.toLocalDate()?.toString(),
                                    warehouseId = header["warehouseId"] as Long,
                                    warehouseName = header["warehouseName"] as String,
                                    targetWarehouseId = header["targetWarehouseId"] as Long?,
                                    targetWarehouseName = header["targetWarehouseName"] as String?,
                                    quantity = quantity,
                                    unitPrice = unitPrice,
                                    lineValue = lineValue,
                                    systemQuantity = rs.getBigDecimal("system_quantity"),
                                    actualQuantity = rs.getBigDecimal("actual_quantity"),
                                    differenceQuantity = rs.getBigDecimal("difference_quantity"),
                                    note = rs.getString("note")
                                )
                            )
                        }
                    }
                }
            }
            
            // Calculate summary
            val totalLines = details.size
            val totalQuantity = details.mapNotNull { it.quantity }.fold(BigDecimal.ZERO) { acc, qty -> acc.add(qty) }
            
            val transactionType = header["transactionType"] as String
            val totalValue = if (transactionType in listOf("IMPORT", "EXPORT")) {
                details.mapNotNull { it.lineValue }.fold(BigDecimal.ZERO) { acc, value -> acc.add(value) }
            } else {
                null
            }
            
            val summary = TransactionSummaryResponse(
                totalLines = totalLines,
                totalQuantity = totalQuantity,
                totalValue = totalValue
            )
            
            // Chỉ trả rejectionReason nếu status = REJECTED
            val rejectionReason = if (header["status"] == "REJECTED") {
                header["rejectionReason"] as String?
            } else {
                null
            }
            
            TransactionDetailResponse(
                transactionId = header["transactionId"] as Long,
                transactionType = header["transactionType"] as String,
                transactionSubtype = header["transactionSubtype"] as String?,
                status = header["status"] as String,
                note = header["note"] as String?,
                rejectionReason = rejectionReason,
                createdAt = header["createdAt"] as String? ?: "",
                submittedAt = header["submittedAt"] as String?,
                approvedAt = header["approvedAt"] as String?,
                completedAt = header["completedAt"] as String?,
                cancelledAt = header["cancelledAt"] as String?,
                warehouseId = header["warehouseId"] as Long,
                warehouseName = header["warehouseName"] as String,
                targetWarehouseId = header["targetWarehouseId"] as Long?,
                targetWarehouseName = header["targetWarehouseName"] as String?,
                supplierId = header["supplierId"] as Long?,
                supplierName = header["supplierName"] as String?,
                createdById = header["createdById"] as Long?,
                createdByName = header["createdByName"] as String?,
                approvedById = header["approvedById"] as Long?,
                approvedByName = header["approvedByName"] as String?,
                details = details,
                summary = summary
            )
        }
    }

    /**
     * US-52 / UC52: Lấy số lượng tồn kho khả dụng (stock_quantity - reserved_quantity)
     * của sản phẩm/lô tại kho xuất nguồn.
     */
    fun getAvailableQuantity(
        warehouseId: Long,
        productId: Long,
        batchCode: String
    ): BigDecimal {
        val query = """
            SELECT (stock_quantity - reserved_quantity) AS available_qty
            FROM inventory
            WHERE warehouse_id = ?
              AND product_id = ?
              AND batch_code = ?
        """.trimIndent()

        return dataSource.connection.use { conn ->
            conn.prepareStatement(query).use { stmt ->
                stmt.setLong(1, warehouseId)
                stmt.setLong(2, productId)
                stmt.setString(3, batchCode.trim())
                stmt.executeQuery().use { rs ->
                    if (rs.next()) {
                        rs.getBigDecimal("available_qty") ?: BigDecimal.ZERO
                    } else {
                        BigDecimal.ZERO
                    }
                }
            }
        }
    }

    /**
     * US-78 / UC78: Lấy ngày hết hạn (expiry_date) của lô hàng từ bảng inventory.
     */
    fun getBatchExpiryDate(
        warehouseId: Long,
        productId: Long,
        batchCode: String
    ): LocalDate? {
        val query = """
            SELECT expiry_date
            FROM inventory
            WHERE warehouse_id = ? AND product_id = ? AND batch_code = ?
        """.trimIndent()

        return dataSource.connection.use { conn ->
            conn.prepareStatement(query).use { stmt ->
                stmt.setLong(1, warehouseId)
                stmt.setLong(2, productId)
                stmt.setString(3, batchCode.trim())
                stmt.executeQuery().use { rs ->
                    if (rs.next()) {
                        rs.getDate("expiry_date")?.toLocalDate()
                    } else {
                        null
                    }
                }
            }
        }
    }

    /**
     * US-49 / UC49: Tạo phiếu xuất kho ở trạng thái DRAFT.
     * Sử dụng JDBC transaction để insert vào `transactions` và `transaction_details`.
     */
    fun createExportDraftTransaction(
        userId: Long,
        request: CreateExportTransactionRequest
    ): CreateExportTransactionResponse {
        val insertTxSql = """
            INSERT INTO transactions (
                warehouse_id, target_warehouse_id, user_id, transaction_type, transaction_subtype, status, note, created_at
            ) VALUES (?, ?, ?, 'EXPORT', ?, 'DRAFT', ?, NOW())
        """.trimIndent()

        val insertDetailSql = """
            INSERT INTO transaction_details (
                transaction_id, product_id, batch_code, quantity, unit_price, note
            ) VALUES (?, ?, ?, ?, ?, ?)
        """.trimIndent()

        val selectWarehouseSql = "SELECT warehouse_name FROM warehouses WHERE warehouse_id = ?"
        val selectUserSql = "SELECT full_name FROM users WHERE user_id = ?"

        var transactionId: Long = -1
        var warehouseName = ""
        var targetWarehouseName: String? = null
        var userName: String? = null

        dataSource.connection.use { conn ->
            conn.autoCommit = false
            try {
                // Fetch warehouse_name
                conn.prepareStatement(selectWarehouseSql).use { stmt ->
                    stmt.setLong(1, request.warehouseId)
                    stmt.executeQuery().use { rs ->
                        if (rs.next()) {
                            warehouseName = rs.getString("warehouse_name") ?: ""
                        }
                    }
                }

                // Fetch target_warehouse_name if targetWarehouseId != null
                request.targetWarehouseId?.let { targetId ->
                    conn.prepareStatement(selectWarehouseSql).use { stmt ->
                        stmt.setLong(1, targetId)
                        stmt.executeQuery().use { rs ->
                            if (rs.next()) {
                                targetWarehouseName = rs.getString("warehouse_name")
                            }
                        }
                    }
                }

                // Fetch user full_name
                conn.prepareStatement(selectUserSql).use { stmt ->
                    stmt.setLong(1, userId)
                    stmt.executeQuery().use { rs ->
                        if (rs.next()) {
                            userName = rs.getString("full_name")
                        }
                    }
                }

                // Insert into transactions
                conn.prepareStatement(insertTxSql, java.sql.Statement.RETURN_GENERATED_KEYS).use { stmt ->
                    stmt.setLong(1, request.warehouseId)
                    if (request.targetWarehouseId != null) {
                        stmt.setLong(2, request.targetWarehouseId)
                    } else {
                        stmt.setNull(2, java.sql.Types.BIGINT)
                    }
                    stmt.setLong(3, userId)
                    stmt.setString(4, request.subtype)
                    stmt.setString(5, request.note)
                    stmt.executeUpdate()

                    stmt.generatedKeys.use { keys ->
                        if (keys.next()) {
                            transactionId = keys.getLong(1)
                        } else {
                            throw java.sql.SQLException("Tạo phiếu xuất kho thất bại, không lấy được ID")
                        }
                    }
                }

                // Insert details
                conn.prepareStatement(insertDetailSql).use { stmt ->
                    for (item in request.items) {
                        stmt.setLong(1, transactionId)
                        stmt.setLong(2, item.productId)
                        stmt.setString(3, item.batchCode)
                        stmt.setBigDecimal(4, item.quantity)
                        stmt.setBigDecimal(5, item.unitPrice)
                        stmt.setString(6, item.note)
                        stmt.addBatch()
                    }
                    stmt.executeBatch()
                }

                conn.commit()
            } catch (e: Exception) {
                conn.rollback()
                throw e
            } finally {
                conn.autoCommit = true
            }
        }

        val totalLines = request.items.size
        val totalQuantity = request.items.fold(BigDecimal.ZERO) { acc, item -> acc.add(item.quantity) }
        val totalValue = request.items.fold(BigDecimal.ZERO) { acc, item -> acc.add(item.quantity.multiply(item.unitPrice)) }

        return CreateExportTransactionResponse(
            transactionId = transactionId,
            transactionType = "EXPORT",
            transactionSubtype = request.subtype,
            status = "DRAFT",
            warehouseId = request.warehouseId,
            warehouseName = warehouseName,
            targetWarehouseId = request.targetWarehouseId,
            targetWarehouseName = targetWarehouseName,
            createdById = userId,
            createdByName = userName,
            note = request.note,
            createdAt = LocalDate.now().toString(),
            totalLines = totalLines,
            totalQuantity = totalQuantity,
            totalValue = totalValue
        )
    }

    /**
     * US-53 / UC53: Cập nhật phiếu xuất kho DRAFT.
     * Sử dụng JDBC transaction để update `transactions` và thay thế chi tiết trong `transaction_details`.
     */
    fun updateExportDraftTransaction(
        transactionId: Long,
        userId: Long,
        request: UpdateExportTransactionRequest
    ): CreateExportTransactionResponse {
        val updateTxSql = """
            UPDATE transactions
            SET warehouse_id = ?, target_warehouse_id = ?, transaction_subtype = ?, note = ?, updated_at = NOW()
            WHERE transaction_id = ? AND status = 'DRAFT'
        """.trimIndent()

        val deleteDetailsSql = "DELETE FROM transaction_details WHERE transaction_id = ?"

        val insertDetailSql = """
            INSERT INTO transaction_details (
                transaction_id, product_id, batch_code, quantity, unit_price, note
            ) VALUES (?, ?, ?, ?, ?, ?)
        """.trimIndent()

        val selectWarehouseSql = "SELECT warehouse_name FROM warehouses WHERE warehouse_id = ?"
        val selectUserSql = "SELECT full_name FROM users WHERE user_id = ?"

        var warehouseName = ""
        var targetWarehouseName: String? = null
        var userName: String? = null

        dataSource.connection.use { conn ->
            conn.autoCommit = false
            try {
                // Fetch warehouse_name
                conn.prepareStatement(selectWarehouseSql).use { stmt ->
                    stmt.setLong(1, request.warehouseId)
                    stmt.executeQuery().use { rs ->
                        if (rs.next()) {
                            warehouseName = rs.getString("warehouse_name") ?: ""
                        }
                    }
                }

                // Fetch target_warehouse_name if targetWarehouseId != null
                request.targetWarehouseId?.let { targetId ->
                    conn.prepareStatement(selectWarehouseSql).use { stmt ->
                        stmt.setLong(1, targetId)
                        stmt.executeQuery().use { rs ->
                            if (rs.next()) {
                                targetWarehouseName = rs.getString("warehouse_name")
                            }
                        }
                    }
                }

                // Fetch user full_name
                conn.prepareStatement(selectUserSql).use { stmt ->
                    stmt.setLong(1, userId)
                    stmt.executeQuery().use { rs ->
                        if (rs.next()) {
                            userName = rs.getString("full_name")
                        }
                    }
                }

                // Update transactions table
                conn.prepareStatement(updateTxSql).use { stmt ->
                    stmt.setLong(1, request.warehouseId)
                    if (request.targetWarehouseId != null) {
                        stmt.setLong(2, request.targetWarehouseId)
                    } else {
                        stmt.setNull(2, java.sql.Types.BIGINT)
                    }
                    stmt.setString(3, request.subtype)
                    stmt.setString(4, request.note)
                    stmt.setLong(5, transactionId)
                    val rows = stmt.executeUpdate()
                    if (rows == 0) {
                        throw java.sql.SQLException("Cập nhật thất bại: Phiếu không tồn tại hoặc không ở trạng thái DRAFT")
                    }
                }

                // Delete old details
                conn.prepareStatement(deleteDetailsSql).use { stmt ->
                    stmt.setLong(1, transactionId)
                    stmt.executeUpdate()
                }

                // Insert new details
                conn.prepareStatement(insertDetailSql).use { stmt ->
                    for (item in request.items) {
                        stmt.setLong(1, transactionId)
                        stmt.setLong(2, item.productId)
                        stmt.setString(3, item.batchCode)
                        stmt.setBigDecimal(4, item.quantity)
                        stmt.setBigDecimal(5, item.unitPrice)
                        stmt.setString(6, item.note)
                        stmt.addBatch()
                    }
                    stmt.executeBatch()
                }

                conn.commit()
            } catch (e: Exception) {
                conn.rollback()
                throw e
            } finally {
                conn.autoCommit = true
            }
        }

        val totalLines = request.items.size
        val totalQuantity = request.items.fold(BigDecimal.ZERO) { acc, item -> acc.add(item.quantity) }
        val totalValue = request.items.fold(BigDecimal.ZERO) { acc, item -> acc.add(item.quantity.multiply(item.unitPrice)) }

        return CreateExportTransactionResponse(
            transactionId = transactionId,
            transactionType = "EXPORT",
            transactionSubtype = request.subtype,
            status = "DRAFT",
            warehouseId = request.warehouseId,
            warehouseName = warehouseName,
            targetWarehouseId = request.targetWarehouseId,
            targetWarehouseName = targetWarehouseName,
            createdById = userId,
            createdByName = userName,
            note = request.note,
            createdAt = LocalDate.now().toString(),
            totalLines = totalLines,
            totalQuantity = totalQuantity,
            totalValue = totalValue
        )
    }

    /**
     * US-54 / UC54: Gửi duyệt phiếu xuất kho DRAFT và TĂNG reserved_quantity trong inventory.
     * Sử dụng JDBC transaction atomic để cập nhật `status = 'PENDING'`, `submitted_at = NOW()`
     * và tăng `reserved_quantity = reserved_quantity + quantity` trong bảng `inventory`.
     */
    fun submitExportTransactionForApproval(
        transactionId: Long,
        userId: Long
    ): SubmitExportTransactionResponse {
        val updateTxSql = """
            UPDATE transactions
            SET status = 'PENDING', submitted_at = NOW(), updated_at = NOW()
            WHERE transaction_id = ? AND status = 'DRAFT'
        """.trimIndent()

        val selectDetailsSql = """
            SELECT product_id, batch_code, quantity
            FROM transaction_details
            WHERE transaction_id = ?
        """.trimIndent()

        val selectHeaderSql = "SELECT warehouse_id, user_id FROM transactions WHERE transaction_id = ?"

        val updateReservedQtySql = """
            UPDATE inventory
            SET reserved_quantity = reserved_quantity + ?, updated_at = NOW()
            WHERE warehouse_id = ? AND product_id = ? AND batch_code = ?
        """.trimIndent()

        var warehouseId: Long = -1

        dataSource.connection.use { conn ->
            conn.autoCommit = false
            try {
                // Fetch warehouse_id
                conn.prepareStatement(selectHeaderSql).use { stmt ->
                    stmt.setLong(1, transactionId)
                    stmt.executeQuery().use { rs ->
                        if (rs.next()) {
                            warehouseId = rs.getLong("warehouse_id")
                            val creatorId = rs.getLong("user_id")
                            if (creatorId == userId) {
                                throw ValidationException("Người lập phiếu không được tự từ chối phiếu xuất của mình.")
                            }
                        } else {
                            throw java.sql.SQLException("Không tìm thấy phiếu xuất kho")
                        }
                    }
                }

                // Update status = PENDING
                conn.prepareStatement(updateTxSql).use { stmt ->
                    stmt.setLong(1, transactionId)
                    val rows = stmt.executeUpdate()
                    if (rows == 0) {
                        throw java.sql.SQLException("Gửi duyệt thất bại: Phiếu không ở trạng thái DRAFT")
                    }
                }

                // Fetch details and update reserved_quantity
                val items = mutableListOf<Triple<Long, String, BigDecimal>>()
                conn.prepareStatement(selectDetailsSql).use { stmt ->
                    stmt.setLong(1, transactionId)
                    stmt.executeQuery().use { rs ->
                        while (rs.next()) {
                            items.add(
                                Triple(
                                    rs.getLong("product_id"),
                                    rs.getString("batch_code") ?: "",
                                    rs.getBigDecimal("quantity")
                                )
                            )
                        }
                    }
                }

                conn.prepareStatement(updateReservedQtySql).use { stmt ->
                    for ((productId, batchCode, qty) in items) {
                        stmt.setBigDecimal(1, qty)
                        stmt.setLong(2, warehouseId)
                        stmt.setLong(3, productId)
                        stmt.setString(4, batchCode.trim())
                        stmt.addBatch()
                    }
                    stmt.executeBatch()
                }

                conn.commit()
            } catch (e: Exception) {
                conn.rollback()
                throw e
            } finally {
                conn.autoCommit = true
            }
        }

        return SubmitExportTransactionResponse(
            transactionId = transactionId,
            transactionType = "EXPORT",
            status = "PENDING",
            submittedAt = LocalDate.now().toString()
        )
    }

    /**
     * US-55 / UC55: Phê duyệt phiếu xuất kho PENDING.
     * Trừ stock_quantity, giảm reserved_quantity trong inventory và đổi status = 'APPROVED'.
     */
    fun approveExportTransaction(
        transactionId: Long,
        userId: Long
    ): ApproveExportTransactionResponse {
        val updateTxSql = """
            UPDATE transactions
            SET status = 'APPROVED', approved_by = ?, approved_at = NOW(), updated_at = NOW()
            WHERE transaction_id = ? AND status = 'PENDING'
        """.trimIndent()

        val selectDetailsSql = """
            SELECT product_id, batch_code, quantity
            FROM transaction_details
            WHERE transaction_id = ?
        """.trimIndent()

        val selectHeaderSql = "SELECT warehouse_id, user_id FROM transactions WHERE transaction_id = ?"

        val updateInventorySql = """
            UPDATE inventory
            SET stock_quantity = stock_quantity - ?,
                reserved_quantity = reserved_quantity - ?,
                updated_at = NOW()
            WHERE warehouse_id = ? AND product_id = ? AND batch_code = ?
        """.trimIndent()

        var warehouseId: Long = -1

        dataSource.connection.use { conn ->
            conn.autoCommit = false
            try {
                conn.prepareStatement(selectHeaderSql).use { stmt ->
                    stmt.setLong(1, transactionId)
                    stmt.executeQuery().use { rs ->
                        if (rs.next()) {
                            warehouseId = rs.getLong("warehouse_id")
                            val creatorId = rs.getLong("user_id")
                            if (creatorId == userId) {
                                throw ValidationException("Người lập phiếu không được tự phê duyệt phiếu xuất của mình.")
                            }
                        } else {
                            throw java.sql.SQLException("Không tìm thấy phiếu xuất kho")
                        }
                    }
                }

                conn.prepareStatement(updateTxSql).use { stmt ->
                    stmt.setLong(1, userId)
                    stmt.setLong(2, transactionId)
                    val rows = stmt.executeUpdate()
                    if (rows == 0) {
                        throw java.sql.SQLException("Phê duyệt thất bại: Phiếu không ở trạng thái PENDING")
                    }
                }

                val items = mutableListOf<Triple<Long, String, BigDecimal>>()
                conn.prepareStatement(selectDetailsSql).use { stmt ->
                    stmt.setLong(1, transactionId)
                    stmt.executeQuery().use { rs ->
                        while (rs.next()) {
                            items.add(
                                Triple(
                                    rs.getLong("product_id"),
                                    rs.getString("batch_code") ?: "",
                                    rs.getBigDecimal("quantity")
                                )
                            )
                        }
                    }
                }

                conn.prepareStatement(updateInventorySql).use { stmt ->
                    for ((productId, batchCode, qty) in items) {
                        stmt.setBigDecimal(1, qty)
                        stmt.setBigDecimal(2, qty)
                        stmt.setLong(3, warehouseId)
                        stmt.setLong(4, productId)
                        stmt.setString(5, batchCode.trim())
                        stmt.addBatch()
                    }
                    stmt.executeBatch()
                }

                conn.commit()
            } catch (e: Exception) {
                conn.rollback()
                throw e
            } finally {
                conn.autoCommit = true
            }
        }

        return ApproveExportTransactionResponse(
            transactionId = transactionId,
            approvedById = userId,
            approvedAt = LocalDate.now().toString()
        )
    }

    /**
     * US-55 / UC55: Từ chối phiếu xuất kho PENDING.
     * Giảm reserved_quantity trong inventory, đổi status = 'REJECTED' và lưu rejection_reason.
     */
    fun rejectExportTransaction(
        transactionId: Long,
        userId: Long,
        rejectionReason: String
    ): RejectExportTransactionResponse {
        val updateTxSql = """
            UPDATE transactions
            SET status = 'REJECTED', rejection_reason = ?, approved_by = ?, approved_at = NOW(), updated_at = NOW()
            WHERE transaction_id = ? AND status = 'PENDING'
        """.trimIndent()

        val selectDetailsSql = """
            SELECT product_id, batch_code, quantity
            FROM transaction_details
            WHERE transaction_id = ?
        """.trimIndent()

        val selectWarehouseSql = "SELECT warehouse_id FROM transactions WHERE transaction_id = ?"

        val releaseReservedQtySql = """
            UPDATE inventory
            SET reserved_quantity = reserved_quantity - ?, updated_at = NOW()
            WHERE warehouse_id = ? AND product_id = ? AND batch_code = ?
        """.trimIndent()

        var warehouseId: Long = -1

        dataSource.connection.use { conn ->
            conn.autoCommit = false
            try {
                conn.prepareStatement(selectWarehouseSql).use { stmt ->
                    stmt.setLong(1, transactionId)
                    stmt.executeQuery().use { rs ->
                        if (rs.next()) {
                            warehouseId = rs.getLong("warehouse_id")
                        } else {
                            throw java.sql.SQLException("Không tìm thấy phiếu xuất kho")
                        }
                    }
                }

                conn.prepareStatement(updateTxSql).use { stmt ->
                    stmt.setString(1, rejectionReason)
                    stmt.setLong(2, userId)
                    stmt.setLong(3, transactionId)
                    val rows = stmt.executeUpdate()
                    if (rows == 0) {
                        throw java.sql.SQLException("Từ chối thất bại: Phiếu không ở trạng thái PENDING")
                    }
                }

                val items = mutableListOf<Triple<Long, String, BigDecimal>>()
                conn.prepareStatement(selectDetailsSql).use { stmt ->
                    stmt.setLong(1, transactionId)
                    stmt.executeQuery().use { rs ->
                        while (rs.next()) {
                            items.add(
                                Triple(
                                    rs.getLong("product_id"),
                                    rs.getString("batch_code") ?: "",
                                    rs.getBigDecimal("quantity")
                                )
                            )
                        }
                    }
                }

                conn.prepareStatement(releaseReservedQtySql).use { stmt ->
                    for ((productId, batchCode, qty) in items) {
                        stmt.setBigDecimal(1, qty)
                        stmt.setLong(2, warehouseId)
                        stmt.setLong(3, productId)
                        stmt.setString(4, batchCode.trim())
                        stmt.addBatch()
                    }
                    stmt.executeBatch()
                }

                conn.commit()
            } catch (e: Exception) {
                conn.rollback()
                throw e
            } finally {
                conn.autoCommit = true
            }
        }

        return RejectExportTransactionResponse(
            transactionId = transactionId,
            rejectionReason = rejectionReason,
            approvedById = userId
        )
    }

    /**
     * US-56 / UC56: Xác nhận xuất kho COMPLETED.
     * Cập nhật status = 'COMPLETED', completed_at = NOW(), trừ tồn kho thực tế kho nguồn
     * và cộng tồn kho kho đích nếu là xuất chuyển nội bộ (INTERNAL).
     */
    fun completeExportTransaction(
        transactionId: Long,
        userId: Long
    ): CompleteExportTransactionResponse {
        val updateTxSql = """
            UPDATE transactions
            SET status = 'COMPLETED', completed_at = NOW(), updated_at = NOW()
            WHERE transaction_id = ? AND status IN ('APPROVED', 'PENDING', 'DRAFT')
        """.trimIndent()

        val selectTxInfoSql = "SELECT warehouse_id, target_warehouse_id, transaction_subtype, status FROM transactions WHERE transaction_id = ?"

        val selectDetailsSql = """
            SELECT product_id, batch_code, quantity
            FROM transaction_details
            WHERE transaction_id = ?
        """.trimIndent()

        val updateSourceInventorySql = """
            UPDATE inventory
            SET stock_quantity = stock_quantity - ?, updated_at = NOW()
            WHERE warehouse_id = ? AND product_id = ? AND batch_code = ?
        """.trimIndent()

        val upsertTargetInventorySql = """
            INSERT INTO inventory (warehouse_id, product_id, batch_code, stock_quantity, reserved_quantity, min_stock, max_stock, created_at, updated_at)
            VALUES (?, ?, ?, ?, 0, 0, 1000, NOW(), NOW())
            ON DUPLICATE KEY UPDATE stock_quantity = stock_quantity + VALUES(stock_quantity), updated_at = NOW()
        """.trimIndent()

        var sourceWarehouseId: Long = -1
        var targetWarehouseId: Long? = null
        var subtype = ""
        var prevStatus = ""

        dataSource.connection.use { conn ->
            conn.autoCommit = false
            try {
                conn.prepareStatement(selectTxInfoSql).use { stmt ->
                    stmt.setLong(1, transactionId)
                    stmt.executeQuery().use { rs ->
                        if (rs.next()) {
                            sourceWarehouseId = rs.getLong("warehouse_id")
                            targetWarehouseId = rs.getLong("target_warehouse_id").takeIf { !rs.wasNull() }
                            subtype = rs.getString("transaction_subtype") ?: "SALE"
                            prevStatus = rs.getString("status") ?: ""
                        } else {
                            throw java.sql.SQLException("Không tìm thấy phiếu xuất kho")
                        }
                    }
                }

                conn.prepareStatement(updateTxSql).use { stmt ->
                    stmt.setLong(1, transactionId)
                    val rows = stmt.executeUpdate()
                    if (rows == 0) {
                        throw java.sql.SQLException("Xác nhận hoàn tất thất bại: Phiếu không ở trạng thái hợp lệ để hoàn tất")
                    }
                }

                val items = mutableListOf<Triple<Long, String, BigDecimal>>()
                conn.prepareStatement(selectDetailsSql).use { stmt ->
                    stmt.setLong(1, transactionId)
                    stmt.executeQuery().use { rs ->
                        while (rs.next()) {
                            items.add(
                                Triple(
                                    rs.getLong("product_id"),
                                    rs.getString("batch_code") ?: "",
                                    rs.getBigDecimal("quantity")
                                )
                            )
                        }
                    }
                }

                if (prevStatus != "APPROVED") {
                    conn.prepareStatement(updateSourceInventorySql).use { stmt ->
                        for ((productId, batchCode, qty) in items) {
                            stmt.setBigDecimal(1, qty)
                            stmt.setLong(2, sourceWarehouseId)
                            stmt.setLong(3, productId)
                            stmt.setString(4, batchCode.trim())
                            stmt.addBatch()
                        }
                        stmt.executeBatch()
                    }
                }

                if (subtype == "INTERNAL" && targetWarehouseId != null && targetWarehouseId!! > 0) {
                    conn.prepareStatement(upsertTargetInventorySql).use { stmt ->
                        for ((productId, batchCode, qty) in items) {
                            stmt.setLong(1, targetWarehouseId!!)
                            stmt.setLong(2, productId)
                            stmt.setString(3, batchCode.trim())
                            stmt.setBigDecimal(4, qty)
                            stmt.addBatch()
                        }
                        stmt.executeBatch()
                    }
                }

                conn.commit()
            } catch (e: Exception) {
                conn.rollback()
                throw e
            } finally {
                conn.autoCommit = true
            }
        }

        return CompleteExportTransactionResponse(
            transactionId = transactionId,
            completedAt = LocalDate.now().toString()
        )
    }

    /**
     * US-57 / UC57: Hủy phiếu xuất kho DRAFT/PENDING và GIẢI PHÓNG reserved_quantity (nếu PENDING).
     */
    fun cancelExportTransaction(
        transactionId: Long,
        userId: Long,
        cancellationReason: String
    ): CancelExportTransactionResponse {
        val updateTxSql = """
            UPDATE transactions
            SET status = 'CANCELLED', rejection_reason = ?, cancelled_at = NOW(), updated_at = NOW()
            WHERE transaction_id = ? AND status IN ('DRAFT', 'PENDING')
        """.trimIndent()

        val selectTxInfoSql = "SELECT warehouse_id, status FROM transactions WHERE transaction_id = ?"

        val selectDetailsSql = """
            SELECT product_id, batch_code, quantity
            FROM transaction_details
            WHERE transaction_id = ?
        """.trimIndent()

        val releaseReservedQtySql = """
            UPDATE inventory
            SET reserved_quantity = reserved_quantity - ?, updated_at = NOW()
            WHERE warehouse_id = ? AND product_id = ? AND batch_code = ?
        """.trimIndent()

        var warehouseId: Long = -1
        var prevStatus = ""

        dataSource.connection.use { conn ->
            conn.autoCommit = false
            try {
                conn.prepareStatement(selectTxInfoSql).use { stmt ->
                    stmt.setLong(1, transactionId)
                    stmt.executeQuery().use { rs ->
                        if (rs.next()) {
                            warehouseId = rs.getLong("warehouse_id")
                            prevStatus = rs.getString("status") ?: ""
                        } else {
                            throw java.sql.SQLException("Không tìm thấy phiếu xuất kho")
                        }
                    }
                }

                conn.prepareStatement(updateTxSql).use { stmt ->
                    stmt.setString(1, cancellationReason)
                    stmt.setLong(2, transactionId)
                    val rows = stmt.executeUpdate()
                    if (rows == 0) {
                        throw java.sql.SQLException("Hủy phiếu thất bại: Phiếu không ở trạng thái DRAFT hoặc PENDING")
                    }
                }

                // Nếu trạng thái trước đó là PENDING (đã bị giữ chỗ), giải phóng số lượng giữ chỗ
                if (prevStatus == "PENDING") {
                    val items = mutableListOf<Triple<Long, String, BigDecimal>>()
                    conn.prepareStatement(selectDetailsSql).use { stmt ->
                        stmt.setLong(1, transactionId)
                        stmt.executeQuery().use { rs ->
                            while (rs.next()) {
                                items.add(
                                    Triple(
                                        rs.getLong("product_id"),
                                        rs.getString("batch_code") ?: "",
                                        rs.getBigDecimal("quantity")
                                    )
                                )
                            }
                        }
                    }

                    conn.prepareStatement(releaseReservedQtySql).use { stmt ->
                        for ((productId, batchCode, qty) in items) {
                            stmt.setBigDecimal(1, qty)
                            stmt.setLong(2, warehouseId)
                            stmt.setLong(3, productId)
                            stmt.setString(4, batchCode.trim())
                            stmt.addBatch()
                        }
                        stmt.executeBatch()
                    }
                }

                conn.commit()
            } catch (e: Exception) {
                conn.rollback()
                throw e
            } finally {
                conn.autoCommit = true
            }
        }

        return CancelExportTransactionResponse(
            transactionId = transactionId,
            cancellationReason = cancellationReason,
            cancelledAt = LocalDate.now().toString()
        )
    }

    private fun bindParameters(stmt: java.sql.PreparedStatement, params: List<Any>) {
        params.forEachIndexed { index, value ->
            when (value) {
                is Long -> stmt.setLong(index + 1, value)
                is String -> stmt.setString(index + 1, value)
            }
        }
    }
}
