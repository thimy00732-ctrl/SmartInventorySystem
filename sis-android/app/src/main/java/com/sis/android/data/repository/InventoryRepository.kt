package com.sis.android.data.repository

import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import com.sis.android.data.model.*
import com.sis.android.data.remote.ApiService
import java.io.IOException
import java.math.BigDecimal
import retrofit2.HttpException

/**
 * Repository for Inventory Module (UC29-UC39)
 * Handles all API calls related to inventory management, alerts, thresholds, stock ledger, and valuation.
 */
class InventoryRepository(
    private val apiService: ApiService
) {
    
    // ==================== UC29-UC32: Inventory Management ====================
    
    /**
     * UC29: Get inventory list with filters and pagination
     */
    suspend fun getInventory(
        keyword: String? = null,
        warehouseId: Long? = null,
        categoryId: Long? = null,
        supplierId: Long? = null,
        batchCode: String? = null,
        manufactureDateFrom: String? = null,
        manufactureDateTo: String? = null,
        expiryDateFrom: String? = null,
        expiryDateTo: String? = null,
        stockStatus: String? = null,
        sortBy: String? = "product_name",
        sortDirection: String? = "ASC",
        page: Int = 1,
        size: Int = 10
    ): InventoryPageResponse =
        apiService.getInventory(
            keyword = keyword,
            warehouseId = warehouseId,
            categoryId = categoryId,
            supplierId = supplierId,
            batchCode = batchCode,
            manufactureDateFrom = manufactureDateFrom,
            manufactureDateTo = manufactureDateTo,
            expiryDateFrom = expiryDateFrom,
            expiryDateTo = expiryDateTo,
            stockStatus = stockStatus,
            sortBy = sortBy,
            sortDirection = sortDirection,
            page = page,
            size = size
        )
    
    /**
     * UC30: Get inventory detail by ID
     */
    suspend fun getInventoryDetail(inventoryId: Long): InventoryDetailResponse =
        apiService.getInventoryDetail(inventoryId)
    
    /**
     * UC30: Get inventory by product ID
     */
    suspend fun getInventoryByProduct(productId: Long): InventoryByProductResponse =
        apiService.getInventoryByProduct(productId)
    
    /**
     * UC31: Update reserved quantity
     */
    suspend fun updateReservedQuantity(
        inventoryId: Long,
        reservedQuantity: Int
    ): ReservedQuantityResponse =
        apiService.updateReservedQuantity(inventoryId, mapOf("reservedQuantity" to reservedQuantity))
    
    // ==================== UC34-UC35: Alerts ====================
    
    /**
     * UC34: Get low stock alerts
     */
    suspend fun getLowStockAlerts(
        categoryId: Long? = null,
        supplierId: Long? = null,
        keyword: String? = null
    ): List<LowStockAlert> =
        apiService.getLowStockAlerts(categoryId, supplierId, keyword)
    
    /**
     * UC35: Get over stock alerts
     */
    suspend fun getOverStockAlerts(
        categoryId: Long? = null,
        keyword: String? = null
    ): List<OverStockAlert> =
        apiService.getOverStockAlerts(categoryId, keyword)
    
    /**
     * UC34-UC35: Get alert summary
     */
    suspend fun getAlertSummary(
        categoryId: Long? = null,
        supplierId: Long? = null,
        keyword: String? = null
    ): AlertSummary =
        apiService.getAlertSummary(categoryId, supplierId, keyword)
    
    // ==================== UC33: Thresholds ====================
    
    /**
     * UC33: Get product thresholds
     */
    suspend fun getProductThresholds(
        warehouseId: Long? = null,
        categoryId: Long? = null,
        keyword: String? = null,
        page: Int = 1,
        size: Int = 10
    ): ThresholdPageResponse =
        apiService.getProductThresholds(warehouseId, categoryId, keyword, page, size)
    
    /**
     * UC33: Update product thresholds
     */
    suspend fun updateProductThresholds(
        productId: Long,
        minStock: Int,
        maxStock: Int
    ): UpdateThresholdResponse =
        apiService.updateProductThresholds(productId, UpdateThresholdRequest(minStock, maxStock))
    
    // ==================== UC36: Stock Ledger ====================
    
    /**
     * UC36: Get stock ledger
     */
    suspend fun getStockLedger(
        fromDate: String,
        toDate: String,
        warehouseId: Long? = null,
        categoryId: Long? = null,
        keyword: String? = null,
        page: Int = 1,
        size: Int = 10
    ): StockLedgerResponse? {
        return try {
            apiService.getStockLedger(
                fromDate = fromDate,
                toDate = toDate,
                warehouseId = warehouseId,
                categoryId = categoryId,
                keyword = keyword,
                page = page,
                size = size
            )
        } catch (e: Exception) {
            android.util.Log.e("InventoryRepo", "❌ Error getStockLedger: ${e.message}", e)
            null
        }
    }
    
    // ==================== UC39: Valuation ====================
    
    /**
     * UC39: Get inventory valuation
     */
    suspend fun getValuation(
        warehouseId: Long? = null,
        categoryId: Long? = null,
        keyword: String? = null,
        page: Int = 1,
        size: Int = 10
    ): ValuationResponse =
        apiService.getValuation(warehouseId, categoryId, keyword, page, size)

    suspend fun getValuationSummary(categoryId: Long? = null): ValuationSummary =
        apiService.getValuationSummary(categoryId = categoryId)

    suspend fun getTransactionMovements(
        productId: Long? = null,
        warehouseId: Long? = null,
        type: String? = null,
        status: String? = null,
        userId: Long? = null,
        fromDate: String? = null,
        toDate: String? = null,
        sortBy: String = "txTime",
        sortDir: String = "DESC",
        page: Int = 1,
        size: Int = 10
    ) = apiService.getTransactionMovements(
        productId, warehouseId, type, status, userId, fromDate, toDate, sortBy, sortDir, page, size
    )

    suspend fun getTransactionDetail(transactionId: Long) =
        apiService.getTransactionDetail(transactionId)

    suspend fun getImportTransactions(
        warehouseId: Long? = null, supplierId: Long? = null, productId: Long? = null,
        status: String? = null, userId: Long? = null, fromDate: String? = null,
        toDate: String? = null, page: Int = 1, size: Int = 10
    ) = apiService.getImportTransactions(warehouseId, supplierId, productId, status, userId, fromDate, toDate, page, size)

    suspend fun createTransaction(request: CreateTransactionRequest): TransactionDetail =
        apiService.createTransaction(request)

    suspend fun updateTransaction(transactionId: Long, request: UpdateTransactionRequest): TransactionDetail =
        apiService.updateTransaction(transactionId, request)

    suspend fun deleteTransaction(transactionId: Long): Boolean {
        val res = apiService.deleteTransaction(transactionId)
        return res.isSuccessful
    }

    suspend fun submitTransaction(transactionId: Long): TransactionDetail =
        apiService.submitTransaction(transactionId)

    suspend fun approveTransaction(transactionId: Long): TransactionDetail = try {
        apiService.approveTransaction(transactionId)
    } catch (e: HttpException) {
        val message = e.response()?.errorBody()?.string()?.let(::parseApiErrorMessage)
        if (message.isNullOrBlank()) throw e
        throw IOException(message, e)
    }

    suspend fun rejectTransaction(transactionId: Long, reason: String): TransactionDetail =
        apiService.rejectTransaction(transactionId, RejectionRequest(reason))

    suspend fun confirmTransaction(transactionId: Long): TransactionDetail =
        apiService.confirmTransaction(transactionId)

    suspend fun cancelTransaction(transactionId: Long): TransactionDetail =
        apiService.cancelTransaction(transactionId)

    suspend fun createExportTransaction(
        request: CreateExportTransactionRequest
    ): CreateExportTransactionResponse =
        try {
            apiService.createExportTransaction(request)
        } catch (e: HttpException) {
            val message = e.response()?.errorBody()?.string()?.let(::parseApiErrorMessage)
            if (message.isNullOrBlank()) throw e
            throw IOException(message, e)
        }

    suspend fun updateExportTransaction(
        transactionId: Long,
        request: CreateExportTransactionRequest
    ): CreateExportTransactionResponse =
        try {
            apiService.updateExportTransaction(transactionId, request)
        } catch (e: HttpException) {
            val message = e.response()?.errorBody()?.string()?.let(::parseApiErrorMessage)
            if (message.isNullOrBlank()) throw e
            throw IOException(message, e)
        }

    suspend fun submitExportTransaction(transactionId: Long) =
        apiService.submitExportTransaction(transactionId)

    suspend fun approveExportTransaction(transactionId: Long) =
        apiService.approveExportTransaction(transactionId)

    suspend fun rejectExportTransaction(transactionId: Long, reason: String) =
        apiService.rejectExportTransaction(
            transactionId,
            RejectExportTransactionRequest(reason)
        )

    suspend fun completeExportTransaction(transactionId: Long) =
        apiService.completeExportTransaction(transactionId)

    suspend fun cancelExportTransaction(transactionId: Long, reason: String) =
        apiService.cancelExportTransaction(
            transactionId,
            CancelExportTransactionRequest(reason)
        )

    suspend fun getFefoRecommendation(
        warehouseId: Long,
        productId: Long,
        requestedQuantity: BigDecimal
    ) = apiService.getFefoRecommendation(warehouseId, productId, requestedQuantity)

    suspend fun getExpiryAlerts(
        warehouseId: Long? = null,
        daysThreshold: Int = 30,
        categoryId: Long? = null,
        supplierId: Long? = null,
        keyword: String? = null,
        page: Int = 1,
        size: Int = 10
    ) = apiService.getExpiryAlerts(
        warehouseId, daysThreshold, categoryId, supplierId, keyword, page, size
    )

    suspend fun getWarehouses() = apiService.getWarehouses()
    
    /**
     * Get filter options for inventory screens
     */
    suspend fun getInventoryFilterOptions(): ProductFilterOptions? {
        return try {
            val response = apiService.getInventoryFilterOptions()
            if (response.isSuccessful) {
                response.body()
            } else {
                android.util.Log.e("InventoryRepo", "❌ Error getInventoryFilterOptions: ${response.code()}")
                null
            }
        } catch (e: Exception) {
            android.util.Log.e("InventoryRepo", "❌ Error getInventoryFilterOptions: ${e.message}", e)
            null
        }
    }

    private fun parseApiErrorMessage(body: String): String? = try {
        JsonParser.parseString(body)
            .takeIf { it.isJsonObject }
            ?.asJsonObject
            ?.let {
                it.asJsonObject.get("message")
                    ?: it.asJsonObject.get("error")
            }
            ?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }
            ?.asString
    } catch (_: JsonParseException) {
        null
    }
}
