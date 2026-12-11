package com.sis.backend.repository

import com.sis.backend.dto.AddStocktakeItemRequest
import com.sis.backend.dto.PageResult
import com.sis.backend.dto.StocktakeCandidateResponse
import com.sis.backend.dto.StocktakeItemResponse
import com.sis.backend.dto.StocktakeResponse
import com.sis.backend.dto.StocktakeScanResponse
import com.sis.backend.exception.ForbiddenException
import com.sis.backend.exception.ResourceNotFoundException
import com.sis.backend.exception.ValidationException
import com.sis.backend.util.StocktakeAdjustmentMarker
import java.sql.Connection
import java.sql.ResultSet
import java.sql.Timestamp
import java.time.format.DateTimeFormatter
import javax.sql.DataSource

class StocktakeRepository(
    private val dataSource: DataSource
) {
    private val dateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss")

    fun create(warehouseId: Long, userId: Long, note: String?): Long =
        inTransaction { connection ->
            connection.prepareStatement(
                "SELECT warehouse_id FROM warehouses WHERE warehouse_id = ? AND is_active = TRUE"
            ).use { statement ->
                statement.setLong(1, warehouseId)
                statement.executeQuery().use { result ->
                    if (!result.next()) throw ResourceNotFoundException("Kho đang hoạt động", warehouseId)
                }
            }

            connection.prepareStatement(
                """
                INSERT INTO transactions
                    (warehouse_id, user_id, transaction_type, transaction_subtype, status, note)
                VALUES (?, ?, 'STOCKTAKE', 'COUNT', 'DRAFT', ?)
                """.trimIndent(),
                java.sql.Statement.RETURN_GENERATED_KEYS
            ).use { statement ->
                statement.setLong(1, warehouseId)
                statement.setLong(2, userId)
                statement.setString(3, note?.trim()?.takeIf(String::isNotEmpty))
                statement.executeUpdate()
                statement.generatedKeys.use { keys ->
                    if (!keys.next()) error("Không lấy được mã phiếu kiểm kê vừa tạo.")
                    keys.getLong(1)
                }
            }
        }

    fun listCandidates(
        stocktakeId: Long,
        userId: Long,
        isAdmin: Boolean,
        code: String? = null
    ): List<StocktakeCandidateResponse> = dataSource.connection.use { connection ->
        val header = findHeaderForEdit(connection, stocktakeId, userId, isAdmin)
        val normalizedCode = code?.trim()?.takeIf(String::isNotEmpty)
        val sql = buildString {
            append(
                """
                SELECT i.inventory_id, i.product_id, p.sku, p.barcode, p.product_name, p.unit,
                       i.batch_code, i.manufacture_date, i.expiry_date,
                       i.stock_quantity, i.reserved_quantity
                FROM inventory i
                INNER JOIN products p ON p.product_id = i.product_id
                WHERE i.warehouse_id = ? AND p.is_active = TRUE
                """.trimIndent()
            )
            if (normalizedCode != null) append(" AND (p.sku = ? OR p.barcode = ?)")
            append(" ORDER BY p.product_name, i.batch_code, i.inventory_id")
        }
        connection.prepareStatement(sql).use { statement ->
            statement.setLong(1, header.warehouseId)
            if (normalizedCode != null) {
                statement.setString(2, normalizedCode)
                statement.setString(3, normalizedCode)
            }
            statement.executeQuery().use { result ->
                buildList {
                    while (result.next()) add(result.toCandidate())
                }
            }
        }
    }

    fun addItem(
        stocktakeId: Long,
        request: AddStocktakeItemRequest,
        userId: Long,
        isAdmin: Boolean
    ): StocktakeItemResponse = inTransaction { connection ->
        val header = lockHeaderForEdit(connection, stocktakeId, userId, isAdmin)
        val candidate = findCandidate(
            connection,
            header.warehouseId,
            request.productId,
            request.batchCode
        ) ?: throw ResourceNotFoundException(
            "Dòng tồn kho cho sản phẩm/lô",
            "${request.productId}/${request.batchCode}"
        )
        addCandidate(connection, stocktakeId, candidate)
    }

    fun scan(
        stocktakeId: Long,
        code: String,
        batchCode: String?,
        userId: Long,
        isAdmin: Boolean
    ): StocktakeScanResponse = inTransaction { connection ->
        val header = lockHeaderForEdit(connection, stocktakeId, userId, isAdmin)
        val normalizedCode = code.trim()
        if (normalizedCode.isEmpty()) throw ValidationException("Vui lòng nhập SKU hoặc mã vạch.")

        val candidates = findCandidatesForCode(connection, header.warehouseId, normalizedCode)
        if (candidates.isEmpty()) {
            throw ResourceNotFoundException("Mã sản phẩm hoặc dòng tồn kho", normalizedCode)
        }

        val selected = batchCode?.let { requestedBatch ->
            candidates.firstOrNull { it.batchCode == requestedBatch }
                ?: throw ResourceNotFoundException("Lô hàng cho mã sản phẩm", requestedBatch)
        } ?: when (candidates.size) {
            1 -> candidates.single()
            else -> return@inTransaction StocktakeScanResponse(candidates = candidates)
        }

        StocktakeScanResponse(
            addedItem = addCandidate(connection, stocktakeId, selected),
            candidates = emptyList()
        )
    }

    fun recordCount(
        stocktakeId: Long,
        detailId: Long,
        actualQuantity: Int,
        userId: Long,
        isAdmin: Boolean
    ): StocktakeItemResponse = inTransaction { connection ->
        if (actualQuantity < 0) throw ValidationException("Số lượng thực tế không được âm.")
        lockHeaderForEdit(connection, stocktakeId, userId, isAdmin)
        connection.prepareStatement(
            """
            UPDATE transaction_details
            SET actual_quantity = ?
            WHERE detail_id = ? AND transaction_id = ?
            """.trimIndent()
        ).use { statement ->
            statement.setInt(1, actualQuantity)
            statement.setLong(2, detailId)
            statement.setLong(3, stocktakeId)
            if (statement.executeUpdate() == 0) {
                throw ResourceNotFoundException("Dòng kiểm kê", detailId)
            }
        }
        findItem(connection, stocktakeId, detailId)
            ?: throw ResourceNotFoundException("Dòng kiểm kê", detailId)
    }

    fun submit(stocktakeId: Long, userId: Long, isAdmin: Boolean): StocktakeResponse =
        inTransaction { connection ->
            lockHeaderForEdit(connection, stocktakeId, userId, isAdmin)
            connection.prepareStatement(
                """
                SELECT COUNT(*) AS line_count,
                       COALESCE(SUM(actual_quantity IS NULL), 0) AS uncounted
                FROM transaction_details WHERE transaction_id = ?
                """.trimIndent()
            ).use { statement ->
                statement.setLong(1, stocktakeId)
                statement.executeQuery().use { result ->
                    result.next()
                    if (result.getInt("line_count") == 0) {
                        throw ValidationException("Phiếu kiểm kê phải có ít nhất một dòng hàng.")
                    }
                    if (result.getInt("uncounted") > 0) {
                        throw ValidationException("Vui lòng nhập số lượng thực tế cho tất cả dòng kiểm kê.")
                    }
                }
            }
            connection.prepareStatement(
                """
                UPDATE transactions
                SET status = 'PENDING', submitted_at = CURRENT_TIMESTAMP
                WHERE transaction_id = ? AND status = 'DRAFT'
                """.trimIndent()
            ).use { statement ->
                statement.setLong(1, stocktakeId)
                if (statement.executeUpdate() != 1) {
                    throw ValidationException("Chỉ có thể gửi phiếu kiểm kê đang ở trạng thái DRAFT.")
                }
            }
            requireStocktake(connection, stocktakeId)
        }

    fun approve(stocktakeId: Long, adminId: Long): StocktakeResponse =
        transitionApproval(stocktakeId, adminId, approve = true, rejectionReason = null)

    fun reject(stocktakeId: Long, adminId: Long, rejectionReason: String): StocktakeResponse {
        val reason = rejectionReason.trim()
        if (reason.isEmpty()) throw ValidationException("Vui lòng nhập lý do từ chối.")
        return transitionApproval(stocktakeId, adminId, approve = false, rejectionReason = reason)
    }

    fun apply(stocktakeId: Long, adminId: Long): Pair<StocktakeResponse, List<Long>> =
        inTransaction { connection ->
            val header = lockHeader(connection, stocktakeId)
            if (header.status == "COMPLETED") {
                return@inTransaction requireStocktake(connection, stocktakeId) to
                    findAdjustmentIds(connection, stocktakeId)
            }
            if (header.status != "APPROVED") {
                throw ValidationException("Chỉ có thể áp dụng phiếu kiểm kê đã được Admin duyệt.")
            }

            val lines = connection.prepareStatement(
                """
                SELECT d.detail_id, d.product_id, d.batch_code, d.manufacture_date, d.expiry_date,
                       d.system_quantity, d.actual_quantity,
                       i.inventory_id, i.stock_quantity, i.reserved_quantity
                FROM transaction_details d
                INNER JOIN inventory i
                    ON i.warehouse_id = ? AND i.product_id = d.product_id
                   AND i.batch_code = d.batch_code
                WHERE d.transaction_id = ?
                ORDER BY i.inventory_id
                FOR UPDATE
                """.trimIndent()
            ).use { statement ->
                statement.setLong(1, header.warehouseId)
                statement.setLong(2, stocktakeId)
                statement.executeQuery().use { result ->
                    buildList {
                        while (result.next()) {
                            val actual = result.getInt("actual_quantity").let {
                                if (result.wasNull()) null else it
                            } ?: throw ValidationException("Thiếu số lượng thực tế ở dòng ${result.getLong("detail_id")}.")
                            val system = result.getInt("system_quantity")
                            val current = result.getInt("stock_quantity")
                            if (current != system) {
                                throw ValidationException(
                                    "Tồn kho của dòng ${result.getLong("detail_id")} đã thay đổi từ lúc chụp số liệu; vui lòng kiểm đếm lại."
                                )
                            }
                            val reserved = result.getInt("reserved_quantity")
                            if (actual < reserved) {
                                throw ValidationException(
                                    "Số đếm thực tế ($actual) thấp hơn số lượng giữ chỗ ($reserved) ở dòng ${result.getLong("detail_id")}."
                                )
                            }
                            add(
                                ApplyLine(
                                    inventoryId = result.getLong("inventory_id"),
                                    productId = result.getLong("product_id"),
                                    batchCode = result.getString("batch_code"),
                                    manufactureDate = result.getDate("manufacture_date")?.toLocalDate()?.toString(),
                                    expiryDate = result.getDate("expiry_date")?.toLocalDate()?.toString(),
                                    systemQuantity = system,
                                    actualQuantity = actual,
                                )
                            )
                        }
                    }
                }
            }
            val detailCount = connection.prepareStatement(
                "SELECT COUNT(*) FROM transaction_details WHERE transaction_id = ?"
            ).use { statement ->
                statement.setLong(1, stocktakeId)
                statement.executeQuery().use { result -> result.next(); result.getInt(1) }
            }
            if (lines.size != detailCount || lines.isEmpty()) {
                throw ValidationException("Có dòng kiểm kê không còn tồn tại trong kho; vui lòng kiểm tra lại.")
            }

            val differences = lines.filter { it.actualQuantity != it.systemQuantity }
            val adjustmentIds = listOf("SURPLUS", "SHORTAGE").mapNotNull { subtype ->
                val matching = differences.filter {
                    if (subtype == "SURPLUS") it.actualQuantity > it.systemQuantity
                    else it.actualQuantity < it.systemQuantity
                }
                if (matching.isEmpty()) null else insertAdjustment(connection, header, stocktakeId, adminId, subtype, matching)
            }

            connection.prepareStatement(
                "UPDATE inventory SET stock_quantity = ? WHERE inventory_id = ? AND stock_quantity = ?"
            ).use { statement ->
                lines.forEach { line ->
                    statement.setInt(1, line.actualQuantity)
                    statement.setLong(2, line.inventoryId)
                    statement.setInt(3, line.systemQuantity)
                    if (statement.executeUpdate() != 1) {
                        throw ValidationException("Tồn kho đã thay đổi trong lúc áp dụng; vui lòng kiểm đếm lại.")
                    }
                }
            }
            connection.prepareStatement(
                """
                UPDATE transactions SET status = 'COMPLETED', completed_at = CURRENT_TIMESTAMP
                WHERE transaction_id = ? AND status = 'APPROVED'
                """.trimIndent()
            ).use { statement ->
                statement.setLong(1, stocktakeId)
                if (statement.executeUpdate() != 1) {
                    throw ValidationException("Trạng thái phiếu kiểm kê đã thay đổi; vui lòng tải lại.")
                }
            }
            requireStocktake(connection, stocktakeId) to adjustmentIds
        }

    fun getById(stocktakeId: Long): StocktakeResponse? = dataSource.connection.use { connection ->
        getById(connection, stocktakeId)
    }

    fun listHistory(
        warehouseId: Long?,
        status: String?,
        page: Int,
        size: Int
    ): PageResult<StocktakeResponse> {
        require(page >= 1) { "page phải từ 1 trở lên." }
        require(size in 1..100) { "size phải từ 1 đến 100." }
        val conditions = mutableListOf("t.transaction_type = 'STOCKTAKE'")
        val parameters = mutableListOf<Any>()
        warehouseId?.let {
            conditions += "t.warehouse_id = ?"
            parameters += it
        }
        status?.let {
            conditions += "t.status = ?"
            parameters += it
        }
        val where = conditions.joinToString(" AND ")
        dataSource.connection.use { connection ->
            val total = connection.prepareStatement(
                "SELECT COUNT(*) FROM transactions t WHERE $where"
            ).use { statement ->
                bind(statement, parameters)
                statement.executeQuery().use { result -> result.next(); result.getLong(1) }
            }
            val ids = connection.prepareStatement(
                """
                SELECT t.transaction_id FROM transactions t
                WHERE $where ORDER BY t.created_at DESC, t.transaction_id DESC
                LIMIT ? OFFSET ?
                """.trimIndent()
            ).use { statement ->
                bind(statement, parameters)
                statement.setInt(parameters.size + 1, size)
                statement.setInt(parameters.size + 2, (page - 1) * size)
                statement.executeQuery().use { result ->
                    buildList { while (result.next()) add(result.getLong(1)) }
                }
            }
            val items = ids.mapNotNull { getById(connection, it) }
            return PageResult(
                items = items,
                page = page,
                size = size,
                totalItems = total,
                totalPages = if (total == 0L) 0 else ((total - 1) / size + 1).toInt()
            )
        }
    }

    private fun transitionApproval(
        stocktakeId: Long,
        adminId: Long,
        approve: Boolean,
        rejectionReason: String?
    ): StocktakeResponse = inTransaction { connection ->
        val header = lockHeader(connection, stocktakeId)
        if (header.status != "PENDING") {
            throw ValidationException("Chỉ có thể duyệt hoặc từ chối phiếu kiểm kê đang ở trạng thái PENDING.")
        }
        if (header.createdById == adminId) {
            throw ForbiddenException("Admin không thể duyệt phiếu kiểm kê do chính mình lập.")
        }
        connection.prepareStatement(
            """
            UPDATE transactions
            SET status = ?, approved_by = ?, approved_at = CURRENT_TIMESTAMP, rejection_reason = ?
            WHERE transaction_id = ? AND status = 'PENDING'
            """.trimIndent()
        ).use { statement ->
            statement.setString(1, if (approve) "APPROVED" else "REJECTED")
            statement.setLong(2, adminId)
            statement.setString(3, rejectionReason)
            statement.setLong(4, stocktakeId)
            if (statement.executeUpdate() != 1) {
                throw ValidationException("Trạng thái phiếu đã thay đổi; vui lòng tải lại.")
            }
        }
        requireStocktake(connection, stocktakeId)
    }

    private fun insertAdjustment(
        connection: Connection,
        header: LockedHeader,
        stocktakeId: Long,
        adminId: Long,
        subtype: String,
        lines: List<ApplyLine>
    ): Long {
        val transactionId = connection.prepareStatement(
            """
            INSERT INTO transactions
                (warehouse_id, user_id, transaction_type, transaction_subtype, status,
                 note, completed_at)
            VALUES (?, ?, 'ADJUSTMENT', ?, 'COMPLETED', ?, CURRENT_TIMESTAMP)
            """.trimIndent(),
            java.sql.Statement.RETURN_GENERATED_KEYS
        ).use { statement ->
            statement.setLong(1, header.warehouseId)
            statement.setLong(2, adminId)
            statement.setString(3, subtype)
            statement.setString(4, StocktakeAdjustmentMarker.note(stocktakeId))
            statement.executeUpdate()
            statement.generatedKeys.use { keys ->
                if (!keys.next()) error("Không lấy được mã phiếu điều chỉnh vừa tạo.")
                keys.getLong(1)
            }
        }
        connection.prepareStatement(
            """
            INSERT INTO transaction_details
                (transaction_id, product_id, batch_code, manufacture_date, expiry_date,
                 quantity, unit_price)
            VALUES (?, ?, ?, ?, ?, ?, 0)
            """.trimIndent()
        ).use { statement ->
            lines.forEach { line ->
                statement.setLong(1, transactionId)
                statement.setLong(2, line.productId)
                statement.setString(3, line.batchCode)
                statement.setString(4, line.manufactureDate)
                statement.setString(5, line.expiryDate)
                statement.setInt(6, kotlin.math.abs(line.actualQuantity - line.systemQuantity))
                statement.addBatch()
            }
            statement.executeBatch()
        }
        return transactionId
    }

    private fun addCandidate(
        connection: Connection,
        stocktakeId: Long,
        candidate: StocktakeCandidateResponse
    ): StocktakeItemResponse {
        val existing = connection.prepareStatement(
            """
            SELECT detail_id FROM transaction_details
            WHERE transaction_id = ? AND product_id = ? AND batch_code = ?
            """.trimIndent()
        ).use { statement ->
            statement.setLong(1, stocktakeId)
            statement.setLong(2, candidate.productId)
            statement.setString(3, candidate.batchCode)
            statement.executeQuery().use { result ->
                if (result.next()) result.getLong(1) else null
            }
        }
        val detailId = existing ?: connection.prepareStatement(
            """
            INSERT INTO transaction_details
                (transaction_id, product_id, batch_code, manufacture_date, expiry_date,
                 quantity, unit_price, system_quantity)
            VALUES (?, ?, ?, ?, ?, 1, 0, ?)
            """.trimIndent(),
            java.sql.Statement.RETURN_GENERATED_KEYS
        ).use { statement ->
            statement.setLong(1, stocktakeId)
            statement.setLong(2, candidate.productId)
            statement.setString(3, candidate.batchCode)
            statement.setString(4, candidate.manufactureDate)
            statement.setString(5, candidate.expiryDate)
            statement.setInt(6, candidate.systemQuantity)
            statement.executeUpdate()
            statement.generatedKeys.use { keys ->
                if (!keys.next()) error("Không lấy được mã dòng kiểm kê vừa tạo.")
                keys.getLong(1)
            }
        }
        return findItem(connection, stocktakeId, detailId)
            ?: throw ResourceNotFoundException("Dòng kiểm kê", detailId)
    }

    private fun findCandidate(
        connection: Connection,
        warehouseId: Long,
        productId: Long,
        batchCode: String
    ): StocktakeCandidateResponse? = connection.prepareStatement(
        """
        SELECT i.inventory_id, i.product_id, p.sku, p.barcode, p.product_name, p.unit,
               i.batch_code, i.manufacture_date, i.expiry_date,
               i.stock_quantity, i.reserved_quantity
        FROM inventory i INNER JOIN products p ON p.product_id = i.product_id
        WHERE i.warehouse_id = ? AND i.product_id = ? AND i.batch_code = ?
          AND p.is_active = TRUE
        FOR UPDATE
        """.trimIndent()
    ).use { statement ->
        statement.setLong(1, warehouseId)
        statement.setLong(2, productId)
        statement.setString(3, batchCode)
        statement.executeQuery().use { result -> if (result.next()) result.toCandidate() else null }
    }

    private fun findCandidatesForCode(
        connection: Connection,
        warehouseId: Long,
        code: String
    ): List<StocktakeCandidateResponse> = connection.prepareStatement(
        """
        SELECT i.inventory_id, i.product_id, p.sku, p.barcode, p.product_name, p.unit,
               i.batch_code, i.manufacture_date, i.expiry_date,
               i.stock_quantity, i.reserved_quantity
        FROM inventory i INNER JOIN products p ON p.product_id = i.product_id
        WHERE i.warehouse_id = ? AND p.is_active = TRUE AND (p.sku = ? OR p.barcode = ?)
        ORDER BY i.batch_code, i.inventory_id
        FOR UPDATE
        """.trimIndent()
    ).use { statement ->
        statement.setLong(1, warehouseId)
        statement.setString(2, code)
        statement.setString(3, code)
        statement.executeQuery().use { result -> buildList { while (result.next()) add(result.toCandidate()) } }
    }

    private fun findItem(
        connection: Connection,
        stocktakeId: Long,
        detailId: Long
    ): StocktakeItemResponse? = connection.prepareStatement(
        """
        SELECT d.detail_id, d.product_id, p.sku, p.barcode, p.product_name, p.unit,
               i.inventory_id, d.batch_code, d.manufacture_date, d.expiry_date,
               d.system_quantity, d.actual_quantity, d.difference_quantity, i.reserved_quantity
        FROM transaction_details d
        INNER JOIN products p ON p.product_id = d.product_id
        INNER JOIN transactions t ON t.transaction_id = d.transaction_id
        INNER JOIN inventory i ON i.warehouse_id = t.warehouse_id
            AND i.product_id = d.product_id AND i.batch_code = d.batch_code
        WHERE d.transaction_id = ? AND d.detail_id = ?
        """.trimIndent()
    ).use { statement ->
        statement.setLong(1, stocktakeId)
        statement.setLong(2, detailId)
        statement.executeQuery().use { result -> if (result.next()) result.toStocktakeItem() else null }
    }

    private fun getById(connection: Connection, stocktakeId: Long): StocktakeResponse? {
        val header = connection.prepareStatement(
            """
            SELECT t.transaction_id, t.warehouse_id, w.warehouse_name, t.status, t.note,
                   t.rejection_reason, t.user_id AS created_by_id, u.full_name AS created_by_name,
                   t.approved_by AS approved_by_id, au.full_name AS approved_by_name,
                   t.created_at, t.submitted_at, t.approved_at, t.completed_at
            FROM transactions t
            INNER JOIN warehouses w ON w.warehouse_id = t.warehouse_id
            INNER JOIN users u ON u.user_id = t.user_id
            LEFT JOIN users au ON au.user_id = t.approved_by
            WHERE t.transaction_id = ? AND t.transaction_type = 'STOCKTAKE'
            """.trimIndent()
        ).use { statement ->
            statement.setLong(1, stocktakeId)
            statement.executeQuery().use { result ->
                if (!result.next()) return null
                StocktakeHeaderResponse(
                    transactionId = result.getLong("transaction_id"),
                    warehouseId = result.getLong("warehouse_id"),
                    warehouseName = result.getString("warehouse_name"),
                    status = result.getString("status"),
                    note = result.getString("note"),
                    rejectionReason = result.getString("rejection_reason"),
                    createdById = result.getLong("created_by_id"),
                    createdByName = result.getString("created_by_name"),
                    approvedById = result.getLong("approved_by_id").let { if (result.wasNull()) null else it },
                    approvedByName = result.getString("approved_by_name"),
                    createdAt = result.getTimestamp("created_at")?.toLocalDateTime()?.format(dateTimeFormatter) ?: "",
                    submittedAt = result.getTimestamp("submitted_at").asDateTime(),
                    approvedAt = result.getTimestamp("approved_at").asDateTime(),
                    completedAt = result.getTimestamp("completed_at").asDateTime()
                )
            }
        }
        val details = connection.prepareStatement(
            """
            SELECT d.detail_id, d.product_id, p.sku, p.barcode, p.product_name, p.unit,
                   i.inventory_id, d.batch_code, d.manufacture_date, d.expiry_date,
                   d.system_quantity, d.actual_quantity, d.difference_quantity, i.reserved_quantity
            FROM transaction_details d
            INNER JOIN products p ON p.product_id = d.product_id
            LEFT JOIN inventory i ON i.warehouse_id = ? AND i.product_id = d.product_id
                AND i.batch_code = d.batch_code
            WHERE d.transaction_id = ?
            ORDER BY d.detail_id
            """.trimIndent()
        ).use { statement ->
            statement.setLong(1, header.warehouseId)
            statement.setLong(2, stocktakeId)
            statement.executeQuery().use { result ->
                buildList { while (result.next()) add(result.toStocktakeItem()) }
            }
        }
        return StocktakeResponse(
            transactionId = header.transactionId,
            warehouseId = header.warehouseId,
            warehouseName = header.warehouseName,
            status = header.status,
            note = header.note,
            rejectionReason = if (header.status == "REJECTED") header.rejectionReason else null,
            createdById = header.createdById,
            createdByName = header.createdByName,
            approvedById = header.approvedById,
            approvedByName = header.approvedByName,
            createdAt = header.createdAt,
            submittedAt = header.submittedAt,
            approvedAt = header.approvedAt,
            completedAt = header.completedAt,
            details = details,
            adjustmentTransactionIds = findAdjustmentIds(connection, stocktakeId)
        )
    }

    private fun findAdjustmentIds(connection: Connection, stocktakeId: Long): List<Long> =
        connection.prepareStatement(
            """
            SELECT transaction_id FROM transactions
            WHERE transaction_type = 'ADJUSTMENT' AND note = ?
            ORDER BY transaction_id
            """.trimIndent()
        ).use { statement ->
            statement.setString(1, StocktakeAdjustmentMarker.note(stocktakeId))
            statement.executeQuery().use { result -> buildList { while (result.next()) add(result.getLong(1)) } }
        }

    private fun requireStocktake(connection: Connection, stocktakeId: Long): StocktakeResponse =
        getById(connection, stocktakeId)
            ?: throw ResourceNotFoundException("Phiếu kiểm kê", stocktakeId)

    private fun lockHeaderForEdit(
        connection: Connection,
        stocktakeId: Long,
        userId: Long,
        isAdmin: Boolean
    ): LockedHeader {
        val header = lockHeader(connection, stocktakeId)
        if (header.status != "DRAFT") {
            throw ValidationException("Chỉ có thể sửa phiếu kiểm kê đang ở trạng thái DRAFT.")
        }
        if (!isAdmin && header.createdById != userId) {
            throw ForbiddenException("Nhân viên chỉ được sửa phiếu kiểm kê do mình lập.")
        }
        return header
    }

    private fun findHeaderForEdit(
        connection: Connection,
        stocktakeId: Long,
        userId: Long,
        isAdmin: Boolean
    ): LockedHeader {
        val header = connection.prepareStatement(
            """
            SELECT transaction_id, warehouse_id, user_id, status, transaction_type
            FROM transactions WHERE transaction_id = ?
            """.trimIndent()
        ).use { statement ->
            statement.setLong(1, stocktakeId)
            statement.executeQuery().use { result ->
                if (!result.next()) throw ResourceNotFoundException("Phiếu kiểm kê", stocktakeId)
                val type = result.getString("transaction_type")
                if (type != "STOCKTAKE") throw ResourceNotFoundException("Phiếu kiểm kê", stocktakeId)
                LockedHeader(
                    warehouseId = result.getLong("warehouse_id"),
                    createdById = result.getLong("user_id"),
                    status = result.getString("status")
                )
            }
        }
        if (header.status != "DRAFT") throw ValidationException("Chỉ có thể sửa phiếu kiểm kê đang ở trạng thái DRAFT.")
        if (!isAdmin && header.createdById != userId) {
            throw ForbiddenException("Nhân viên chỉ được sửa phiếu kiểm kê do mình lập.")
        }
        return header
    }

    private fun lockHeader(connection: Connection, stocktakeId: Long): LockedHeader =
        connection.prepareStatement(
            """
            SELECT warehouse_id, user_id, status, transaction_type
            FROM transactions WHERE transaction_id = ? FOR UPDATE
            """.trimIndent()
        ).use { statement ->
            statement.setLong(1, stocktakeId)
            statement.executeQuery().use { result ->
                if (!result.next() || result.getString("transaction_type") != "STOCKTAKE") {
                    throw ResourceNotFoundException("Phiếu kiểm kê", stocktakeId)
                }
                LockedHeader(
                    warehouseId = result.getLong("warehouse_id"),
                    createdById = result.getLong("user_id"),
                    status = result.getString("status")
                )
            }
        }

    private fun <T> inTransaction(block: (Connection) -> T): T {
        dataSource.connection.use { connection ->
            val originalAutoCommit = connection.autoCommit
            connection.autoCommit = false
            try {
                val result = block(connection)
                connection.commit()
                return result
            } catch (exception: Exception) {
                connection.rollback()
                throw exception
            } finally {
                connection.autoCommit = originalAutoCommit
            }
        }
    }

    private fun bind(statement: java.sql.PreparedStatement, parameters: List<Any>) {
        parameters.forEachIndexed { index, value ->
            when (value) {
                is Long -> statement.setLong(index + 1, value)
                is String -> statement.setString(index + 1, value)
                else -> error("Kiểu tham số không hỗ trợ: ${value::class.simpleName}")
            }
        }
    }

    private fun ResultSet.toCandidate() = StocktakeCandidateResponse(
        productId = getLong("product_id"),
        sku = getString("sku"),
        barcode = getString("barcode"),
        productName = getString("product_name"),
        unit = getString("unit"),
        inventoryId = getLong("inventory_id"),
        batchCode = getString("batch_code"),
        manufactureDate = getDate("manufacture_date")?.toLocalDate()?.toString(),
        expiryDate = getDate("expiry_date")?.toLocalDate()?.toString(),
        systemQuantity = getInt("stock_quantity"),
        reservedQuantity = getInt("reserved_quantity")
    )

    private fun ResultSet.toStocktakeItem() = StocktakeItemResponse(
        detailId = getLong("detail_id"),
        productId = getLong("product_id"),
        sku = getString("sku"),
        barcode = getString("barcode"),
        productName = getString("product_name"),
        unit = getString("unit"),
        inventoryId = getLong("inventory_id").let { if (wasNull()) null else it },
        batchCode = getString("batch_code"),
        manufactureDate = getDate("manufacture_date")?.toLocalDate()?.toString(),
        expiryDate = getDate("expiry_date")?.toLocalDate()?.toString(),
        systemQuantity = getInt("system_quantity"),
        actualQuantity = getInt("actual_quantity").let { if (wasNull()) null else it },
        differenceQuantity = getInt("difference_quantity").let { if (wasNull()) null else it },
        reservedQuantity = getInt("reserved_quantity")
    )

    private fun Timestamp?.asDateTime(): String? = this?.toLocalDateTime()?.format(dateTimeFormatter)

    private data class LockedHeader(
        val warehouseId: Long,
        val createdById: Long,
        val status: String
    )

    private data class StocktakeHeaderResponse(
        val transactionId: Long,
        val warehouseId: Long,
        val warehouseName: String,
        val status: String,
        val note: String?,
        val rejectionReason: String?,
        val createdById: Long,
        val createdByName: String,
        val approvedById: Long?,
        val approvedByName: String?,
        val createdAt: String,
        val submittedAt: String?,
        val approvedAt: String?,
        val completedAt: String?
    )

    private data class ApplyLine(
        val inventoryId: Long,
        val productId: Long,
        val batchCode: String,
        val manufactureDate: String?,
        val expiryDate: String?,
        val systemQuantity: Int,
        val actualQuantity: Int,
    )
}
