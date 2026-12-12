package com.sis.android.ui.stocktake

import org.junit.Assert.assertEquals
import org.junit.Test

class StocktakeDisplayFormatTest {
    @Test
    fun `formats ISO timestamps with T or space consistently`() {
        assertEquals("12/12/2026 21:16", formatStocktakeDateTime("2026-12-12T21:16:45"))
        assertEquals("12/12/2026 21:16", formatStocktakeDateTime("2026-12-12 21:16:45"))
    }

    @Test
    fun `preserves a readable fallback for unparseable timestamps`() {
        assertEquals("not-a-date", formatStocktakeDateTime("not-a-date"))
        assertEquals(
            "2026-12-12 not-a-time",
            formatStocktakeDateTime("2026-12-12Tnot-a-time")
        )
    }
}
