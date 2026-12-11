package com.sis.android.ui.inventory

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InventoryDateFilterRulesTest {
	@Test
	fun `accepts empty and ordered date ranges`() {
		assertNull(inventoryDateRangeError("", "", "", ""))
		assertNull(
			inventoryDateRangeError(
				manufactureDateFrom = "2026-01-01",
				manufactureDateTo = "2026-01-31",
				expiryDateFrom = "2027-01-01",
				expiryDateTo = "2027-12-31"
			)
		)
	}

	@Test
	fun `rejects manufacture start after end`() {
		assertEquals(
			"Ngày NSX bắt đầu không được sau ngày kết thúc.",
			inventoryDateRangeError("2026-02-01", "2026-01-31", "", "")
		)
	}

	@Test
	fun `rejects invalid date strings`() {
		assertEquals(
			"Ngày HSD kết thúc không hợp lệ.",
			inventoryDateRangeError("", "", "", "31-12-2027")
		)
	}
}
