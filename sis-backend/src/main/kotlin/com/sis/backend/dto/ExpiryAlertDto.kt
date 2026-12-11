package com.sis.backend.dto

import com.sis.backend.serializer.BigDecimalSerializer
import kotlinx.serialization.Serializable
import java.math.BigDecimal

@Serializable
data class InventoryExpiryAlertItem(
    val inventoryId: Long,
    val productId: Long,
    val sku: String,
    val productName: String,
    val categoryName: String?,
    val warehouseId: Long,
    val warehouseName: String,
    val batchCode: String,
    val expiryDate: String,
    val daysRemaining: Long,
    val alertLevel: String,
    @Serializable(with = BigDecimalSerializer::class)
    val stockQuantity: BigDecimal,
    val unit: String
)

@Serializable
data class InventoryExpiryAlertPageResponse(
    val items: List<InventoryExpiryAlertItem>,
    val page: Int,
    val size: Int,
    val totalItems: Long,
    val totalPages: Int,
    val criticalCount: Int,
    val warningCount: Int,
    val infoCount: Int
)
