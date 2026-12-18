package com.sis.android.data.model.report

import java.math.BigDecimal

data class ReportPage<T>(
    val items: List<T> = emptyList(),
    val page: Int = 1,
    val size: Int = 10,
    val totalItems: Long = 0,
    val totalPages: Int = 0
)

data class InventorySummaryRow(
    val sku: String? = null,
    val productName: String? = null,
    val categoryName: String? = null,
    val warehouseName: String? = null,
    val batchCode: String? = null,
    val openingStock: Int = 0,
    val totalImport: Int = 0,
    val totalExport: Int = 0,
    val adjustmentIn: Int = 0,
    val adjustmentOut: Int = 0,
    val closingStock: Int = 0,
    val costPrice: BigDecimal? = null,
    val inventoryValue: BigDecimal? = null
)

data class ImportReportRow(
    val transactionId: Long = 0,
    val completedAt: String? = null,
    val warehouseName: String? = null,
    val supplierId: Long? = null,
    val supplierName: String? = null,
    val performerName: String? = null,
    val approverName: String? = null,
    val sku: String? = null,
    val productName: String? = null,
    val batchCode: String? = null,
    val expiryDate: String? = null,
    val quantity: Int = 0,
    val unitPrice: BigDecimal? = null,
    val lineTotal: BigDecimal? = null
)

data class ExportReportRow(
    val transactionId: Long = 0,
    val completedAt: String? = null,
    val warehouseName: String? = null,
    val exportType: String? = null,
    val performerName: String? = null,
    val approverName: String? = null,
    val sku: String? = null,
    val productName: String? = null,
    val batchCode: String? = null,
    val quantity: Int = 0,
    val unitPrice: BigDecimal? = null,
    val lineTotal: BigDecimal? = null
)

data class InventoryMovementRow(
    val transactionId: Long = 0,
    val transactionType: String? = null,
    val transactionSubtype: String? = null,
    val completedAt: String? = null,
    val warehouseName: String? = null,
    val sku: String? = null,
    val productName: String? = null,
    val batchCode: String? = null,
    val quantityIn: Int = 0,
    val quantityOut: Int = 0,
    val netChange: Int = 0,
    val performerName: String? = null,
    val approverName: String? = null
)

data class ExpiringInventoryRow(
    val warehouseName: String? = null,
    val sku: String? = null,
    val productName: String? = null,
    val batchCode: String? = null,
    val manufactureDate: String? = null,
    val expiryDate: String? = null,
    val stockQuantity: Int = 0,
    val reservedQuantity: Int = 0,
    val availableQuantity: Int = 0,
    val daysRemaining: Int = 0
)

data class StocktakeDiscrepancyRow(
    val transactionId: Long = 0,
    val checkedAt: String? = null,
    val warehouseName: String? = null,
    val performerName: String? = null,
    val approverName: String? = null,
    val approvedAt: String? = null,
    val sku: String? = null,
    val productName: String? = null,
    val batchCode: String? = null,
    val systemQuantity: Int? = null,
    val actualQuantity: Int? = null,
    val differenceQuantity: Int? = null,
    val adjustmentTransactionId: Long? = null,
    val status: String? = null
)
