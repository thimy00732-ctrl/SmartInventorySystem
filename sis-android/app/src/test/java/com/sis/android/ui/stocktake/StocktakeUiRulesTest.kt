package com.sis.android.ui.stocktake

import com.sis.android.data.model.StocktakeItem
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
    fun `stocktake creation requires an available warehouse and normalizes optional note`() {
        assertTrue(StocktakeUiRules.canCreateStocktake(1L, false, false))
        assertFalse(StocktakeUiRules.canCreateStocktake(null, false, false))
        assertFalse(StocktakeUiRules.canCreateStocktake(1L, true, false))
        assertFalse(StocktakeUiRules.canCreateStocktake(1L, false, true))
        assertEquals(null, StocktakeUiRules.normalizeNote("  "))
        assertEquals("Weekly count", StocktakeUiRules.normalizeNote("  Weekly count  "))
    }

    @Test
    fun `stocktake can only be submitted when every nonempty line has a count`() {
        assertFalse(StocktakeUiRules.canSubmitCounts(emptyList()))
        assertFalse(StocktakeUiRules.canSubmitCounts(listOf(stocktakeItem(actualQuantity = null))))
        assertTrue(
            StocktakeUiRules.canSubmitCounts(
                listOf(stocktakeItem(actualQuantity = 0), stocktakeItem(actualQuantity = 5))
            )
        )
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

    @Test
    fun `status labels cover stocktake workflow states and preserve unknown values`() {
        assertEquals("Nháp", StocktakeUiRules.statusLabel("DRAFT"))
        assertEquals("Chờ duyệt", StocktakeUiRules.statusLabel("PENDING"))
        assertEquals("Đã duyệt", StocktakeUiRules.statusLabel("APPROVED"))
        assertEquals("Từ chối", StocktakeUiRules.statusLabel("REJECTED"))
        assertEquals("Hoàn tất", StocktakeUiRules.statusLabel("COMPLETED"))
        assertEquals("Đã hủy", StocktakeUiRules.statusLabel("CANCELLED"))
        assertEquals("UNKNOWN", StocktakeUiRules.statusLabel("UNKNOWN"))
    }

    private fun stocktakeItem(actualQuantity: Int?) = StocktakeItem(
        detailId = 1L,
        productId = 2L,
        sku = "SKU-2",
        barcode = null,
        productName = "Product",
        unit = "Box",
        inventoryId = 3L,
        batchCode = "LOT-1",
        manufactureDate = null,
        expiryDate = null,
        systemQuantity = 5,
        actualQuantity = actualQuantity,
        differenceQuantity = actualQuantity?.minus(5),
        reservedQuantity = 0
    )
}
