package com.sis.android.data.model

import com.google.gson.Gson
import com.sis.android.ui.viewmodel.StockLedgerUiState
import org.junit.Assert.assertNull
import org.junit.Test

class StockLedgerResponseTest {

    @Test
    fun `missing note does not crash stock ledger success state`() {
        val response = Gson().fromJson(
            """
                {
                  "items": [],
                  "total": {
                    "openingQty": 0,
                    "importQty": 0,
                    "exportQty": 0,
                    "transferInQty": 0,
                    "transferOutQty": 0,
                    "adjustNet": 0,
                    "closingQty": 0
                  },
                  "page": 1,
                  "size": 10,
                  "totalItems": 0,
                  "totalPages": 0
                }
            """.trimIndent(),
            StockLedgerResponse::class.java
        )

        val state = StockLedgerUiState.Success(
            entries = response.items,
            total = response.total,
            note = response.note,
            page = response.page,
            totalPages = response.totalPages,
            totalItems = response.totalItems
        )

        assertNull(state.note)
    }
}
