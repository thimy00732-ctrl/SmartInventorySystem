package com.sis.android.data.model

import com.google.gson.annotations.SerializedName
import java.math.BigDecimal

data class CreateTransactionRequest(
    @SerializedName("transactionType") val transactionType: String, // "INBOUND"
    @SerializedName("transactionSubtype") val transactionSubtype: String?, // "PURCHASE"
    @SerializedName("warehouseId") val warehouseId: Long,
    @SerializedName("targetWarehouseId") val targetWarehouseId: Long? = null,
    @SerializedName("supplierId") val supplierId: Long? = null,
    @SerializedName("note") val note: String? = null,
    @SerializedName("details") val details: List<CreateTransactionDetailItem> = emptyList()
)

data class CreateTransactionDetailItem(
    @SerializedName("productId") val productId: Long,
    @SerializedName("batchCode") val batchCode: String? = null, // US-73
    @SerializedName("manufactureDate") val manufactureDate: String? = null, // US-74 ("yyyy-MM-dd")
    @SerializedName("expiryDate") val expiryDate: String? = null, // US-75 ("yyyy-MM-dd")
    @SerializedName("quantity") val quantity: BigDecimal,
    @SerializedName("unitPrice") val unitPrice: BigDecimal? = null,
    @SerializedName("note") val note: String? = null
)

data class UpdateTransactionRequest(
    @SerializedName("warehouseId") val warehouseId: Long? = null,
    @SerializedName("targetWarehouseId") val targetWarehouseId: Long? = null,
    @SerializedName("supplierId") val supplierId: Long? = null,
    @SerializedName("note") val note: String? = null,
    @SerializedName("details") val details: List<CreateTransactionDetailItem>? = null
)

data class RejectionRequest(
    @SerializedName("rejectionReason") val rejectionReason: String
)
