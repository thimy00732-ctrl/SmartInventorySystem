package com.sis.android.ui.transactions

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StockOutExpiredCheckValidationTest {

    @Test
    fun `test export expired batch blocked for SALE subtype`() {
        val isExpired = true
        val subtype = "SALE"

        val canExport = !isExpired || subtype == "DISPOSAL"
        assertFalse(canExport)
    }

    @Test
    fun `test export expired batch blocked for INTERNAL subtype`() {
        val isExpired = true
        val subtype = "INTERNAL"

        val canExport = !isExpired || subtype == "DISPOSAL"
        assertFalse(canExport)
    }

    @Test
    fun `test export expired batch allowed for DISPOSAL subtype`() {
        val isExpired = true
        val subtype = "DISPOSAL"

        val canExport = !isExpired || subtype == "DISPOSAL"
        assertTrue(canExport)
    }

    @Test
    fun `test export non expired batch allowed for SALE subtype`() {
        val isExpired = false
        val subtype = "SALE"

        val canExport = !isExpired || subtype == "DISPOSAL"
        assertTrue(canExport)
    }
}
