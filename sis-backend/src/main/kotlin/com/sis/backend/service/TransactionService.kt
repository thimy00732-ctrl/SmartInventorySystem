package com.sis.backend.service

import com.sis.backend.dto.CreateTransactionRequest
import com.sis.backend.dto.RejectTransactionRequest
import com.sis.backend.dto.TransactionImportPage
import com.sis.backend.dto.PageResult
import com.sis.backend.dto.UpdateImportDraftRequest
import com.sis.backend.dto.TransactionDetailResponse
import com.sis.backend.dto.TransactionMovementResponse
import com.sis.backend.dto.TransactionPrintResponse
import com.sis.backend.dto.CreateExportTransactionRequest
import com.sis.backend.dto.UpdateExportTransactionRequest
import com.sis.backend.entity.TransactionSubtype
import com.sis.backend.exception.ForbiddenException
import com.sis.backend.exception.ProductInactiveException
import com.sis.backend.exception.ResourceNotFoundException
import com.sis.backend.exception.ValidationException
import com.sis.backend.repository.TransactionRepository
import com.sis.backend.repository.ProductRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeParseException

/**
 * Service xử lý nghiệp vụ transactions (UC37, UC38).
 * 
 * @property transactionRepository Repository transactions.
 */
class TransactionService(
    private val transactionRepository: TransactionRepository,
    private val productRepository: ProductRepository? = null
) {
    
    suspend fun createImportDraft(
        request: CreateTransactionRequest,
        userId: Long
    ): TransactionDetailResponse = withContext(Dispatchers.IO) {
        if (request.transactionType != "IMPORT") {
            throw ValidationException("Loại phiếu nhập phải là IMPORT.")
        }
        if (request.transactionSubtype != null && request.transactionSubtype != "PURCHASE") {
            throw ValidationException("Loại phiếu nhập phải là PURCHASE.")
        }
        if (request.warehouseId <= 0) {
            throw ValidationException("Vui lòng chọn kho nhập hợp lệ.")
        }
        if (userId <= 0) {
            throw ValidationException("Thông tin người lập phiếu không hợp lệ.")
        }
        validateImportDetails(request.details)
        validateActiveImportProducts(request.details)

        val transactionId = transactionRepository.createDraft(request, userId)
        transactionRepository.getTransactionDetail(transactionId)
            ?: throw ResourceNotFoundException("Phiếu nhập", transactionId)
    }

    suspend fun updateImportDraft(
        transactionId: Long, userId: Long, role: String, request: UpdateImportDraftRequest
    ): TransactionDetailResponse = withContext(Dispatchers.IO) {
        if (request.warehouseId <= 0) throw ValidationException("Vui lòng chọn kho nhập hợp lệ.")
        request.details?.let(::validateImportDetails)
        request.details?.let(::validateActiveImportProducts)
        transactionRepository.updateImportDraft(transactionId, userId, role == "ADMIN", request)
        transactionRepository.getTransactionDetail(transactionId)
            ?: throw ResourceNotFoundException("Phiếu nhập", transactionId)
    }

    suspend fun submitImportDraft(transactionId: Long, userId: Long, role: String): TransactionDetailResponse = withContext(Dispatchers.IO) {
        transactionRepository.submitImportDraft(transactionId, userId, role == "ADMIN")
        transactionRepository.getTransactionDetail(transactionId)
            ?: throw ResourceNotFoundException("Phiếu nhập", transactionId)
    }

    suspend fun approveImport(transactionId: Long, approverId: Long, role: String): TransactionDetailResponse = withContext(Dispatchers.IO) {
        if (role != "ADMIN") throw ForbiddenException("Chỉ ADMIN được phê duyệt phiếu nhập.")
        transactionRepository.approveImport(transactionId, approverId)
        transactionRepository.getTransactionDetail(transactionId)
            ?: throw ResourceNotFoundException("Phiếu nhập", transactionId)
    }

    suspend fun rejectImport(transactionId: Long, approverId: Long, role: String, request: RejectTransactionRequest): TransactionDetailResponse = withContext(Dispatchers.IO) {
        if (role != "ADMIN") throw ForbiddenException("Chỉ ADMIN được từ chối phiếu nhập.")
        val reason = request.rejectionReason.trim()
        if (reason.isEmpty()) throw ValidationException("Vui lòng nhập lý do từ chối.")
        transactionRepository.rejectImport(transactionId, approverId, reason)
        transactionRepository.getTransactionDetail(transactionId)
            ?: throw ResourceNotFoundException("Phiếu nhập", transactionId)
    }

    suspend fun confirmImport(transactionId: Long, role: String): TransactionDetailResponse = withContext(Dispatchers.IO) {
        if (role !in setOf("ADMIN", "WAREHOUSE_STAFF")) throw ForbiddenException()
        transactionRepository.confirmImport(transactionId)
        transactionRepository.getTransactionDetail(transactionId)
            ?: throw ResourceNotFoundException("Phiếu nhập", transactionId)
    }

    suspend fun cancelImport(transactionId: Long, userId: Long, role: String): TransactionDetailResponse = withContext(Dispatchers.IO) {
        transactionRepository.cancelImport(transactionId, userId, role == "ADMIN")
        transactionRepository.getTransactionDetail(transactionId)
            ?: throw ResourceNotFoundException("Phiếu nhập", transactionId)
    }

    suspend fun listImports(
        warehouseId: Long?, supplierId: Long?, productId: Long?, status: String?, userId: Long?,
        fromDate: LocalDate?, toDate: LocalDate?, page: Int, size: Int
    ): TransactionImportPage = withContext(Dispatchers.IO) {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw ValidationException("fromDate không được lớn hơn toDate.")
        }
        if (status != null && status !in validStatuses) throw ValidationException("Trạng thái phiếu không hợp lệ.")
        require(page >= 1) { "Số trang phải >= 1." }
        require(size in 1..100) { "Kích thước trang phải từ 1 đến 100." }
        val (items, total) = transactionRepository.listImports(
            warehouseId, supplierId, productId, status, userId, fromDate, toDate, page, size
        )
        TransactionImportPage(items, page, size, total, if (total == 0L) 0 else ((total - 1) / size + 1).toInt())
    }

    private fun validateImportDetails(details: List<com.sis.backend.dto.CreateTransactionDetailRequest>) {
        details.forEachIndexed { index, detail ->
            val line = index + 1
            if (detail.productId <= 0) {
                throw ValidationException("Sản phẩm ở dòng $line không hợp lệ.")
            }

            if (
                detail.quantity <= java.math.BigDecimal.ZERO ||
                detail.quantity.stripTrailingZeros().scale() > 0 ||
                detail.quantity > java.math.BigDecimal.valueOf(Int.MAX_VALUE.toLong())
            ) {
                throw ValidationException("Số lượng ở dòng $line phải là số nguyên từ 1 đến ${Int.MAX_VALUE}.")
            }
            if (detail.unitPrice != null && detail.unitPrice < java.math.BigDecimal.ZERO) {
                throw ValidationException("Đơn giá ở dòng $line không được âm.")
            }
            val manufactureDate = detail.manufactureDate?.let {
                try {
                    LocalDate.parse(it)
                } catch (e: DateTimeParseException) {
                    throw ValidationException("Ngày sản xuất ở dòng $line phải có định dạng yyyy-MM-dd.", e)
                }
            }

            val expiryDate = detail.expiryDate?.let {
                try {
                    LocalDate.parse(it)
                } catch (e: DateTimeParseException) {
                    throw ValidationException("Hạn sử dụng ở dòng $line phải có định dạng yyyy-MM-dd.", e)
                }
            }
            if (manufactureDate != null && expiryDate != null && manufactureDate.isAfter(expiryDate)) {
                throw ValidationException("Ngày sản xuất ở dòng $line không được sau hạn sử dụng.")
            }
        }
    }

    private fun validateActiveImportProducts(
        details: List<com.sis.backend.dto.CreateTransactionDetailRequest>
    ) {
        validateActiveProductIds(
            details.map { it.productId },
            "phiếu nhập"
        )
    }

    private fun validateActiveProductIds(
        productIds: List<Long>,
        context: String
    ) {
        val repository = productRepository ?: return
        productIds.forEach { productId ->
            val product = repository.findById(productId)
                ?: throw ValidationException("Sản phẩm ID $productId không tồn tại.")
            if (!product.isActive) {
                throw ProductInactiveException(productId, context)
            }
        }
    }

    private val validTransactionTypes = setOf(
        "IMPORT", "EXPORT", "TRANSFER", "STOCKTAKE", "ADJUSTMENT"
    )
    
    private val validStatuses = setOf(
        "DRAFT", "PENDING", "APPROVED", "COMPLETED", "REJECTED", "CANCELLED"
    )
    
    /**
     * Lấy lịch sử biến động với phân trang (UC37).
     * 
     * Validation:
     * - type phải thuộc 5 giá trị TransactionType
     * - status phải thuộc 6 giá trị TransactionStatus
     * - fromDate <= toDate nếu cả 2 có giá trị
     * 
     * @param productId Lọc theo sản phẩm.
     * @param warehouseId Lọc theo kho.
     * @param type Transaction type.
     * @param status Transaction status.
     * @param userId Lọc theo người tạo hoặc duyệt.
     * @param fromDate Ngày bắt đầu.
     * @param toDate Ngày kết thúc.
     * @param sortBy Cột sắp xếp.
     * @param sortDir Chiều sắp xếp.
     * @param page Trang hiện tại.
     * @param size Số dòng mỗi trang.
     * @return Danh sách movements với phân trang.
     * @throws ValidationException Nếu tham số không hợp lệ.
     */
    suspend fun getTransactionMovements(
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
    ): PageResult<TransactionMovementResponse> = withContext(Dispatchers.IO) {
        
        // Validation: type
        type?.let {
            if (it !in validTransactionTypes) {
                throw ValidationException(
                    "type phải là một trong: ${validTransactionTypes.joinToString(", ")}"
                )
            }
        }
        
        // Validation: status
        status?.let {
            if (it !in validStatuses) {
                throw ValidationException(
                    "status phải là một trong: ${validStatuses.joinToString(", ")}"
                )
            }
        }
        
        // Validation: fromDate <= toDate
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw ValidationException("fromDate không được lớn hơn toDate")
        }
        
        val (items, totalItems) = transactionRepository.getTransactionMovements(
            productId = productId,
            warehouseId = warehouseId,
            type = type,
            status = status,
            userId = userId,
            fromDate = fromDate,
            toDate = toDate,
            sortBy = sortBy,
            sortDir = sortDir,
            page = page,
            size = size
        )
        
        val totalPages = if (totalItems == 0L) {
            0
        } else {
            ((totalItems - 1) / size + 1).toInt()
        }
        
        PageResult(
            items = items,
            page = page,
            size = size,
            totalItems = totalItems,
            totalPages = totalPages
        )
    }
    
    /**
     * Lấy chi tiết giao dịch theo ID (UC38).
     * 
     * @param transactionId ID giao dịch.
     * @return Chi tiết giao dịch.
     * @throws ResourceNotFoundException Nếu không tồn tại.
     */
    suspend fun getTransactionDetail(transactionId: Long): TransactionDetailResponse = withContext(Dispatchers.IO) {
        transactionRepository.getTransactionDetail(transactionId)
            ?: throw ResourceNotFoundException("Transaction", transactionId)
    }

    suspend fun getPrintData(transactionId: Long): TransactionPrintResponse = withContext(Dispatchers.IO) {
        val detail = transactionRepository.getTransactionDetail(transactionId)
            ?: throw ResourceNotFoundException("Phiếu giao dịch", transactionId)
        if (detail.transactionType !in setOf("IMPORT", "EXPORT", "STOCKTAKE")) {
            throw ValidationException("Chỉ hỗ trợ in phiếu nhập, xuất và kiểm kê.")
        }
        TransactionPrintResponse(
            transactionId = detail.transactionId,
            transactionType = detail.transactionType,
            transactionSubtype = detail.transactionSubtype,
            status = detail.status,
            note = detail.note,
            createdAt = detail.createdAt,
            submittedAt = detail.submittedAt,
            approvedAt = detail.approvedAt,
            completedAt = detail.completedAt,
            warehouseId = detail.warehouseId,
            warehouseName = detail.warehouseName,
            supplierId = detail.supplierId,
            supplierName = detail.supplierName,
            createdById = detail.createdById,
            createdByName = detail.createdByName,
            approvedById = detail.approvedById,
            approvedByName = detail.approvedByName,
            details = if (detail.transactionType == "STOCKTAKE") {
                detail.details.map { it.copy(quantity = null, unitPrice = null, lineValue = null) }
            } else {
                detail.details
            }
        )
    }

    /**
     * US-49 & US-50 / UC49, UC50: Tạo phiếu xuất kho ở trạng thái DRAFT.
     */
    suspend fun createExportDraft(
        userId: Long,
        request: CreateExportTransactionRequest
    ) = withContext(Dispatchers.IO) {
        if (request.warehouseId <= 0) {
            throw ValidationException("warehouseId phải lớn hơn 0")
        }

        val subtype = TransactionSubtype.fromCode(request.subtype)
            ?: throw ValidationException(
                "subtype phải là một trong: ${TransactionSubtype.values().joinToString(", ") { it.code }}"
            )
        val normalizedSubtype = subtype.code

        if (normalizedSubtype == "INTERNAL") {
            if (request.targetWarehouseId == null || request.targetWarehouseId <= 0) {
                throw ValidationException("Xuất kho chuyển nội bộ (INTERNAL) yêu cầu chọn Kho đích hợp lệ (targetWarehouseId)")
            }
            if (request.targetWarehouseId == request.warehouseId) {
                throw ValidationException("Kho đích không được trùng với Kho xuất nguồn")
            }
        }

        if (normalizedSubtype == "DISPOSAL" && request.note.isNullOrBlank()) {
            throw ValidationException("Xuất hủy / thanh lý (DISPOSAL) yêu cầu nhập ghi chú nguyên nhân")
        }

        if (request.items.isEmpty()) {
            throw ValidationException("Danh sách sản phẩm xuất kho không được rỗng")
        }
        validateActiveProductIds(request.items.map { it.productId }, "phiếu xuất")

        val seenProductBatches = mutableSetOf<Pair<Long, String>>()
        for (item in request.items) {
            if (item.productId <= 0) {
                throw ValidationException("productId phải lớn hơn 0")
            }
            if (item.quantity <= java.math.BigDecimal.ZERO) {
                throw ValidationException("Số lượng xuất phải lớn hơn 0")
            }
            if (
                item.quantity.stripTrailingZeros().scale() > 0 ||
                item.quantity > java.math.BigDecimal.valueOf(Int.MAX_VALUE.toLong())
            ) {
                throw ValidationException("Số lượng xuất phải là số nguyên không vượt quá ${Int.MAX_VALUE}")
            }
            if (item.unitPrice < java.math.BigDecimal.ZERO) {
                throw ValidationException("Đơn giá xuất không được âm")
            }

            val key = Pair(item.productId, item.batchCode.trim().uppercase())
            if (key in seenProductBatches) {
                throw ValidationException("Sản phẩm ID ${item.productId} với mã lô '${item.batchCode}' bị trùng lặp trong phiếu xuất kho")
            }
            seenProductBatches.add(key)

            // US-52 / UC52: Kiểm tra số lượng tồn kho khả dụng
            val availableQty = transactionRepository.getAvailableQuantity(
                warehouseId = request.warehouseId,
                productId = item.productId,
                batchCode = item.batchCode
            )
            if (item.quantity > availableQty) {
                val batchInfo = if (item.batchCode.isNotBlank()) " (Lô '${item.batchCode}')" else ""
                throw ValidationException(
                    "Sản phẩm ID ${item.productId}$batchInfo chỉ còn ${availableQty.toPlainString()} khả dụng trong kho, không đủ xuất ${item.quantity.toPlainString()}"
                )
            }

            // US-78 / UC78: Cảnh báo và chặn xuất hàng hết hạn sử dụng (trừ loại DISPOSAL)
            if (normalizedSubtype != "DISPOSAL" && item.batchCode.isNotBlank()) {
                val expiryDate = transactionRepository.getBatchExpiryDate(
                    warehouseId = request.warehouseId,
                    productId = item.productId,
                    batchCode = item.batchCode
                )
                if (expiryDate != null && expiryDate.isBefore(java.time.LocalDate.now())) {
                    throw ValidationException(
                        "Lô '${item.batchCode}' của sản phẩm ID ${item.productId} đã hết hạn sử dụng vào ngày $expiryDate. Không được phép xuất kho (trừ loại xuất hủy DISPOSAL)"
                    )
                }
            }
        }

        transactionRepository.createExportDraftTransaction(
            userId,
            request.copy(subtype = normalizedSubtype)
        )
    }

    /**
     * US-53 / UC53: Cập nhật phiếu xuất kho khi phiếu ở trạng thái DRAFT.
     */
    suspend fun updateExportDraft(
        transactionId: Long,
        userId: Long,
        request: UpdateExportTransactionRequest
    ) = withContext(Dispatchers.IO) {
        val existing = transactionRepository.getTransactionDetail(transactionId)
            ?: throw ResourceNotFoundException("Transaction", transactionId)

        if (existing.status != "DRAFT") {
            throw ValidationException("Chỉ cho phép cập nhật phiếu ở trạng thái DRAFT. Trạng thái hiện tại: ${existing.status}")
        }

        if (request.warehouseId <= 0) {
            throw ValidationException("warehouseId phải lớn hơn 0")
        }

        val subtype = TransactionSubtype.fromCode(request.subtype)
            ?: throw ValidationException(
                "subtype phải là một trong: ${TransactionSubtype.values().joinToString(", ") { it.code }}"
            )
        val normalizedSubtype = subtype.code

        if (normalizedSubtype == "INTERNAL") {
            if (request.targetWarehouseId == null || request.targetWarehouseId <= 0) {
                throw ValidationException("Xuất kho chuyển nội bộ (INTERNAL) yêu cầu chọn Kho đích hợp lệ (targetWarehouseId)")
            }
            if (request.targetWarehouseId == request.warehouseId) {
                throw ValidationException("Kho đích không được trùng với Kho xuất nguồn")
            }
        }

        if (normalizedSubtype == "DISPOSAL" && request.note.isNullOrBlank()) {
            throw ValidationException("Xuất hủy / thanh lý (DISPOSAL) yêu cầu nhập ghi chú nguyên nhân")
        }

        if (request.items.isEmpty()) {
            throw ValidationException("Danh sách sản phẩm xuất kho không được rỗng")
        }
        validateActiveProductIds(request.items.map { it.productId }, "phiếu xuất")

        val seenProductBatches = mutableSetOf<Pair<Long, String>>()
        for (item in request.items) {
            if (item.productId <= 0) {
                throw ValidationException("productId phải lớn hơn 0")
            }
            if (item.quantity <= java.math.BigDecimal.ZERO) {
                throw ValidationException("Số lượng xuất phải lớn hơn 0")
            }
            if (
                item.quantity.stripTrailingZeros().scale() > 0 ||
                item.quantity > java.math.BigDecimal.valueOf(Int.MAX_VALUE.toLong())
            ) {
                throw ValidationException("Số lượng xuất phải là số nguyên không vượt quá ${Int.MAX_VALUE}")
            }
            if (item.unitPrice < java.math.BigDecimal.ZERO) {
                throw ValidationException("Đơn giá xuất không được âm")
            }

            val key = Pair(item.productId, item.batchCode.trim().uppercase())
            if (key in seenProductBatches) {
                throw ValidationException("Sản phẩm ID ${item.productId} với mã lô '${item.batchCode}' bị trùng lặp trong phiếu xuất kho")
            }
            seenProductBatches.add(key)

            // US-52 / UC52: Kiểm tra số lượng tồn kho khả dụng
            val availableQty = transactionRepository.getAvailableQuantity(
                warehouseId = request.warehouseId,
                productId = item.productId,
                batchCode = item.batchCode
            )
            if (item.quantity > availableQty) {
                val batchInfo = if (item.batchCode.isNotBlank()) " (Lô '${item.batchCode}')" else ""
                throw ValidationException(
                    "Sản phẩm ID ${item.productId}$batchInfo chỉ còn ${availableQty.toPlainString()} khả dụng trong kho, không đủ xuất ${item.quantity.toPlainString()}"
                )
            }

            // US-78 / UC78: Cảnh báo và chặn xuất hàng hết hạn sử dụng (trừ loại DISPOSAL)
            if (normalizedSubtype != "DISPOSAL" && item.batchCode.isNotBlank()) {
                val expiryDate = transactionRepository.getBatchExpiryDate(
                    warehouseId = request.warehouseId,
                    productId = item.productId,
                    batchCode = item.batchCode
                )
                if (expiryDate != null && expiryDate.isBefore(java.time.LocalDate.now())) {
                    throw ValidationException(
                        "Lô '${item.batchCode}' của sản phẩm ID ${item.productId} đã hết hạn sử dụng vào ngày $expiryDate. Không được phép xuất kho (trừ loại xuất hủy DISPOSAL)"
                    )
                }
            }
        }

        transactionRepository.updateExportDraftTransaction(
            transactionId,
            userId,
            request.copy(subtype = normalizedSubtype)
        )
    }

    /**
     * US-54 / UC54: Gửi duyệt phiếu xuất kho DRAFT và TĂNG reserved_quantity trong inventory.
     */
    suspend fun submitExportForApproval(
        transactionId: Long,
        userId: Long
    ): com.sis.backend.dto.SubmitExportTransactionResponse = withContext(Dispatchers.IO) {
        val existing = transactionRepository.getTransactionDetail(transactionId)
            ?: throw ResourceNotFoundException("Transaction", transactionId)

        if (existing.status != "DRAFT") {
            throw ValidationException("Chỉ cho phép gửi duyệt phiếu ở trạng thái DRAFT. Trạng thái hiện tại: ${existing.status}")
        }

        // Re-verify available quantity for all details
        for (item in existing.details) {
            val qty = item.quantity ?: java.math.BigDecimal.ZERO
            val availableQty = transactionRepository.getAvailableQuantity(
                warehouseId = existing.warehouseId,
                productId = item.productId,
                batchCode = item.batchCode ?: ""
            )
            if (qty > availableQty) {
                val batchInfo = if (!item.batchCode.isNullOrBlank()) " (Lô '${item.batchCode}')" else ""
                throw ValidationException(
                    "Sản phẩm ${item.productName}$batchInfo chỉ còn ${availableQty.toPlainString()} khả dụng trong kho, không đủ gửi duyệt số lượng xuất ${qty.toPlainString()}"
                )
            }
        }

        transactionRepository.submitExportTransactionForApproval(transactionId, userId)
    }

    /**
     * US-55 / UC55: Phê duyệt phiếu xuất kho PENDING.
     */
    suspend fun approveExport(
        transactionId: Long,
        userId: Long
    ): com.sis.backend.dto.ApproveExportTransactionResponse = withContext(Dispatchers.IO) {
        val existing = transactionRepository.getTransactionDetail(transactionId)
            ?: throw ResourceNotFoundException("Transaction", transactionId)

        if (existing.status != "PENDING") {
            throw ValidationException("Chỉ cho phép phê duyệt phiếu ở trạng thái PENDING. Trạng thái hiện tại: ${existing.status}")
        }

        transactionRepository.approveExportTransaction(transactionId, userId)
    }

    /**
     * US-55 / UC55: Từ chối phiếu xuất kho PENDING.
     */
    suspend fun rejectExport(
        transactionId: Long,
        userId: Long,
        rejectionReason: String
    ): com.sis.backend.dto.RejectExportTransactionResponse = withContext(Dispatchers.IO) {
        if (rejectionReason.isBlank()) {
            throw ValidationException("Lý do từ chối không được để trống")
        }

        val existing = transactionRepository.getTransactionDetail(transactionId)
            ?: throw ResourceNotFoundException("Transaction", transactionId)

        if (existing.status != "PENDING") {
            throw ValidationException("Chỉ cho phép từ chối phiếu ở trạng thái PENDING. Trạng thái hiện tại: ${existing.status}")
        }

        transactionRepository.rejectExportTransaction(transactionId, userId, rejectionReason)
    }

    /**
     * US-56 / UC56: Xác nhận xuất kho hoàn tất COMPLETED.
     */
    suspend fun completeExport(
        transactionId: Long,
        userId: Long
    ): com.sis.backend.dto.CompleteExportTransactionResponse = withContext(Dispatchers.IO) {
        val existing = transactionRepository.getTransactionDetail(transactionId)
            ?: throw ResourceNotFoundException("Transaction", transactionId)

        val validStatus = setOf("APPROVED", "PENDING", "DRAFT")
        if (existing.status !in validStatus) {
            throw ValidationException("Không thể hoàn tất phiếu xuất ở trạng thái ${existing.status}")
        }

        transactionRepository.completeExportTransaction(transactionId, userId)
    }

    /**
     * US-57 / UC57: Hủy phiếu xuất kho DRAFT hoặc PENDING và giải phóng reserved_quantity (nếu PENDING).
     */
    suspend fun cancelExport(
        transactionId: Long,
        userId: Long,
        cancellationReason: String
    ): com.sis.backend.dto.CancelExportTransactionResponse = withContext(Dispatchers.IO) {
        if (cancellationReason.isBlank()) {
            throw ValidationException("Lý do hủy phiếu không được để trống")
        }

        val existing = transactionRepository.getTransactionDetail(transactionId)
            ?: throw ResourceNotFoundException("Transaction", transactionId)

        val validStatus = setOf("DRAFT", "PENDING")
        if (existing.status !in validStatus) {
            throw ValidationException("Chỉ cho phép hủy phiếu ở trạng thái DRAFT hoặc PENDING. Trạng thái hiện tại: ${existing.status}")
        }

        transactionRepository.cancelExportTransaction(transactionId, userId, cancellationReason)
    }
}
