package com.sis.backend.controller

import com.sis.backend.dto.AddStocktakeItemRequest
import com.sis.backend.dto.CreateStocktakeRequest
import com.sis.backend.dto.RecordStocktakeCountRequest
import com.sis.backend.dto.RejectStocktakeRequest
import com.sis.backend.service.StocktakeService

class StocktakeController(
    private val stocktakeService: StocktakeService
) {
    suspend fun create(request: CreateStocktakeRequest, userId: Long) =
        stocktakeService.create(request, userId)

    suspend fun listCandidates(stocktakeId: Long, userId: Long, isAdmin: Boolean) =
        stocktakeService.listCandidates(stocktakeId, userId, isAdmin)

    suspend fun addItem(
        stocktakeId: Long,
        request: AddStocktakeItemRequest,
        userId: Long,
        isAdmin: Boolean
    ) = stocktakeService.addItem(stocktakeId, request, userId, isAdmin)

    suspend fun scan(
        stocktakeId: Long,
        code: String,
        batchCode: String?,
        userId: Long,
        isAdmin: Boolean
    ) = stocktakeService.scan(stocktakeId, code, batchCode, userId, isAdmin)

    suspend fun recordCount(
        stocktakeId: Long,
        detailId: Long,
        request: RecordStocktakeCountRequest,
        userId: Long,
        isAdmin: Boolean
    ) = stocktakeService.recordCount(stocktakeId, detailId, request, userId, isAdmin)

    suspend fun submit(stocktakeId: Long, userId: Long, isAdmin: Boolean) =
        stocktakeService.submit(stocktakeId, userId, isAdmin)

    suspend fun approve(stocktakeId: Long, adminId: Long) =
        stocktakeService.approve(stocktakeId, adminId)

    suspend fun reject(stocktakeId: Long, adminId: Long, request: RejectStocktakeRequest) =
        stocktakeService.reject(stocktakeId, adminId, request)

    suspend fun apply(stocktakeId: Long, adminId: Long) =
        stocktakeService.apply(stocktakeId, adminId)

    suspend fun getById(stocktakeId: Long) = stocktakeService.getById(stocktakeId)

    suspend fun listHistory(
        warehouseId: Long?,
        status: String?,
        page: Int,
        size: Int
    ) = stocktakeService.listHistory(warehouseId, status, page, size)

}
