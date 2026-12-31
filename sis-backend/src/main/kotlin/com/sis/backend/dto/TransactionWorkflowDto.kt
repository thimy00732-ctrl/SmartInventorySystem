package com.sis.backend.dto

import com.sis.backend.serializer.BigDecimalSerializer
import com.sis.backend.serializer.RequestBigDecimalSerializer
import kotlinx.serialization.Serializable
import java.math.BigDecimal

@Serializable
data class UpdateImportDraftRequest(
	val warehouseId: Long,
	val supplierId: Long? = null,
	val note: String? = null,
	val details: List<CreateTransactionDetailRequest>? = null
)

@Serializable
data class RejectTransactionRequest(val rejectionReason: String)

@Serializable
data class TransactionImportListItem(
	val transactionId: Long,
	val transactionType: String,
	val transactionSubtype: String?,
	val status: String,
	val createdAt: String,
	val submittedAt: String?,
	val approvedAt: String?,
	val completedAt: String?,
	val warehouseId: Long,
	val warehouseName: String,
	val supplierId: Long?,
	val supplierName: String?,
	val createdById: Long,
	val createdByName: String,
	val note: String?,
	val detailCount: Int,
	@Serializable(with = BigDecimalSerializer::class)
	val totalQuantity: BigDecimal,
	val products: String?
)

@Serializable
data class TransactionImportPage(
	val items: List<TransactionImportListItem>,
	val page: Int,
	val size: Int,
	val totalElements: Long,
	val totalPages: Int
)
