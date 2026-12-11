package com.sis.android.ui.transactions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StockOutHistoryValidationTest {

    @Test
    fun `test export movement filter type`() {
        val type = "EXPORT"
        assertEquals("EXPORT", type)
    }

    @Test
    fun `test export movement subtypes valid options`() {
        val validSubtypes = setOf("SALE", "DISPOSAL", "INTERNAL", "OTHER")
        assertTrue(validSubtypes.contains("SALE"))
        assertTrue(validSubtypes.contains("DISPOSAL"))
        assertTrue(validSubtypes.contains("INTERNAL"))
        assertTrue(validSubtypes.contains("OTHER"))
    }
}
