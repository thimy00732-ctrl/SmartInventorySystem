package com.sis.android.data.model

import com.google.gson.annotations.SerializedName
import java.math.BigDecimal

data class FefoRecommendationItem(
    @SerializedName("inventoryId") val inventoryId: Long,
    @SerializedName("productId") val productId: Long,
    @SerializedName("warehouseId") val warehouseId: Long,
    @SerializedName("batchCode") val batchCode: String,
    @SerializedName("expiryDate") val expiryDate: String,
    @SerializedName("daysRemaining") val daysRemaining: Long,
    @SerializedName("availableQuantity") val availableQuantity: BigDecimal,
    @SerializedName("allocatedQuantity") val allocatedQuantity: BigDecimal
)

data class FefoRecommendationResponse(
    @SerializedName("warehouseId") val warehouseId: Long,
    @SerializedName("productId") val productId: Long,
    @SerializedName("requestedQuantity") val requestedQuantity: BigDecimal,
    @SerializedName("totalAllocatedQuantity") val totalAllocatedQuantity: BigDecimal,
    @SerializedName("shortageQuantity") val shortageQuantity: BigDecimal,
    @SerializedName("isFullyAllocated") val isFullyAllocated: Boolean,
    @SerializedName("allocations") val allocations: List<FefoRecommendationItem>,
    @SerializedName("message") val message: String
)
