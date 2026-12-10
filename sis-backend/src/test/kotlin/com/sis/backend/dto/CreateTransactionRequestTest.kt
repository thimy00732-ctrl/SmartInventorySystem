package com.sis.backend.dto

import java.math.BigDecimal
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class CreateTransactionRequestTest {
	@Test
	fun `decodes numeric BigDecimal values sent by Android`() {
		val request = Json { ignoreUnknownKeys = true }.decodeFromString<CreateTransactionRequest>(
			"""{"transactionType":"IMPORT","transactionSubtype":"PURCHASE","warehouseId":2,"details":[{"productId":3,"warehouseId":2,"quantity":5,"unitPrice":1200.50}]}"""
		)

		assertEquals(BigDecimal("5"), request.details.single().quantity)
		assertEquals(BigDecimal("1200.50"), request.details.single().unitPrice)
	}
}
