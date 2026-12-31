package com.sis.backend.dto

import com.sis.backend.serializer.BigDecimalSerializer
import kotlinx.serialization.Serializable
import java.math.BigDecimal

data class ReportFilter(
    val warehouseId: Long? = null,
    val productId: Long? = null,
    val categoryId: Long? = null,
    val supplierId: Long? = null,
    val userId: Long? = null,
    val transactionId: Long? = null,
    val fromDate: String? = null,
    val toDate: String? = null,
    val transactionType: String? = null,
    val transactionSubtype: String? = null,
    val status: String? = null,
    val batchCode: String? = null,
    val expiryFrom: String? = null,
    val expiryTo: String? = null,
    val expiringDays: Int? = null
)

@Serializable
data class InventorySummaryRow(
    val sku: String,
    val productName: String,
    val categoryName: String?,
    val warehouseName: String,
    val batchCode: String,
    val openingStock: Int,
    val totalImport: Int,
    val totalExport: Int,
    val adjustmentIn: Int,
    val adjustmentOut: Int,
    val closingStock: Int,
    @Serializable(with = BigDecimalSerializer::class) val costPrice: BigDecimal,
    @Serializable(with = BigDecimalSerializer::class) val inventoryValue: BigDecimal
)

@Serializable
data class ImportReportRow(
    val transactionId: Long,
    val completedAt: String?,
    val warehouseName: String,
    val supplierId: Long?,
    val supplierName: String?,
    val performerName: String,
    val approverName: String?,
    val sku: String,
    val productName: String,
    val batchCode: String,
    val expiryDate: String?,
    val quantity: Int,
    @Serializable(with = BigDecimalSerializer::class) val unitPrice: BigDecimal,
    @Serializable(with = BigDecimalSerializer::class) val lineTotal: BigDecimal
)

@Serializable
data class ExportReportRow(
    val transactionId: Long,
    val completedAt: String?,
    val warehouseName: String,
    val exportType: String?,
    val performerName: String,
    val approverName: String?,
    val sku: String,
    val productName: String,
    val batchCode: String,
    val quantity: Int,
    @Serializable(with = BigDecimalSerializer::class) val unitPrice: BigDecimal,
    @Serializable(with = BigDecimalSerializer::class) val lineTotal: BigDecimal
)

@Serializable
data class InventoryMovementRow(
    val transactionId: Long,
    val transactionType: String,
    val transactionSubtype: String?,
    val completedAt: String?,
    val warehouseName: String,
    val sku: String,
    val productName: String,
    val batchCode: String,
    val quantityIn: Int,
    val quantityOut: Int,
    val netChange: Int,
    val performerName: String,
    val approverName: String?
)

@Serializable
data class ExpiringInventoryRow(
    val warehouseName: String,
    val sku: String,
    val productName: String,
    val batchCode: String,
    val manufactureDate: String?,
    val expiryDate: String?,
    val stockQuantity: Int,
    val reservedQuantity: Int,
    val availableQuantity: Int,
    val daysRemaining: Int
)

@Serializable
data class StocktakeDiscrepancyRow(
    val transactionId: Long,
    val checkedAt: String?,
    val warehouseName: String,
    val performerName: String,
    val approverName: String?,
    val approvedAt: String?,
    val sku: String,
    val productName: String,
    val batchCode: String,
    val systemQuantity: Int?,
    val actualQuantity: Int?,
    val differenceQuantity: Int?,
    val adjustmentTransactionId: Long?,
    val status: String
)
