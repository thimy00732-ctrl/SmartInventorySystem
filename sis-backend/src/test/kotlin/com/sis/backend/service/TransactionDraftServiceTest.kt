package com.sis.backend.service

import com.sis.backend.dto.CreateTransactionDetailRequest
import com.sis.backend.dto.CreateTransactionRequest
import com.sis.backend.dto.TransactionDetailResponse
import com.sis.backend.dto.TransactionSummaryResponse
import com.sis.backend.exception.ValidationException
import com.sis.backend.repository.TransactionRepository
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.math.BigDecimal
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

class TransactionDraftServiceTest {
	private val repository = mockk<TransactionRepository>()
	private val service = TransactionService(repository)

	@Test
	fun `creates IMPORT draft and returns persisted detail`() = runBlocking {
		val request = validRequest()
		val expected = TransactionDetailResponse(
			transactionId = 12L,
			transactionType = "IMPORT",
			transactionSubtype = "PURCHASE",
			status = "DRAFT",
			note = null,
			rejectionReason = null,
			createdAt = "2026-12-10T00:00:00",
			submittedAt = null,
			approvedAt = null,
			completedAt = null,
			cancelledAt = null,
			warehouseId = 2L,
			warehouseName = "Kho 2",
			targetWarehouseId = null,
			targetWarehouseName = null,
			supplierId = null,
			supplierName = null,
			createdById = 4L,
			createdByName = "Nhân viên",
			approvedById = null,
			approvedByName = null,
			details = emptyList(),
			summary = TransactionSummaryResponse(0, BigDecimal.ZERO, BigDecimal.ZERO)
		)
		every { repository.createDraft(request, 4L) } returns 12L
		every { repository.getTransactionDetail(12L) } returns expected

		val result = service.createImportDraft(request, 4L)

		assertSame(expected, result)
		assertEquals("DRAFT", result.status)
		verify(exactly = 1) { repository.createDraft(request, 4L) }
	}

	@Test
	fun `rejects legacy INBOUND type before repository write`() = runBlocking {
		val request = validRequest().copy(transactionType = "INBOUND")

		assertFailsWith<ValidationException> {
			service.createImportDraft(request, 4L)
		}

		verify(exactly = 0) { repository.createDraft(any(), any()) }
	}

	@Test
	fun `rejects nonpositive quantity before repository write`() = runBlocking {
		val request = validRequest().copy(
			details = listOf(CreateTransactionDetailRequest(3L, quantity = BigDecimal.ZERO))
		)

		assertFailsWith<ValidationException> {
			service.createImportDraft(request, 4L)
		}

		verify(exactly = 0) { repository.createDraft(any(), any()) }
	}

	@Test
	fun `creates an empty draft before products are added`() = runBlocking {
		val request = validRequest().copy(details = emptyList())
		val expected = mockk<TransactionDetailResponse>(relaxed = true) {
			every { status } returns "DRAFT"
			every { details } returns emptyList()
		}
		every { repository.createDraft(request, 4L) } returns 13L
		every { repository.getTransactionDetail(13L) } returns expected

		val result = service.createImportDraft(request, 4L)

		assertEquals("DRAFT", result.status)
		assertEquals(emptyList(), result.details)
		verify(exactly = 1) { repository.createDraft(request, 4L) }
	}

	private fun validRequest() = CreateTransactionRequest(
		transactionType = "IMPORT",
		transactionSubtype = "PURCHASE",
		warehouseId = 2L,
		details = listOf(
			CreateTransactionDetailRequest(
				productId = 3L,
				quantity = BigDecimal("5"),
				unitPrice = BigDecimal("1200.50")
			)
		)
	)
}
