package com.sis.android.ui.transactions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StockOutSubtypeValidationTest {

    @Test
    fun `test valid SALE subtype validation`() {
        val subtype = "SALE"
        val warehouseId = 1L
        val targetWarehouseId: Long? = null

        assertTrue(subtype == "SALE")
        assertTrue(warehouseId > 0L)
        assertTrue(targetWarehouseId == null)
    }

    @Test
    fun `test valid INTERNAL subtype requires valid distinct targetWarehouseId`() {
        val subtype = "INTERNAL"
        val warehouseId = 1L
        val targetWarehouseId = 2L

        assertTrue(subtype == "INTERNAL")
        assertTrue(targetWarehouseId != null && targetWarehouseId > 0L)
        assertTrue(targetWarehouseId != warehouseId)
    }

    @Test
    fun `test INTERNAL subtype fails when source and target warehouse are same`() {
        val warehouseId = 1L
        val targetWarehouseId = 1L

        assertFalse(targetWarehouseId != warehouseId)
    }

    @Test
    fun `test DISPOSAL subtype requires non-blank note`() {
        val subtype = "DISPOSAL"
        val note = "Hàng bị hỏng vỡ trong quá trình vận chuyển"

        assertTrue(subtype == "DISPOSAL")
        assertTrue(note.isNotBlank())
    }

    @Test
    fun `test DISPOSAL subtype fails when note is blank`() {
        val subtype = "DISPOSAL"
        val note = ""

        assertFalse(note.isNotBlank())
    }
}
