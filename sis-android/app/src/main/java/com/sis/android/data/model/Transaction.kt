package com.sis.android.data.model

import com.google.gson.annotations.SerializedName
import java.math.BigDecimal

data class TransactionMovement(
    @SerializedName("transactionId") val transactionId: Long,
    @SerializedName("transactionType") val transactionType: String,
    @SerializedName("transactionSubtype") val transactionSubtype: String?,
    @SerializedName("status") val status: String,
    @SerializedName("txTime") val txTime: String,
    @SerializedName("productId") val productId: Long,
    @SerializedName("sku") val sku: String,
    @SerializedName("productName") val productName: String,
    @SerializedName("unit") val unit: String,
    @SerializedName("batchCode") val batchCode: String?,
    @SerializedName("quantity") val quantity: BigDecimal?,
    @SerializedName("differenceQuantity") val differenceQuantity: BigDecimal?,
    @SerializedName("warehouseId") val warehouseId: Long,
    @SerializedName("warehouseName") val warehouseName: String,
    @SerializedName("targetWarehouseId") val targetWarehouseId: Long?,
    @SerializedName("targetWarehouseName") val targetWarehouseName: String?,
    @SerializedName("createdById") val createdById: Long?,
    @SerializedName("createdByName") val createdByName: String?,
    @SerializedName("delta") val delta: BigDecimal,
    @SerializedName("movementLabel") val movementLabel: String,
    @SerializedName("affectsStock") val affectsStock: Boolean
)

data class TransactionMovementsPage(
    @SerializedName("items") val items: List<TransactionMovement>,
    @SerializedName("page") val page: Int,
    @SerializedName("size") val size: Int,
    @SerializedName("totalItems") val totalItems: Long,
    @SerializedName("totalPages") val totalPages: Int
)

data class TransactionDetail(
    @SerializedName("transactionId") val transactionId: Long,
    @SerializedName("transactionType") val transactionType: String,
    @SerializedName("transactionSubtype") val transactionSubtype: String?,
    @SerializedName("status") val status: String,
    @SerializedName("note") val note: String?,
    @SerializedName("rejectionReason") val rejectionReason: String?,
    @SerializedName("createdAt") val createdAt: String,
    @SerializedName("submittedAt") val submittedAt: String?,
    @SerializedName("approvedAt") val approvedAt: String?,
    @SerializedName("completedAt") val completedAt: String?,
    @SerializedName("cancelledAt") val cancelledAt: String?,
    @SerializedName("warehouseId") val warehouseId: Long,
    @SerializedName("warehouseName") val warehouseName: String,
    @SerializedName("targetWarehouseId") val targetWarehouseId: Long?,
    @SerializedName("targetWarehouseName") val targetWarehouseName: String?,
    @SerializedName("supplierId") val supplierId: Long?,
    @SerializedName("supplierName") val supplierName: String?,
    @SerializedName("createdById") val createdById: Long?,
    @SerializedName("createdByName") val createdByName: String?,
    @SerializedName("approvedById") val approvedById: Long?,
    @SerializedName("approvedByName") val approvedByName: String?,
    @SerializedName("details") val details: List<TransactionDetailItem>,
    @SerializedName("summary") val summary: TransactionSummary
)

data class TransactionDetailItem(
    @SerializedName("detailId") val detailId: Long,
    @SerializedName("productId") val productId: Long,
    @SerializedName("sku") val sku: String,
    @SerializedName("productName") val productName: String,
    @SerializedName("unit") val unit: String,
    @SerializedName("batchCode") val batchCode: String?,
    @SerializedName("manufactureDate") val manufactureDate: String?,
    @SerializedName("expiryDate") val expiryDate: String?,
    @SerializedName("warehouseId") val warehouseId: Long,
    @SerializedName("warehouseName") val warehouseName: String,
    @SerializedName("targetWarehouseId") val targetWarehouseId: Long?,
    @SerializedName("targetWarehouseName") val targetWarehouseName: String?,
    @SerializedName("quantity") val quantity: BigDecimal?,
    @SerializedName("unitPrice") val unitPrice: BigDecimal?,
    @SerializedName("lineValue") val lineValue: BigDecimal?,
    @SerializedName("systemQuantity") val systemQuantity: BigDecimal?,
    @SerializedName("actualQuantity") val actualQuantity: BigDecimal?,
    @SerializedName("differenceQuantity") val differenceQuantity: BigDecimal?,
    @SerializedName("note") val note: String?
)

data class TransactionSummary(
    @SerializedName("totalLines") val totalLines: Int,
    @SerializedName("totalQuantity") val totalQuantity: BigDecimal,
    @SerializedName("totalValue") val totalValue: BigDecimal?
)

// ─── US-49: Tạo phiếu xuất kho DRAFT ─────────────────────────────────────────

data class ExportTransactionItemRequest(
    @SerializedName("productId") val productId: Long,
    @SerializedName("batchCode") val batchCode: String = "",
    @SerializedName("quantity") val quantity: java.math.BigDecimal,
    @SerializedName("unitPrice") val unitPrice: java.math.BigDecimal = java.math.BigDecimal.ZERO,
    @SerializedName("note") val note: String? = null
)

data class CreateExportTransactionRequest(
    @SerializedName("warehouseId") val warehouseId: Long,
    @SerializedName("targetWarehouseId") val targetWarehouseId: Long? = null,
    @SerializedName("subtype") val subtype: String = "SALE",
    @SerializedName("note") val note: String? = null,
    @SerializedName("items") val items: List<ExportTransactionItemRequest>
)

data class CreateExportTransactionResponse(
    @SerializedName("transactionId") val transactionId: Long,
    @SerializedName("transactionType") val transactionType: String,
    @SerializedName("transactionSubtype") val transactionSubtype: String,
    @SerializedName("status") val status: String,
    @SerializedName("warehouseId") val warehouseId: Long,
    @SerializedName("warehouseName") val warehouseName: String,
    @SerializedName("targetWarehouseId") val targetWarehouseId: Long? = null,
    @SerializedName("targetWarehouseName") val targetWarehouseName: String? = null,
    @SerializedName("createdById") val createdById: Long,
    @SerializedName("createdByName") val createdByName: String?,
    @SerializedName("note") val note: String?,
    @SerializedName("createdAt") val createdAt: String,
    @SerializedName("totalLines") val totalLines: Int,
    @SerializedName("totalQuantity") val totalQuantity: java.math.BigDecimal,
    @SerializedName("totalValue") val totalValue: java.math.BigDecimal
)

data class SubmitExportTransactionResponse(
    @SerializedName("transactionId") val transactionId: Long,
    @SerializedName("transactionType") val transactionType: String = "EXPORT",
    @SerializedName("status") val status: String = "PENDING",
    @SerializedName("submittedAt") val submittedAt: String,
    @SerializedName("message") val message: String
)

data class RejectExportTransactionRequest(
    @SerializedName("rejectionReason") val rejectionReason: String
)

data class ApproveExportTransactionResponse(
    @SerializedName("transactionId") val transactionId: Long,
    @SerializedName("transactionType") val transactionType: String = "EXPORT",
    @SerializedName("status") val status: String = "APPROVED",
    @SerializedName("approvedById") val approvedById: Long,
    @SerializedName("approvedAt") val approvedAt: String,
    @SerializedName("message") val message: String
)

data class RejectExportTransactionResponse(
    @SerializedName("transactionId") val transactionId: Long,
    @SerializedName("transactionType") val transactionType: String = "EXPORT",
    @SerializedName("status") val status: String = "REJECTED",
    @SerializedName("rejectionReason") val rejectionReason: String,
    @SerializedName("approvedById") val approvedById: Long,
    @SerializedName("message") val message: String
)

data class CompleteExportTransactionResponse(
    @SerializedName("transactionId") val transactionId: Long,
    @SerializedName("transactionType") val transactionType: String = "EXPORT",
    @SerializedName("status") val status: String = "COMPLETED",
    @SerializedName("completedAt") val completedAt: String,
    @SerializedName("message") val message: String
)

data class CancelExportTransactionRequest(
    @SerializedName("cancellationReason") val cancellationReason: String
)

data class CancelExportTransactionResponse(
    @SerializedName("transactionId") val transactionId: Long,
    @SerializedName("transactionType") val transactionType: String = "EXPORT",
    @SerializedName("status") val status: String = "CANCELLED",
    @SerializedName("cancellationReason") val cancellationReason: String,
    @SerializedName("cancelledAt") val cancelledAt: String,
    @SerializedName("message") val message: String
)

// Model đơn giản cho dropdown chọn kho — dùng WarehouseOption từ WarehouseOption.kt

