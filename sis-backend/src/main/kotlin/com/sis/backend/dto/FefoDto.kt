package com.sis.backend.dto

import com.sis.backend.serializer.BigDecimalSerializer
import kotlinx.serialization.Serializable
import java.math.BigDecimal

@Serializable
data class FefoRecommendationItem(
    val inventoryId: Long,
    val productId: Long,
    val warehouseId: Long,
    val batchCode: String,
    val expiryDate: String,
    val daysRemaining: Long,
    @Serializable(with = BigDecimalSerializer::class)
    val availableQuantity: BigDecimal,
    @Serializable(with = BigDecimalSerializer::class)
    val allocatedQuantity: BigDecimal
)

@Serializable
data class FefoRecommendationResponse(
    val warehouseId: Long,
    val productId: Long,
    @Serializable(with = BigDecimalSerializer::class)
    val requestedQuantity: BigDecimal,
    @Serializable(with = BigDecimalSerializer::class)
    val totalAllocatedQuantity: BigDecimal,
    @Serializable(with = BigDecimalSerializer::class)
    val shortageQuantity: BigDecimal,
    val isFullyAllocated: Boolean,
    val allocations: List<FefoRecommendationItem>,
    val message: String
)
