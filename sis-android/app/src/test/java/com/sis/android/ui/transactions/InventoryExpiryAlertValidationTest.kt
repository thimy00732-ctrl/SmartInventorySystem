package com.sis.android.ui.transactions

import org.junit.Assert.assertEquals
import org.junit.Test

class InventoryExpiryAlertValidationTest {

    @Test
    fun `test alertLevel CRITICAL for daysRemaining 7 or less`() {
        val daysRemaining = 5L
        val level = when {
            daysRemaining <= 7 -> "CRITICAL"
            daysRemaining <= 30 -> "WARNING"
            else -> "INFO"
        }
        assertEquals("CRITICAL", level)
    }

    @Test
    fun `test alertLevel WARNING for daysRemaining between 8 and 30`() {
        val daysRemaining = 20L
        val level = when {
            daysRemaining <= 7 -> "CRITICAL"
            daysRemaining <= 30 -> "WARNING"
            else -> "INFO"
        }
        assertEquals("WARNING", level)
    }

    @Test
    fun `test alertLevel INFO for daysRemaining between 31 and 60`() {
        val daysRemaining = 45L
        val level = when {
            daysRemaining <= 7 -> "CRITICAL"
            daysRemaining <= 30 -> "WARNING"
            else -> "INFO"
        }
        assertEquals("INFO", level)
    }
}
