package com.sis.android.ui.products

import org.junit.Assert.assertEquals
import org.junit.Test

class BarcodeScanRulesTest {
    @Test
    fun `returns first nonblank barcode trimmed`() {
        assertEquals(
            "000123",
            firstUsableBarcodeValue(listOf(null, "", "   ", "  000123 \n", "SECOND"))
        )
    }

    @Test
    fun `returns null when scanner produced no usable barcode`() {
        assertEquals(null, firstUsableBarcodeValue(listOf(null, "", " \t ")))
    }
}
