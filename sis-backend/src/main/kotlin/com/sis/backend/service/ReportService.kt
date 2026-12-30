package com.sis.backend.service

import com.sis.backend.dto.*
import com.sis.backend.repository.ReportRepository
import java.time.LocalDate
import java.time.format.DateTimeParseException

class ReportService(private val repository: ReportRepository) {

    fun batchCodes(): List<String> = repository.batchCodes()

    fun filterDescription(filter: ReportFilter): String =
        listOfNotNull(
            filter.warehouseId?.let { "Kho: ${repository.resolveFilterName("warehouse", it) ?: "Không xác định"}" },
            filter.productId?.let { "Sản phẩm: ${repository.resolveFilterName("product", it) ?: "Không xác định"}" },
            filter.categoryId?.let { "Danh mục: ${repository.resolveFilterName("category", it) ?: "Không xác định"}" },
            filter.supplierId?.let { "Nhà cung cấp: ${repository.resolveFilterName("supplier", it) ?: "Không xác định"}" },
            filter.userId?.let { "Người dùng: ${repository.resolveFilterName("user", it) ?: "Không xác định"}" },
            filter.fromDate?.let { "Từ ngày: $it" },
            filter.toDate?.let { "Đến ngày: $it" },
            filter.transactionType?.let { "Loại giao dịch: ${it.toVietnameseEnum()}" },
            filter.transactionSubtype?.let { "Loại chi tiết: ${it.toVietnameseEnum()}" },
            filter.status?.let { "Trạng thái: ${it.toVietnameseEnum()}" },
            filter.batchCode?.let { "Mã lô: $it" },
            filter.expiryFrom?.let { "Hạn từ: $it" },
            filter.expiryTo?.let { "Hạn đến: $it" },
            filter.expiringDays?.let { "Số ngày cận hạn: $it" }
        ).joinToString(", ").ifBlank { "Tất cả" }

    fun exporterName(userId: Long): String =
        repository.resolveUserName(userId)?.takeIf { it.isNotBlank() } ?: "Không xác định"

    fun validateAndNormalize(filter: ReportFilter): ReportFilter {
        val from = parseDate(filter.fromDate, "fromDate")
        val to = parseDate(filter.toDate, "toDate")
        if (from != null && to != null && from.isAfter(to)) {
            throw IllegalArgumentException("fromDate không được lớn hơn toDate.")
        }

        parseDate(filter.expiryFrom, "expiryFrom")
        parseDate(filter.expiryTo, "expiryTo")
        val expiryFrom = parseDate(filter.expiryFrom, "expiryFrom")
        val expiryTo = parseDate(filter.expiryTo, "expiryTo")
        if (expiryFrom != null && expiryTo != null && expiryFrom.isAfter(expiryTo)) {
            throw IllegalArgumentException("expiryFrom không được lớn hơn expiryTo.")
        }

        val expiringDays = filter.expiringDays?.also {
            if (it < 1 || it > 3650) throw IllegalArgumentException("expiringDays phải nằm trong khoảng 1 đến 3650.")
        } ?: System.getenv("EXPIRING_DAYS")?.toIntOrNull()?.coerceIn(1, 3650)

        return filter.copy(
            fromDate = from?.toString(),
            toDate = to?.toString(),
            expiryFrom = expiryFrom?.toString(),
            expiryTo = expiryTo?.toString(),
            expiringDays = expiringDays
        )
    }

    private fun String.toVietnameseEnum(): String = when (this) {
        "IMPORT" -> "Nhập kho"
        "EXPORT" -> "Xuất kho"
        "TRANSFER" -> "Chuyển kho"
        "STOCKTAKE" -> "Kiểm kê"
        "ADJUSTMENT" -> "Điều chỉnh"
        "PURCHASE" -> "Mua hàng"
        "SALE" -> "Bán hàng"
        "DISPOSAL" -> "Hủy hàng"
        "INTERNAL" -> "Xuất nội bộ"
        "COUNT" -> "Kiểm đếm"
        "SURPLUS" -> "Thừa kho"
        "SHORTAGE" -> "Thiếu kho"
        "DAMAGE" -> "Hàng hỏng"
        "OTHER" -> "Khác"
        "COMPLETED" -> "Hoàn tất"
        "APPROVED" -> "Đã duyệt"
        "PENDING" -> "Chờ duyệt"
        "DRAFT" -> "Nháp"
        "REJECTED" -> "Từ chối"
        "CANCELLED" -> "Đã hủy"
        else -> this
    }

    private fun parseDate(value: String?, field: String): LocalDate? {
        if (value.isNullOrBlank()) return null
        return try {
            LocalDate.parse(value)
        } catch (_: DateTimeParseException) {
            throw IllegalArgumentException("$field phải có định dạng YYYY-MM-DD.")
        }
    }

    fun inventorySummary(filter: ReportFilter, page: Int, size: Int): PageResult<InventorySummaryRow> =
        repository.inventorySummary(validateAndNormalize(filter), page, size)

    fun inventorySummaryAll(filter: ReportFilter): List<InventorySummaryRow> =
        repository.inventorySummaryAll(validateAndNormalize(filter))

    fun imports(filter: ReportFilter, page: Int, size: Int): PageResult<ImportReportRow> =
        repository.imports(validateAndNormalize(filter), page, size)

    fun importsAll(filter: ReportFilter): List<ImportReportRow> =
        repository.importsAll(validateAndNormalize(filter))

    fun exports(filter: ReportFilter, page: Int, size: Int): PageResult<ExportReportRow> =
        repository.exports(validateAndNormalize(filter), page, size)

    fun exportsAll(filter: ReportFilter): List<ExportReportRow> =
        repository.exportsAll(validateAndNormalize(filter))

    fun movements(filter: ReportFilter, page: Int, size: Int): PageResult<InventoryMovementRow> =
        repository.movements(validateAndNormalize(filter), page, size)

    fun movementsAll(filter: ReportFilter): List<InventoryMovementRow> =
        repository.movementsAll(validateAndNormalize(filter))

    fun expiring(filter: ReportFilter, page: Int, size: Int): PageResult<ExpiringInventoryRow> =
        repository.expiring(validateAndNormalize(filter), page, size)

    fun expiringAll(filter: ReportFilter): List<ExpiringInventoryRow> =
        repository.expiringAll(validateAndNormalize(filter))

    fun stocktake(filter: ReportFilter, page: Int, size: Int): PageResult<StocktakeDiscrepancyRow> =
        repository.stocktake(validateAndNormalize(filter), page, size)

    fun stocktakeAll(filter: ReportFilter): List<StocktakeDiscrepancyRow> =
        repository.stocktakeAll(validateAndNormalize(filter))
}
