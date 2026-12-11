package com.sis.backend.repository

import com.sis.backend.dto.*
import com.sis.backend.util.DeltaCalculator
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
        
        val conditions = mutableListOf<String>()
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

        val selectWarehouseSql = "SELECT warehouse_id FROM transactions WHERE transaction_id = ?"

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
            SET status = 'APPROVED', approved_by_id = ?, approved_at = NOW(), updated_at = NOW()
            WHERE transaction_id = ? AND status = 'PENDING'
        """.trimIndent()

        val selectDetailsSql = """
            SELECT product_id, batch_code, quantity
            FROM transaction_details
            WHERE transaction_id = ?
        """.trimIndent()

        val selectWarehouseSql = "SELECT warehouse_id FROM transactions WHERE transaction_id = ?"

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
            SET status = 'REJECTED', rejection_reason = ?, approved_by_id = ?, updated_at = NOW()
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
