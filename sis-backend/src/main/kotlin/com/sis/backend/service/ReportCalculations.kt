package com.sis.backend.service

import java.math.BigDecimal
import java.time.LocalDate
import java.time.temporal.ChronoUnit

object ReportCalculations {
    fun closingStock(
        openingStock: Int,
        totalImport: Int,
        totalExport: Int,
        adjustmentIn: Int,
        adjustmentOut: Int
    ): Int = openingStock + totalImport - totalExport + adjustmentIn - adjustmentOut

    fun netMovement(quantityIn: Int, quantityOut: Int): Int = quantityIn - quantityOut

    fun lineTotal(quantity: Int, unitPrice: BigDecimal): BigDecimal =
        unitPrice.multiply(BigDecimal.valueOf(quantity.toLong()))

    fun stocktakeDifference(systemQuantity: Int?, actualQuantity: Int?): Int? =
        if (systemQuantity == null || actualQuantity == null) null else actualQuantity - systemQuantity

    fun daysRemaining(expiryDate: LocalDate, asOf: LocalDate): Int =
        ChronoUnit.DAYS.between(asOf, expiryDate).toInt()

    fun isExpiringStock(
        stockQuantity: Int,
        expiryDate: LocalDate?,
        asOf: LocalDate,
        daysAhead: Int
    ): Boolean = stockQuantity > 0 &&
        expiryDate != null &&
        !expiryDate.isBefore(asOf) &&
        !expiryDate.isAfter(asOf.plusDays(daysAhead.toLong()))
}
