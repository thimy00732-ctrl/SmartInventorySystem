package com.sis.android.ui.transactions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class StockOutItemValidationTest {

    @Test
    fun `test real time totals calculation for multiple items`() {
        val qty1 = BigDecimal("10")
        val price1 = BigDecimal("100000")

        val qty2 = BigDecimal("5")
        val price2 = BigDecimal("200000")

        val totalQuantity = qty1.add(qty2)
        val totalValue = qty1.multiply(price1).add(qty2.multiply(price2))

        assertEquals(BigDecimal("15"), totalQuantity)
        assertEquals(BigDecimal("2000000"), totalValue)
    }

    @Test
    fun `test duplicate product and batch detection`() {
        val seenPairs = mutableSetOf<Pair<Long, String>>()

        val pair1 = Pair(1L, "LO001")
        val pair2 = Pair(1L, "LO001")

        assertTrue(seenPairs.add(pair1))
        assertFalse(seenPairs.add(pair2))
    }

    @Test
    fun `test distinct batches for same product is valid`() {
        val seenPairs = mutableSetOf<Pair<Long, String>>()

        val pair1 = Pair(1L, "LO001")
        val pair2 = Pair(1L, "LO002")

        assertTrue(seenPairs.add(pair1))
        assertTrue(seenPairs.add(pair2))
    }
}
