package com.sis.backend.service

import com.sis.backend.dto.AddStocktakeItemRequest
import com.sis.backend.dto.CreateStocktakeRequest
import com.sis.backend.dto.PageResult
import com.sis.backend.dto.RecordStocktakeCountRequest
import com.sis.backend.dto.RejectStocktakeRequest
import com.sis.backend.dto.StocktakeActionResponse
import com.sis.backend.dto.StocktakeResponse
import com.sis.backend.dto.StocktakeScanResponse
import com.sis.backend.exception.ResourceNotFoundException
import com.sis.backend.exception.ValidationException
import com.sis.backend.repository.StocktakeRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class StocktakeService(
    private val stocktakeRepository: StocktakeRepository
) {
    suspend fun create(request: CreateStocktakeRequest, userId: Long): StocktakeResponse =
        withContext(Dispatchers.IO) {
            val id = stocktakeRepository.create(request.warehouseId, userId, request.note)
            stocktakeRepository.getById(id)
                ?: throw ResourceNotFoundException("Phiếu kiểm kê", id)
        }

    suspend fun listCandidates(
        stocktakeId: Long,
        userId: Long,
        isAdmin: Boolean
    ) = withContext(Dispatchers.IO) {
        stocktakeRepository.listCandidates(stocktakeId, userId, isAdmin)
    }

    suspend fun addItem(
        stocktakeId: Long,
        request: AddStocktakeItemRequest,
        userId: Long,
        isAdmin: Boolean
    ) = withContext(Dispatchers.IO) {
        stocktakeRepository.addItem(stocktakeId, request, userId, isAdmin)
    }

    suspend fun scan(
        stocktakeId: Long,
        code: String,
        batchCode: String?,
        userId: Long,
        isAdmin: Boolean
    ): StocktakeScanResponse = withContext(Dispatchers.IO) {
        stocktakeRepository.scan(stocktakeId, code, batchCode, userId, isAdmin)
    }

    suspend fun recordCount(
        stocktakeId: Long,
        detailId: Long,
        request: RecordStocktakeCountRequest,
        userId: Long,
        isAdmin: Boolean
    ) = withContext(Dispatchers.IO) {
        stocktakeRepository.recordCount(
            stocktakeId,
            detailId,
            request.actualQuantity,
            userId,
            isAdmin
        )
    }

    suspend fun submit(
        stocktakeId: Long,
        userId: Long,
        isAdmin: Boolean
    ): StocktakeActionResponse = withContext(Dispatchers.IO) {
        val result = stocktakeRepository.submit(stocktakeId, userId, isAdmin)
        StocktakeActionResponse(result.transactionId, result.status)
    }

    suspend fun approve(stocktakeId: Long, adminId: Long): StocktakeActionResponse =
        withContext(Dispatchers.IO) {
            val result = stocktakeRepository.approve(stocktakeId, adminId)
            StocktakeActionResponse(
                transactionId = result.transactionId,
                status = result.status,
                approvedById = result.approvedById,
                approvedByName = result.approvedByName,
                approvedAt = result.approvedAt
            )
        }

    suspend fun reject(
        stocktakeId: Long,
        adminId: Long,
        request: RejectStocktakeRequest
    ): StocktakeActionResponse = withContext(Dispatchers.IO) {
        val result = stocktakeRepository.reject(stocktakeId, adminId, request.rejectionReason)
        StocktakeActionResponse(result.transactionId, result.status)
    }

    suspend fun apply(stocktakeId: Long, adminId: Long): StocktakeActionResponse =
        withContext(Dispatchers.IO) {
            val (result, adjustmentIds) = stocktakeRepository.apply(stocktakeId, adminId)
            StocktakeActionResponse(
                transactionId = result.transactionId,
                status = result.status,
                adjustmentTransactionIds = adjustmentIds
            )
        }

    suspend fun getById(stocktakeId: Long): StocktakeResponse = withContext(Dispatchers.IO) {
        stocktakeRepository.getById(stocktakeId)
            ?: throw ResourceNotFoundException("Phiếu kiểm kê", stocktakeId)
    }

    suspend fun listHistory(
        warehouseId: Long?,
        status: String?,
        page: Int,
        size: Int
    ): PageResult<StocktakeResponse> = withContext(Dispatchers.IO) {
        status?.let {
            if (it !in VALID_STATUSES) {
                throw ValidationException("status phải thuộc: ${VALID_STATUSES.joinToString(", ")}.")
            }
        }
        stocktakeRepository.listHistory(warehouseId, status, page, size)
    }

    companion object {
        private val VALID_STATUSES = setOf(
            "DRAFT", "PENDING", "APPROVED", "REJECTED", "COMPLETED", "CANCELLED"
        )
    }
}
