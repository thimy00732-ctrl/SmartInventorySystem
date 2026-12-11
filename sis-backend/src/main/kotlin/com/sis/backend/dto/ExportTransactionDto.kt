package com.sis.backend.dto

import com.sis.backend.serializer.BigDecimalSerializer
import kotlinx.serialization.Serializable
import java.math.BigDecimal

@Serializable
data class ExportTransactionItemRequest(
    val productId: Long,
    val batchCode: String = "",
    @Serializable(with = BigDecimalSerializer::class)
    val quantity: BigDecimal,
    @Serializable(with = BigDecimalSerializer::class)
    val unitPrice: BigDecimal = BigDecimal.ZERO,
    val note: String? = null
)

@Serializable
data class CreateExportTransactionRequest(
    val warehouseId: Long,
    val targetWarehouseId: Long? = null, // Dùng cho loại xuất kho INTERNAL
    val subtype: String = "SALE", // SALE, DISPOSAL, INTERNAL, OTHER
    val note: String? = null,
    val items: List<ExportTransactionItemRequest>
)

@Serializable
data class UpdateExportTransactionRequest(
    val warehouseId: Long,
    val targetWarehouseId: Long? = null,
    val subtype: String = "SALE",
    val note: String? = null,
    val items: List<ExportTransactionItemRequest>
)

@Serializable
data class CreateExportTransactionResponse(
    val transactionId: Long,
    val transactionType: String = "EXPORT",
    val transactionSubtype: String,
    val status: String = "DRAFT",
    val warehouseId: Long,
    val warehouseName: String,
    val targetWarehouseId: Long? = null,
    val targetWarehouseName: String? = null,
    val createdById: Long,
    val createdByName: String?,
    val note: String?,
    val createdAt: String,
    val totalLines: Int,
    @Serializable(with = BigDecimalSerializer::class)
    val totalQuantity: BigDecimal,
    @Serializable(with = BigDecimalSerializer::class)
    val totalValue: BigDecimal
)

@Serializable
data class SubmitExportTransactionResponse(
    val transactionId: Long,
    val transactionType: String = "EXPORT",
    val status: String = "PENDING",
    val submittedAt: String,
    val message: String = "Gửi duyệt phiếu xuất kho thành công. Số lượng giữ chỗ đã được cập nhật."
)
