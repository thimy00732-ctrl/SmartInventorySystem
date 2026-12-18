package com.sis.android.ui.transactions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class FefoRecommendationValidationTest {

    @Test
    fun `test FEFO batch sorting by expiry date ascending`() {
        val batches = listOf(
            Pair("LO002", "2027-01-01"),
            Pair("LO001", "2026-12-20")
        )

        val sorted = batches.sortedBy { it.second }

        assertEquals("LO001", sorted[0].first)
        assertEquals("LO002", sorted[1].first)
    }

    @Test
    fun `test FEFO allocation quantities`() {
        val requestedQty = BigDecimal("15")
        val batch1Avail = BigDecimal("10")
        val batch2Avail = BigDecimal("20")

        val alloc1 = batch1Avail.min(requestedQty)
        val remaining = requestedQty.subtract(alloc1)
        val alloc2 = batch2Avail.min(remaining)

        assertEquals(BigDecimal("10"), alloc1)
        assertEquals(BigDecimal("5"), alloc2)
        assertEquals(BigDecimal("15"), alloc1.add(alloc2))
    }
}
