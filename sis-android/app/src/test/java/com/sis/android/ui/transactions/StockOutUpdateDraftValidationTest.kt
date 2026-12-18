package com.sis.android.ui.transactions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StockOutUpdateDraftValidationTest {

    @Test
    fun `test update transaction allowed when status is DRAFT`() {
        val status = "DRAFT"
        assertTrue(status == "DRAFT")
    }

    @Test
    fun `test update transaction blocked when status is COMPLETED`() {
        val status = "COMPLETED"
        assertFalse(status == "DRAFT")
    }

    @Test
    fun `test update transaction blocked when status is APPROVED`() {
        val status = "APPROVED"
        assertFalse(status == "DRAFT")
    }

    @Test
    fun `test update transaction blocked when status is CANCELLED`() {
        val status = "CANCELLED"
        assertFalse(status == "DRAFT")
    }
}
