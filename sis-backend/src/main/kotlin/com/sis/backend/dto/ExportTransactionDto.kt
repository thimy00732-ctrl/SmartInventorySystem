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
data class RejectExportTransactionRequest(
    val rejectionReason: String
)

@Serializable
data class CancelExportTransactionRequest(
    val cancellationReason: String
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

@Serializable
data class ApproveExportTransactionResponse(
    val transactionId: Long,
    val transactionType: String = "EXPORT",
    val status: String = "APPROVED",
    val approvedById: Long,
    val approvedAt: String,
    val message: String = "Phê duyệt phiếu xuất kho thành công. Số lượng tồn kho đã được trừ thực tế."
)

@Serializable
data class RejectExportTransactionResponse(
    val transactionId: Long,
    val transactionType: String = "EXPORT",
    val status: String = "REJECTED",
    val rejectionReason: String,
    val approvedById: Long,
    val message: String = "Từ chối phiếu xuất kho thành công. Số lượng giữ chỗ đã được giải phóng."
)

@Serializable
data class CompleteExportTransactionResponse(
    val transactionId: Long,
    val transactionType: String = "EXPORT",
    val status: String = "COMPLETED",
    val completedAt: String,
    val message: String = "Xác nhận xuất kho hoàn tất thành công. Tồn kho đã được trừ thực tế."
)

@Serializable
data class CancelExportTransactionResponse(
    val transactionId: Long,
    val transactionType: String = "EXPORT",
    val status: String = "CANCELLED",
    val cancellationReason: String,
    val cancelledAt: String,
    val message: String = "Hủy phiếu xuất kho thành công. Số lượng giữ chỗ đã được giải phóng (nếu có)."
)
