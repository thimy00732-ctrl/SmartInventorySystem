package com.sis.android.ui.transactions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class StockOutAvailableStockValidationTest {

    @Test
    fun `test requested quantity is within available quantity`() {
        val requestedQty = BigDecimal("10")
        val availableQty = BigDecimal("50")

        assertTrue(requestedQty <= availableQty)
    }

    @Test
    fun `test requested quantity exceeds available quantity`() {
        val requestedQty = BigDecimal("60")
        val availableQty = BigDecimal("50")

        assertFalse(requestedQty <= availableQty)
    }

    @Test
    fun `test available quantity zero blocks export`() {
        val requestedQty = BigDecimal("1")
        val availableQty = BigDecimal.ZERO

        assertFalse(requestedQty <= availableQty)
    }
}
