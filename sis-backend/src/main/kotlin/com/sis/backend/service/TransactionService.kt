package com.sis.backend.service

import com.sis.backend.dto.CreateTransactionRequest
import com.sis.backend.dto.RejectTransactionRequest
import com.sis.backend.dto.TransactionImportPage
import com.sis.backend.dto.PageResult
import com.sis.backend.dto.UpdateImportDraftRequest
import com.sis.backend.dto.TransactionDetailResponse
import com.sis.backend.dto.TransactionMovementResponse
import com.sis.backend.dto.TransactionPrintResponse
import com.sis.backend.exception.ForbiddenException
import com.sis.backend.exception.ResourceNotFoundException
import com.sis.backend.exception.ValidationException
import com.sis.backend.repository.TransactionRepository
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
    private val transactionRepository: TransactionRepository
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

        val transactionId = transactionRepository.createDraft(request, userId)
        transactionRepository.getTransactionDetail(transactionId)
            ?: throw ResourceNotFoundException("Phiếu nhập", transactionId)
    }

    suspend fun updateImportDraft(
        transactionId: Long, userId: Long, role: String, request: UpdateImportDraftRequest
    ): TransactionDetailResponse = withContext(Dispatchers.IO) {
        if (request.warehouseId <= 0) throw ValidationException("Vui lòng chọn kho nhập hợp lệ.")
        request.details?.let(::validateImportDetails)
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
}
