package com.sis.android.data.repository

import com.sis.android.data.model.*
import com.sis.android.data.remote.ApiService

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

    // ==================== US-49, US-53: Create/Update Export Transaction ====================

    suspend fun createExportTransaction(
        request: com.sis.android.data.model.CreateExportTransactionRequest
    ): com.sis.android.data.model.CreateExportTransactionResponse =
        apiService.createExportTransaction(request)

    suspend fun updateExportTransaction(
        transactionId: Long,
        request: com.sis.android.data.model.CreateExportTransactionRequest
    ): com.sis.android.data.model.CreateExportTransactionResponse =
        apiService.updateExportTransaction(transactionId, request)

    suspend fun submitExportTransaction(
        transactionId: Long
    ): com.sis.android.data.model.SubmitExportTransactionResponse =
        apiService.submitExportTransaction(transactionId)

    suspend fun approveExportTransaction(
        transactionId: Long
    ): com.sis.android.data.model.ApproveExportTransactionResponse =
        apiService.approveExportTransaction(transactionId)

    suspend fun rejectExportTransaction(
        transactionId: Long,
        rejectionReason: String
    ): com.sis.android.data.model.RejectExportTransactionResponse =
        apiService.rejectExportTransaction(
            transactionId,
            com.sis.android.data.model.RejectExportTransactionRequest(rejectionReason)
        )

    suspend fun completeExportTransaction(
        transactionId: Long
    ): com.sis.android.data.model.CompleteExportTransactionResponse =
        apiService.completeExportTransaction(transactionId)

    suspend fun cancelExportTransaction(
        transactionId: Long,
        cancellationReason: String
    ): com.sis.android.data.model.CancelExportTransactionResponse =
        apiService.cancelExportTransaction(
            transactionId,
            com.sis.android.data.model.CancelExportTransactionRequest(cancellationReason)
        )

    // ==================== US-77: Expiry Alerts & US-80 FEFO ====================

    suspend fun getFefoRecommendation(
        warehouseId: Long,
        productId: Long,
        requestedQuantity: java.math.BigDecimal
    ): com.sis.android.data.model.FefoRecommendationResponse =
        apiService.getFefoRecommendation(warehouseId, productId, requestedQuantity)

    suspend fun getExpiryAlerts(
        warehouseId: Long? = null,
        daysThreshold: Int = 30,
        categoryId: Long? = null,
        supplierId: Long? = null,
        keyword: String? = null,
        page: Int = 1,
        size: Int = 10
    ): com.sis.android.data.model.InventoryExpiryAlertPageResponse =
        apiService.getExpiryAlerts(warehouseId, daysThreshold, categoryId, supplierId, keyword, page, size)

    suspend fun getWarehouses(): List<com.sis.android.data.model.WarehouseOption> =
        apiService.getWarehouses()
    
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
}
