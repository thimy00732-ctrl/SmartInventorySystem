package com.sis.backend.dto

import kotlinx.serialization.Serializable

@Serializable
data class CreateStocktakeRequest(
    val warehouseId: Long,
    val note: String? = null
)

@Serializable
data class AddStocktakeItemRequest(
    val productId: Long,
    val batchCode: String = ""
)

@Serializable
data class ScanStocktakeRequest(
    val code: String,
    val batchCode: String? = null
)

@Serializable
data class RecordStocktakeCountRequest(
    val actualQuantity: Int
)

@Serializable
data class RejectStocktakeRequest(
    val rejectionReason: String
)

@Serializable
data class StocktakeCandidateResponse(
    val productId: Long,
    val sku: String,
    val barcode: String?,
    val productName: String,
    val unit: String,
    val inventoryId: Long,
    val batchCode: String,
    val manufactureDate: String?,
    val expiryDate: String?,
    val systemQuantity: Int,
    val reservedQuantity: Int
)

@Serializable
data class StocktakeItemResponse(
    val detailId: Long,
    val productId: Long,
    val sku: String,
    val barcode: String?,
    val productName: String,
    val unit: String,
    val inventoryId: Long?,
    val batchCode: String,
    val manufactureDate: String?,
    val expiryDate: String?,
    val systemQuantity: Int,
    val actualQuantity: Int?,
    val differenceQuantity: Int?,
    val reservedQuantity: Int
)

@Serializable
data class StocktakeResponse(
    val transactionId: Long,
    val warehouseId: Long,
    val warehouseName: String,
    val status: String,
    val note: String?,
    val rejectionReason: String?,
    val createdById: Long,
    val createdByName: String,
    val approvedById: Long?,
    val approvedByName: String?,
    val createdAt: String,
    val submittedAt: String?,
    val approvedAt: String?,
    val completedAt: String?,
    val details: List<StocktakeItemResponse>,
    val adjustmentTransactionIds: List<Long>
)

@Serializable
data class StocktakeScanResponse(
    val addedItem: StocktakeItemResponse? = null,
    val candidates: List<StocktakeCandidateResponse> = emptyList()
)

@Serializable
data class StocktakeActionResponse(
    val transactionId: Long,
    val status: String,
    val approvedById: Long? = null,
    val approvedByName: String? = null,
    val approvedAt: String? = null,
    val adjustmentTransactionIds: List<Long> = emptyList()
)

@Serializable
data class TransactionPrintResponse(
    val transactionId: Long,
    val transactionType: String,
    val transactionSubtype: String?,
    val status: String,
    val note: String?,
    val createdAt: String,
    val submittedAt: String?,
    val approvedAt: String?,
    val completedAt: String?,
    val warehouseId: Long,
    val warehouseName: String,
    val supplierId: Long?,
    val supplierName: String?,
    val createdById: Long?,
    val createdByName: String?,
    val approvedById: Long?,
    val approvedByName: String?,
    val details: List<TransactionDetailItemResponse>
)
