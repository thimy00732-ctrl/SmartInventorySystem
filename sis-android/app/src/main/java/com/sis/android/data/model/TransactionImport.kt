package com.sis.android.data.model

import com.google.gson.annotations.SerializedName
import java.math.BigDecimal

data class TransactionImportPage(
	@SerializedName("items") val items: List<TransactionImportItem>,
	@SerializedName("page") val page: Int,
	@SerializedName("size") val size: Int,
	@SerializedName("totalElements") val totalElements: Long,
	@SerializedName("totalPages") val totalPages: Int
)

data class TransactionImportItem(
	@SerializedName("transactionId") val transactionId: Long,
	@SerializedName("transactionType") val transactionType: String,
	@SerializedName("transactionSubtype") val transactionSubtype: String?,
	@SerializedName("status") val status: String,
	@SerializedName("createdAt") val createdAt: String,
	@SerializedName("submittedAt") val submittedAt: String?,
	@SerializedName("approvedAt") val approvedAt: String?,
	@SerializedName("completedAt") val completedAt: String?,
	@SerializedName("warehouseId") val warehouseId: Long,
	@SerializedName("warehouseName") val warehouseName: String,
	@SerializedName("supplierId") val supplierId: Long?,
	@SerializedName("supplierName") val supplierName: String?,
	@SerializedName("createdById") val createdById: Long,
	@SerializedName("createdByName") val createdByName: String,
	@SerializedName("note") val note: String?,
	@SerializedName("detailCount") val detailCount: Int,
	@SerializedName("totalQuantity") val totalQuantity: BigDecimal,
	@SerializedName("products") val products: String?
)
