package com.sis.backend.controller

import com.sis.backend.dto.PageResult
import com.sis.backend.dto.TransactionDetailResponse
import com.sis.backend.dto.TransactionMovementResponse
import com.sis.backend.service.TransactionService
import java.time.LocalDate

/**
 * Controller xử lý các request liên quan đến transactions (UC37, UC38).
 * 
 * @property transactionService Service xử lý nghiệp vụ transactions.
 */
class TransactionController(
    private val transactionService: TransactionService
) {
    
    /**
     * Lấy lịch sử biến động với phân trang (UC37).
     * 
     * GET /api/transactions/movements?productId&warehouseId&type&status&userId&fromDate&toDate&sortBy&sortDir&page&size
     * 
     * @return Danh sách movements với phân trang.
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
    ): PageResult<TransactionMovementResponse> {
        return transactionService.getTransactionMovements(
            productId, warehouseId, type, status, userId, 
            fromDate, toDate, sortBy, sortDir, page, size
        )
    }
    
    /**
     * Lấy chi tiết giao dịch theo ID (UC38).
     * 
     * GET /api/transactions/{id}
     * 
     * @param transactionId ID giao dịch.
     * @return Chi tiết giao dịch.
     */
    suspend fun getTransactionDetail(transactionId: Long): TransactionDetailResponse {
        return transactionService.getTransactionDetail(transactionId)
    }

    /**
     * US-49 / UC49: Tạo phiếu xuất kho DRAFT.
     */
    suspend fun createExportDraft(
        userId: Long,
        request: com.sis.backend.dto.CreateExportTransactionRequest
    ) = transactionService.createExportDraft(userId, request)

    /**
     * US-53 / UC53: Cập nhật phiếu xuất kho DRAFT.
     */
    suspend fun updateExportDraft(
        transactionId: Long,
        userId: Long,
        request: com.sis.backend.dto.UpdateExportTransactionRequest
    ) = transactionService.updateExportDraft(transactionId, userId, request)

    /**
     * US-54 / UC54: Gửi duyệt phiếu xuất kho DRAFT và TĂNG reserved_quantity.
     */
    suspend fun submitExportForApproval(
        transactionId: Long,
        userId: Long
    ) = transactionService.submitExportForApproval(transactionId, userId)

    /**
     * US-55 / UC55: Phê duyệt phiếu xuất kho PENDING.
     */
    suspend fun approveExport(
        transactionId: Long,
        userId: Long
    ) = transactionService.approveExport(transactionId, userId)

    /**
     * US-55 / UC55: Từ chối phiếu xuất kho PENDING.
     */
    suspend fun rejectExport(
        transactionId: Long,
        userId: Long,
        rejectionReason: String
    ) = transactionService.rejectExport(transactionId, userId, rejectionReason)

    /**
     * US-56 / UC56: Xác nhận xuất kho COMPLETED.
     */
    suspend fun completeExport(
        transactionId: Long,
        userId: Long
    ) = transactionService.completeExport(transactionId, userId)

    /**
     * US-57 / UC57: Hủy phiếu xuất kho DRAFT hoặc PENDING.
     */
    suspend fun cancelExport(
        transactionId: Long,
        userId: Long,
        cancellationReason: String
    ) = transactionService.cancelExport(transactionId, userId, cancellationReason)
}
