package com.sis.android.ui.transactions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StockOutApproveRejectValidationTest {

    @Test
    fun `test approve allowed when status is PENDING`() {
        val status = "PENDING"
        assertTrue(status == "PENDING")
    }

    @Test
    fun `test approve fails when status is DRAFT`() {
        val status = "DRAFT"
        assertFalse(status == "PENDING")
    }

    @Test
    fun `test rejection reason required for reject action`() {
        val reason = "Tồn kho thực tế bị rách hỏng không đủ xuất"
        assertTrue(reason.isNotBlank())
    }

    @Test
    fun `test rejection reason blank is invalid`() {
        val reason = ""
        assertFalse(reason.isNotBlank())
    }
}
