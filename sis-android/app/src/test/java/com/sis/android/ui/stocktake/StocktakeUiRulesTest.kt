package com.sis.android.ui.stocktake

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StocktakeUiRulesTest {
    @Test
    fun `actual quantity accepts zero and rejects negative or invalid input`() {
        assertEquals(0, StocktakeUiRules.parseActualQuantity("0"))
        assertEquals(25, StocktakeUiRules.parseActualQuantity(" 25 "))
        assertEquals(null, StocktakeUiRules.parseActualQuantity("-1"))
        assertEquals(null, StocktakeUiRules.parseActualQuantity("abc"))
        assertEquals(null, StocktakeUiRules.parseActualQuantity(""))
    }

    @Test
    fun `only draft owner or admin can edit a draft`() {
        assertTrue(StocktakeUiRules.canEditDraft("DRAFT", "WAREHOUSE_STAFF", 7, 7))
        assertTrue(StocktakeUiRules.canEditDraft("DRAFT", "ADMIN", 7, 9))
        assertFalse(StocktakeUiRules.canEditDraft("DRAFT", "WAREHOUSE_STAFF", 7, 9))
        assertFalse(StocktakeUiRules.canEditDraft("PENDING", "ADMIN", 7, 9))
    }

    @Test
    fun `admin cannot review own stocktake and only admin can apply approved stocktake`() {
        assertTrue(StocktakeUiRules.canReview("PENDING", "ADMIN", 7, 9))
        assertFalse(StocktakeUiRules.canReview("PENDING", "ADMIN", 7, 7))
        assertFalse(StocktakeUiRules.canReview("PENDING", "WAREHOUSE_STAFF", 7, 9))
        assertTrue(StocktakeUiRules.canApply("APPROVED", "ADMIN"))
        assertFalse(StocktakeUiRules.canApply("APPROVED", "WAREHOUSE_STAFF"))
    }
}
