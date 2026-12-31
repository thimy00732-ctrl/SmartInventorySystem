package com.sis.android.data.repository

import com.sis.android.data.model.AddStocktakeItemRequest
import com.sis.android.data.model.CreateStocktakeRequest
import com.sis.android.data.model.RecordStocktakeCountRequest
import com.sis.android.data.model.RejectStocktakeRequest
import com.sis.android.data.model.ScanStocktakeRequest
import com.sis.android.data.model.Stocktake
import com.sis.android.data.model.StocktakeActionResponse
import com.sis.android.data.model.StocktakeCandidate
import com.sis.android.data.model.StocktakeItem
import com.sis.android.data.model.StocktakePageResponse
import com.sis.android.data.model.StocktakeScanResponse
import com.sis.android.data.model.WarehouseOption
import com.sis.android.data.remote.ApiService
import retrofit2.HttpException

class StocktakeRepository(
    private val apiService: ApiService
) {
    suspend fun getWarehouses(): List<WarehouseOption> {
        val response = apiService.getInventoryFilterOptions()
        if (!response.isSuccessful) throw HttpException(response)
        return response.body()?.warehouses
            ?: throw IllegalStateException("Backend không trả danh sách kho.")
    }

    suspend fun getStocktakes(
        warehouseId: Long? = null,
        status: String? = null,
        page: Int = 1,
        size: Int = 10
    ): StocktakePageResponse = apiService.getStocktakes(warehouseId, status, page, size)

    suspend fun createStocktake(warehouseId: Long, note: String?): Stocktake =
        apiService.createStocktake(CreateStocktakeRequest(warehouseId, note))

    suspend fun getStocktake(stocktakeId: Long): Stocktake =
        apiService.getStocktake(stocktakeId)

    suspend fun getCandidates(stocktakeId: Long): List<StocktakeCandidate> =
        apiService.getStocktakeCandidates(stocktakeId)

    suspend fun addItem(
        stocktakeId: Long,
        productId: Long,
        batchCode: String
    ): StocktakeItem = apiService.addStocktakeItem(
        stocktakeId,
        AddStocktakeItemRequest(productId, batchCode)
    )

    suspend fun scan(
        stocktakeId: Long,
        code: String,
        batchCode: String? = null
    ): StocktakeScanResponse = apiService.scanStocktake(
        stocktakeId,
        ScanStocktakeRequest(code, batchCode)
    )

    suspend fun recordCount(
        stocktakeId: Long,
        detailId: Long,
        actualQuantity: Int
    ): StocktakeItem = apiService.recordStocktakeCount(
        stocktakeId,
        detailId,
        RecordStocktakeCountRequest(actualQuantity)
    )

    suspend fun submit(stocktakeId: Long): StocktakeActionResponse =
        apiService.submitStocktake(stocktakeId)

    suspend fun approve(stocktakeId: Long): StocktakeActionResponse =
        apiService.approveStocktake(stocktakeId)

    suspend fun reject(
        stocktakeId: Long,
        reason: String
    ): StocktakeActionResponse = apiService.rejectStocktake(
        stocktakeId,
        RejectStocktakeRequest(reason)
    )

    suspend fun apply(stocktakeId: Long): StocktakeActionResponse =
        apiService.applyStocktake(stocktakeId)
}
