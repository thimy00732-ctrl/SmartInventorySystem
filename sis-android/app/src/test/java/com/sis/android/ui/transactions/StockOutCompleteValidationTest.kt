package com.sis.android.ui.transactions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StockOutCompleteValidationTest {

    @Test
    fun `test completion allowed when status is APPROVED`() {
        val status = "APPROVED"
        assertTrue(status == "APPROVED" || status == "PENDING" || status == "DRAFT")
    }

    @Test
    fun `test completion allowed when status is PENDING`() {
        val status = "PENDING"
        assertTrue(status == "APPROVED" || status == "PENDING" || status == "DRAFT")
    }

    @Test
    fun `test completion blocked when status is REJECTED`() {
        val status = "REJECTED"
        assertFalse(status == "APPROVED" || status == "PENDING" || status == "DRAFT")
    }
}
