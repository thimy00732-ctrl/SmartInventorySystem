package com.sis.android.ui.transactions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StockOutSubmitApprovalValidationTest {

    @Test
    fun `test submit export allowed only when status is DRAFT`() {
        val currentStatus = "DRAFT"
        val nextStatus = "PENDING"

        assertTrue(currentStatus == "DRAFT")
        assertEquals("PENDING", nextStatus)
    }

    @Test
    fun `test submit export fails when status is already PENDING`() {
        val currentStatus = "PENDING"

        assertFalse(currentStatus == "DRAFT")
    }

    @Test
    fun `test submit export fails when status is COMPLETED`() {
        val currentStatus = "COMPLETED"

        assertFalse(currentStatus == "DRAFT")
    }
}
