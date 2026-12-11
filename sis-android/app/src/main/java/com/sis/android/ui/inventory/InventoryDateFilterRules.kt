package com.sis.android.ui.inventory

import java.time.LocalDate
import java.time.format.DateTimeParseException

internal fun inventoryDateRangeError(
	manufactureDateFrom: String,
	manufactureDateTo: String,
	expiryDateFrom: String,
	expiryDateTo: String
): String? {
	val ranges = listOf(
		Triple("NSX", manufactureDateFrom, manufactureDateTo),
		Triple("HSD", expiryDateFrom, expiryDateTo)
	)

	for ((label, fromValue, toValue) in ranges) {
		val fromDate = fromValue.toOptionalDate() ?: if (fromValue.isNotBlank()) {
			return "Ngày $label bắt đầu không hợp lệ."
		} else {
			null
		}
		val toDate = toValue.toOptionalDate() ?: if (toValue.isNotBlank()) {
			return "Ngày $label kết thúc không hợp lệ."
		} else {
			null
		}

		if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
			return "Ngày $label bắt đầu không được sau ngày kết thúc."
		}
	}

	return null
}

private fun String.toOptionalDate(): LocalDate? = try {
	takeIf(String::isNotBlank)?.let(LocalDate::parse)
} catch (_: DateTimeParseException) {
	null
}
