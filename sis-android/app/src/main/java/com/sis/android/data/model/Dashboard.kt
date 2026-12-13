package com.sis.android.data.model

import com.google.gson.annotations.SerializedName
import java.math.BigDecimal

data class DashboardResponse(
    @SerializedName("updatedAt") val updatedAt: String,
    @SerializedName("filters") val filters: DashboardFilters,
    @SerializedName("kpis") val kpis: DashboardKpis,
    @SerializedName("productStatistics") val productStatistics: DashboardProductStatistics,
    @SerializedName("transactionStatistics") val transactionStatistics: DashboardTransactionStatistics,
    @SerializedName("inventoryValue") val inventoryValue: DashboardInventoryValue? = null,
    @SerializedName("movementSeries") val movementSeries: List<DashboardMovementPoint>,
    @SerializedName("warehouseMovementSeries") val warehouseMovementSeries: List<DashboardWarehouseMovement>,
    @SerializedName("topMovingProducts") val topMovingProducts: List<DashboardTopMovingProduct>,
    @SerializedName("lowStockProducts") val lowStockProducts: List<DashboardLowStockProduct>,
    @SerializedName("overStockProducts") val overStockProducts: List<DashboardOverStockProduct>,
    @SerializedName("expiringLots") val expiringLots: List<DashboardExpiringLot>
)

data class DashboardFilters(
    @SerializedName("warehouses") val warehouses: List<DashboardWarehouseOption>,
    @SerializedName("categories") val categories: List<DashboardCategoryOption>
)

data class DashboardWarehouseOption(
    @SerializedName("warehouseId") val warehouseId: Long,
    @SerializedName("warehouseName") val warehouseName: String
)

data class DashboardCategoryOption(
    @SerializedName("categoryId") val categoryId: Long,
    @SerializedName("categoryName") val categoryName: String
)

data class DashboardKpis(
    @SerializedName("activeProductCount") val activeProductCount: Int,
    @SerializedName("lowStockCount") val lowStockCount: Int,
    @SerializedName("overStockCount") val overStockCount: Int,
    @SerializedName("expiringLotCount") val expiringLotCount: Int,
    @SerializedName("expiringProductQuantity") val expiringProductQuantity: Int,
    @SerializedName("expiredLotCount") val expiredLotCount: Int,
    @SerializedName("expiredProductQuantity") val expiredProductQuantity: Int,
    @SerializedName("nearExpiryDays") val nearExpiryDays: Int
)

data class DashboardProductStatistics(
    @SerializedName("activeProductCount") val activeProductCount: Int,
    @SerializedName("inventoryProductCount") val inventoryProductCount: Int
)

data class DashboardTransactionStatistics(
    @SerializedName("importSlipCount") val importSlipCount: Int,
    @SerializedName("importQuantity") val importQuantity: Int,
    @SerializedName("exportSlipCount") val exportSlipCount: Int,
    @SerializedName("exportQuantity") val exportQuantity: Int
)

data class DashboardInventoryValue(
    @SerializedName("totalValue") val totalValue: BigDecimal,
    @SerializedName("totalQuantity") val totalQuantity: Int,
    @SerializedName("productCount") val productCount: Int
)

data class DashboardMovementPoint(
    @SerializedName("date") val date: String,
    @SerializedName("importQuantity") val importQuantity: Int,
    @SerializedName("exportQuantity") val exportQuantity: Int
)

data class DashboardWarehouseMovement(
    @SerializedName("warehouseId") val warehouseId: Long,
    @SerializedName("warehouseName") val warehouseName: String,
    @SerializedName("importQuantity") val importQuantity: Int,
    @SerializedName("exportQuantity") val exportQuantity: Int
)

data class DashboardTopMovingProduct(
    @SerializedName("productId") val productId: Long,
    @SerializedName("sku") val sku: String,
    @SerializedName("productName") val productName: String,
    @SerializedName("importQuantity") val importQuantity: Int,
    @SerializedName("exportQuantity") val exportQuantity: Int,
    @SerializedName("totalQuantity") val totalQuantity: Int
)

data class DashboardLowStockProduct(
    @SerializedName("productId") val productId: Long,
    @SerializedName("sku") val sku: String,
    @SerializedName("productName") val productName: String,
    @SerializedName("warehouseId") val warehouseId: Long,
    @SerializedName("warehouseName") val warehouseName: String,
    @SerializedName("stockQuantity") val stockQuantity: Int,
    @SerializedName("availableQuantity") val availableQuantity: Int,
    @SerializedName("minStock") val minStock: Int,
    @SerializedName("shortageQuantity") val shortageQuantity: Int
)

data class DashboardOverStockProduct(
    @SerializedName("productId") val productId: Long,
    @SerializedName("sku") val sku: String,
    @SerializedName("productName") val productName: String,
    @SerializedName("warehouseId") val warehouseId: Long,
    @SerializedName("warehouseName") val warehouseName: String,
    @SerializedName("stockQuantity") val stockQuantity: Int,
    @SerializedName("maxStock") val maxStock: Int,
    @SerializedName("excessQuantity") val excessQuantity: Int,
    @SerializedName("stockValue") val stockValue: BigDecimal? = null
)

data class DashboardExpiringLot(
    @SerializedName("inventoryId") val inventoryId: Long,
    @SerializedName("batchCode") val batchCode: String,
    @SerializedName("noBatch") val noBatch: Boolean,
    @SerializedName("productId") val productId: Long,
    @SerializedName("sku") val sku: String,
    @SerializedName("productName") val productName: String,
    @SerializedName("warehouseId") val warehouseId: Long,
    @SerializedName("warehouseName") val warehouseName: String,
    @SerializedName("manufactureDate") val manufactureDate: String?,
    @SerializedName("expiryDate") val expiryDate: String,
    @SerializedName("daysUntilExpiry") val daysUntilExpiry: Long,
    @SerializedName("stockQuantity") val stockQuantity: Int,
    @SerializedName("availableQuantity") val availableQuantity: Int,
    @SerializedName("status") val status: String
)
