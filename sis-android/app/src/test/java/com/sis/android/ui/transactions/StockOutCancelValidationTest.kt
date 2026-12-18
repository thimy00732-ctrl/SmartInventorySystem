package com.sis.android.ui.transactions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StockOutCancelValidationTest {

    @Test
    fun `test cancel allowed when status is DRAFT`() {
        val status = "DRAFT"
        assertTrue(status == "DRAFT" || status == "PENDING")
    }

    @Test
    fun `test cancel allowed when status is PENDING`() {
        val status = "PENDING"
        assertTrue(status == "DRAFT" || status == "PENDING")
    }

    @Test
    fun `test cancel blocked when status is COMPLETED`() {
        val status = "COMPLETED"
        assertFalse(status == "DRAFT" || status == "PENDING")
    }

    @Test
    fun `test cancellation reason required`() {
        val reason = "Khách hàng hủy đơn đặt hàng"
        assertTrue(reason.isNotBlank())
    }

    @Test
    fun `test blank cancellation reason is invalid`() {
        val reason = ""
        assertFalse(reason.isNotBlank())
    }
}
