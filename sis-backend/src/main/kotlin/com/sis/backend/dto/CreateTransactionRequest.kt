package com.sis.backend.dto

import com.sis.backend.serializer.RequestBigDecimalSerializer
import kotlinx.serialization.Serializable
import java.math.BigDecimal

@Serializable
data class CreateTransactionRequest(
	val transactionType: String,
	val transactionSubtype: String? = null,
	val warehouseId: Long,
	val targetWarehouseId: Long? = null,
	val supplierId: Long? = null,
	val note: String? = null,
	val details: List<CreateTransactionDetailRequest> = emptyList()
)

@Serializable
data class CreateTransactionDetailRequest(
	val productId: Long,
	val batchCode: String? = null,
	val manufactureDate: String? = null,
	val expiryDate: String? = null,
	@Serializable(with = RequestBigDecimalSerializer::class)
	val quantity: BigDecimal,
	@Serializable(with = RequestBigDecimalSerializer::class)
	val unitPrice: BigDecimal? = null,
	val note: String? = null
)
