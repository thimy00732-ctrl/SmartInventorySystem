package com.sis.android.data.model

import com.google.gson.annotations.SerializedName
import java.math.BigDecimal

data class InventoryExpiryAlertItem(
    @SerializedName("inventoryId") val inventoryId: Long,
    @SerializedName("productId") val productId: Long,
    @SerializedName("sku") val sku: String,
    @SerializedName("productName") val productName: String,
    @SerializedName("categoryName") val categoryName: String?,
    @SerializedName("warehouseId") val warehouseId: Long,
    @SerializedName("warehouseName") val warehouseName: String,
    @SerializedName("batchCode") val batchCode: String,
    @SerializedName("expiryDate") val expiryDate: String,
    @SerializedName("daysRemaining") val daysRemaining: Long,
    @SerializedName("alertLevel") val alertLevel: String,
    @SerializedName("stockQuantity") val stockQuantity: BigDecimal,
    @SerializedName("unit") val unit: String
)

data class InventoryExpiryAlertPageResponse(
    @SerializedName("items") val items: List<InventoryExpiryAlertItem>,
    @SerializedName("page") val page: Int,
    @SerializedName("size") val size: Int,
    @SerializedName("totalItems") val totalItems: Long,
    @SerializedName("totalPages") val totalPages: Int,
    @SerializedName("criticalCount") val criticalCount: Int,
    @SerializedName("warningCount") val warningCount: Int,
    @SerializedName("infoCount") val infoCount: Int
)
