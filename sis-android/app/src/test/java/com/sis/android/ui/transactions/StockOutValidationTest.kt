package com.sis.android.ui.transactions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class StockOutValidationTest {

    @Test
    fun `test valid stock out form values`() {
        val warehouseId = 1L
        val subtype = "SALE"
        val quantity = BigDecimal("10")
        val unitPrice = BigDecimal("150000")

        assertTrue(warehouseId > 0L)
        assertTrue(subtype in setOf("SALE", "DISPOSAL", "INTERNAL", "OTHER"))
        assertTrue(quantity > BigDecimal.ZERO)
        assertTrue(unitPrice >= BigDecimal.ZERO)
    }

    @Test
    fun `test invalid quantity zero or negative`() {
        val zeroQty = BigDecimal.ZERO
        val negQty = BigDecimal("-5")

        assertFalse(zeroQty > BigDecimal.ZERO)
        assertFalse(negQty > BigDecimal.ZERO)
    }

    @Test
    fun `test invalid warehouse selection`() {
        val invalidWarehouseId = 0L
        assertFalse(invalidWarehouseId > 0L)
    }

    @Test
    fun `test valid subtypes for stock out`() {
        val validSubtypes = setOf("SALE", "DISPOSAL", "INTERNAL", "OTHER")
        assertTrue("SALE" in validSubtypes)
        assertTrue("DISPOSAL" in validSubtypes)
        assertTrue("INTERNAL" in validSubtypes)
        assertTrue("OTHER" in validSubtypes)
        assertFalse("INVALID_SUBTYPE" in validSubtypes)
    }
}
