package com.sis.backend.dto

import com.sis.backend.serializer.BigDecimalSerializer
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.Serializable
import java.math.BigDecimal

@Serializable
data class DashboardResponse(
    val updatedAt: String,
    val filters: DashboardFiltersResponse,
    val kpis: DashboardKpisResponse,
    val productStatistics: DashboardProductStatisticsResponse,
    val transactionStatistics: DashboardTransactionStatisticsResponse,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val inventoryValue: DashboardInventoryValueResponse? = null,
    val movementSeries: List<DashboardMovementPointResponse>,
    val warehouseMovementSeries: List<DashboardWarehouseMovementResponse>,
    val topMovingProducts: List<DashboardTopMovingProductResponse>,
    val lowStockProducts: List<DashboardLowStockResponse>,
    val overStockProducts: List<DashboardOverStockResponse>,
    val expiringLots: List<DashboardExpiringLotResponse>
)

@Serializable
data class DashboardFiltersResponse(
    val warehouses: List<DashboardWarehouseOptionResponse>,
    val categories: List<DashboardCategoryOptionResponse>
)

@Serializable
data class DashboardWarehouseOptionResponse(
    val warehouseId: Long,
    val warehouseName: String
)

@Serializable
data class DashboardCategoryOptionResponse(
    val categoryId: Long,
    val categoryName: String
)

@Serializable
data class DashboardKpisResponse(
    val activeProductCount: Int,
    val inventoryProductCount: Int,
    val lowStockCount: Int,
    val overStockCount: Int,
    val expiringLotCount: Int,
    val expiringProductQuantity: Int,
    val expiredLotCount: Int,
    val expiredProductQuantity: Int,
    val nearExpiryDays: Int
)

@Serializable
data class DashboardProductStatisticsResponse(
    val activeProductCount: Int,
    val inventoryProductCount: Int
)

@Serializable
data class DashboardTransactionStatisticsResponse(
    val importSlipCount: Int,
    val importQuantity: Int,
    val exportSlipCount: Int,
    val exportQuantity: Int
)

@Serializable
data class DashboardInventoryValueResponse(
    @Serializable(with = BigDecimalSerializer::class)
    val totalValue: BigDecimal,
    val totalQuantity: Int,
    val productCount: Int
)

@Serializable
data class DashboardMovementPointResponse(
    val date: String,
    val importQuantity: Int,
    val exportQuantity: Int
)

@Serializable
data class DashboardWarehouseMovementResponse(
    val warehouseId: Long,
    val warehouseName: String,
    val importQuantity: Int,
    val exportQuantity: Int
)

@Serializable
data class DashboardTopMovingProductResponse(
    val productId: Long,
    val sku: String,
    val productName: String,
    val importQuantity: Int,
    val exportQuantity: Int,
    val totalQuantity: Int
)

@Serializable
data class DashboardLowStockResponse(
    val productId: Long,
    val sku: String,
    val productName: String,
    val warehouseId: Long,
    val warehouseName: String,
    val stockQuantity: Int,
    val availableQuantity: Int,
    val minStock: Int,
    val shortageQuantity: Int
)

@Serializable
data class DashboardOverStockResponse(
    val productId: Long,
    val sku: String,
    val productName: String,
    val warehouseId: Long,
    val warehouseName: String,
    val stockQuantity: Int,
    val maxStock: Int,
    val excessQuantity: Int,
    @Serializable(with = BigDecimalSerializer::class)
    val stockValue: BigDecimal?
)

@Serializable
data class DashboardExpiringLotResponse(
    val inventoryId: Long,
    val batchCode: String,
    val noBatch: Boolean,
    val productId: Long,
    val sku: String,
    val productName: String,
    val warehouseId: Long,
    val warehouseName: String,
    val manufactureDate: String?,
    val expiryDate: String,
    val daysUntilExpiry: Long,
    val stockQuantity: Int,
    val availableQuantity: Int,
    val status: String
)
