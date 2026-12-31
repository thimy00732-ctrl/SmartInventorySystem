package com.sis.backend.controller

import com.sis.backend.dto.CreateTransactionRequest
import com.sis.backend.dto.PageResult
import com.sis.backend.dto.RejectTransactionRequest
import com.sis.backend.dto.UpdateImportDraftRequest
import com.sis.backend.dto.TransactionDetailResponse
import com.sis.backend.dto.TransactionMovementResponse
import com.sis.backend.dto.TransactionImportPage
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

    suspend fun createImportDraft(request: CreateTransactionRequest, userId: Long): TransactionDetailResponse =
        transactionService.createImportDraft(request, userId)

    suspend fun updateImportDraft(id: Long, userId: Long, role: String, request: UpdateImportDraftRequest): TransactionDetailResponse =
        transactionService.updateImportDraft(id, userId, role, request)

    suspend fun submitImportDraft(id: Long, userId: Long, role: String): TransactionDetailResponse =
        transactionService.submitImportDraft(id, userId, role)

    suspend fun approveImport(id: Long, userId: Long, role: String): TransactionDetailResponse =
        transactionService.approveImport(id, userId, role)

    suspend fun rejectImport(id: Long, userId: Long, role: String, request: RejectTransactionRequest): TransactionDetailResponse =
        transactionService.rejectImport(id, userId, role, request)

    suspend fun confirmImport(id: Long, role: String): TransactionDetailResponse =
        transactionService.confirmImport(id, role)

    suspend fun cancelImport(id: Long, userId: Long, role: String): TransactionDetailResponse =
        transactionService.cancelImport(id, userId, role)

    suspend fun listImports(
        warehouseId: Long?, supplierId: Long?, productId: Long?, status: String?, userId: Long?,
        fromDate: LocalDate?, toDate: LocalDate?, page: Int, size: Int
    ): TransactionImportPage = transactionService.listImports(
        warehouseId, supplierId, productId, status, userId, fromDate, toDate, page, size
    )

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

    suspend fun getPrintData(transactionId: Long) =
        transactionService.getPrintData(transactionId)

    suspend fun createExportDraft(
        userId: Long,
        request: com.sis.backend.dto.CreateExportTransactionRequest
    ) = transactionService.createExportDraft(userId, request)

    suspend fun updateExportDraft(
        transactionId: Long,
        userId: Long,
        request: com.sis.backend.dto.UpdateExportTransactionRequest
    ) = transactionService.updateExportDraft(transactionId, userId, request)

    suspend fun submitExportForApproval(transactionId: Long, userId: Long) =
        transactionService.submitExportForApproval(transactionId, userId)

    suspend fun approveExport(transactionId: Long, userId: Long) =
        transactionService.approveExport(transactionId, userId)

    suspend fun rejectExport(transactionId: Long, userId: Long, rejectionReason: String) =
        transactionService.rejectExport(transactionId, userId, rejectionReason)

    suspend fun completeExport(transactionId: Long, userId: Long) =
        transactionService.completeExport(transactionId, userId)

    suspend fun cancelExport(transactionId: Long, userId: Long, cancellationReason: String) =
        transactionService.cancelExport(transactionId, userId, cancellationReason)
}
