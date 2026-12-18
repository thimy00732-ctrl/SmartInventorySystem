package com.sis.backend.service

import com.sis.backend.dto.*
import com.sis.backend.repository.ReportRepository
import java.time.LocalDate
import java.time.format.DateTimeParseException

class ReportService(private val repository: ReportRepository) {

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
