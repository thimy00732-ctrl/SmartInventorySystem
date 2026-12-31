package com.sis.android.data.model

import com.google.gson.annotations.SerializedName

data class StocktakePageResponse(
    @SerializedName("items") val items: List<Stocktake>,
    @SerializedName("page") val page: Int,
    @SerializedName("size") val size: Int,
    @SerializedName("totalItems") val totalItems: Long,
    @SerializedName("totalPages") val totalPages: Int
)

data class Stocktake(
    @SerializedName("transactionId") val transactionId: Long,
    @SerializedName("warehouseId") val warehouseId: Long,
    @SerializedName("warehouseName") val warehouseName: String,
    @SerializedName("status") val status: String,
    @SerializedName("note") val note: String?,
    @SerializedName("rejectionReason") val rejectionReason: String?,
    @SerializedName("createdById") val createdById: Long,
    @SerializedName("createdByName") val createdByName: String,
    @SerializedName("approvedById") val approvedById: Long?,
    @SerializedName("approvedByName") val approvedByName: String?,
    @SerializedName("createdAt") val createdAt: String,
    @SerializedName("submittedAt") val submittedAt: String?,
    @SerializedName("approvedAt") val approvedAt: String?,
    @SerializedName("completedAt") val completedAt: String?,
    @SerializedName("details") val details: List<StocktakeItem>,
    @SerializedName("adjustmentTransactionIds") val adjustmentTransactionIds: List<Long>
)

data class StocktakeItem(
    @SerializedName("detailId") val detailId: Long,
    @SerializedName("productId") val productId: Long,
    @SerializedName("sku") val sku: String,
    @SerializedName("barcode") val barcode: String?,
    @SerializedName("productName") val productName: String,
    @SerializedName("unit") val unit: String,
    @SerializedName("inventoryId") val inventoryId: Long?,
    @SerializedName("batchCode") val batchCode: String?,
    @SerializedName("manufactureDate") val manufactureDate: String?,
    @SerializedName("expiryDate") val expiryDate: String?,
    @SerializedName("systemQuantity") val systemQuantity: Int,
    @SerializedName("actualQuantity") val actualQuantity: Int?,
    @SerializedName("differenceQuantity") val differenceQuantity: Int?,
    @SerializedName("reservedQuantity") val reservedQuantity: Int
) {
    val displayBatch: String
        get() = batchCode?.takeIf(String::isNotBlank) ?: "Không theo lô"
}

data class StocktakeCandidate(
    @SerializedName("productId") val productId: Long,
    @SerializedName("sku") val sku: String,
    @SerializedName("barcode") val barcode: String?,
    @SerializedName("productName") val productName: String,
    @SerializedName("unit") val unit: String,
    @SerializedName("inventoryId") val inventoryId: Long,
    @SerializedName("batchCode") val batchCode: String?,
    @SerializedName("manufactureDate") val manufactureDate: String?,
    @SerializedName("expiryDate") val expiryDate: String?,
    @SerializedName("systemQuantity") val systemQuantity: Int,
    @SerializedName("reservedQuantity") val reservedQuantity: Int
) {
    val displayBatch: String
        get() = batchCode?.takeIf(String::isNotBlank) ?: "Không theo lô"
}

data class CreateStocktakeRequest(
    @SerializedName("warehouseId") val warehouseId: Long,
    @SerializedName("note") val note: String? = null
)

data class AddStocktakeItemRequest(
    @SerializedName("productId") val productId: Long,
    @SerializedName("batchCode") val batchCode: String = ""
)

data class ScanStocktakeRequest(
    @SerializedName("code") val code: String,
    @SerializedName("batchCode") val batchCode: String? = null
)

data class RecordStocktakeCountRequest(
    @SerializedName("actualQuantity") val actualQuantity: Int
)

data class RejectStocktakeRequest(
    @SerializedName("rejectionReason") val rejectionReason: String
)

data class StocktakeScanResponse(
    @SerializedName("addedItem") val addedItem: StocktakeItem? = null,
    @SerializedName("candidates") val candidates: List<StocktakeCandidate> = emptyList()
)

data class StocktakeActionResponse(
    @SerializedName("transactionId") val transactionId: Long,
    @SerializedName("status") val status: String,
    @SerializedName("approvedById") val approvedById: Long? = null,
    @SerializedName("approvedByName") val approvedByName: String? = null,
    @SerializedName("approvedAt") val approvedAt: String? = null,
    @SerializedName("adjustmentTransactionIds") val adjustmentTransactionIds: List<Long> = emptyList()
)

data class TransactionPrintData(
    @SerializedName("transactionId") val transactionId: Long,
    @SerializedName("transactionType") val transactionType: String,
    @SerializedName("transactionSubtype") val transactionSubtype: String?,
    @SerializedName("status") val status: String,
    @SerializedName("note") val note: String?,
    @SerializedName("createdAt") val createdAt: String,
    @SerializedName("submittedAt") val submittedAt: String?,
    @SerializedName("approvedAt") val approvedAt: String?,
    @SerializedName("completedAt") val completedAt: String?,
    @SerializedName("warehouseId") val warehouseId: Long,
    @SerializedName("warehouseName") val warehouseName: String,
    @SerializedName("supplierId") val supplierId: Long?,
    @SerializedName("supplierName") val supplierName: String?,
    @SerializedName("createdById") val createdById: Long?,
    @SerializedName("createdByName") val createdByName: String?,
    @SerializedName("approvedById") val approvedById: Long?,
    @SerializedName("approvedByName") val approvedByName: String?,
    @SerializedName("details") val details: List<TransactionDetailItem>
)
