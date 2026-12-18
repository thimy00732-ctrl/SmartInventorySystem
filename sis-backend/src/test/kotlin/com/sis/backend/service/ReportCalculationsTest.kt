package com.sis.backend.service

import java.math.BigDecimal
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReportCalculationsTest {
    @Test
    fun `inventory closing balance includes imports exports and adjustments`() {
        assertEquals(99, ReportCalculations.closingStock(100, 20, 15, 3, 9))
    }

    @Test
    fun `movement delta handles inbound and outbound and transfer sides`() {
        assertEquals(12, ReportCalculations.netMovement(20, 8))
        assertEquals(-12, ReportCalculations.netMovement(8, 20))
    }

    @Test
    fun `line total uses exact decimal multiplication`() {
        assertEquals(
            BigDecimal("37500.00"),
            ReportCalculations.lineTotal(3, BigDecimal("12500.00"))
        )
    }

    @Test
    fun `stocktake difference keeps zero and handles both directions`() {
        assertEquals(0, ReportCalculations.stocktakeDifference(5, 5))
        assertEquals(3, ReportCalculations.stocktakeDifference(5, 8))
        assertEquals(-3, ReportCalculations.stocktakeDifference(8, 5))
        assertNull(ReportCalculations.stocktakeDifference(null, 5))
    }

    @Test
    fun `expiry calculations include today and upper boundary but exclude expired and empty stock`() {
        val today = LocalDate.of(2026, 12, 13)
        assertEquals(30, ReportCalculations.daysRemaining(today.plusDays(30), today))
        assertTrue(ReportCalculations.isExpiringStock(1, today, today, 30))
        assertTrue(ReportCalculations.isExpiringStock(1, today.plusDays(30), today, 30))
        assertFalse(ReportCalculations.isExpiringStock(1, today.minusDays(1), today, 30))
        assertFalse(ReportCalculations.isExpiringStock(0, today.plusDays(1), today, 30))
        assertFalse(ReportCalculations.isExpiringStock(1, null, today, 30))
    }
}
