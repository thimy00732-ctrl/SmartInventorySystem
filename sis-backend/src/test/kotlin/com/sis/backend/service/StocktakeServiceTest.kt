package com.sis.backend.service

import com.sis.backend.dto.PageResult
import com.sis.backend.dto.StocktakeResponse
import com.sis.backend.dto.StocktakeScanResponse
import com.sis.backend.exception.ValidationException
import com.sis.backend.repository.StocktakeRepository
import com.sis.backend.repository.TransactionRepository
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class StocktakeServiceTest {
    private val stocktakeRepository = mockk<StocktakeRepository>()
    private val transactionRepository = mockk<TransactionRepository>()
    private val service = StocktakeService(stocktakeRepository)

    @Test
    fun `scan uses the selected batch and caller identity`() = runBlocking {
        val expected = StocktakeScanResponse()
        every {
            stocktakeRepository.scan(12L, "SKU-12", "LOT-2", 7L, false)
        } returns expected

        assertEquals(expected, service.scan(12L, "SKU-12", "LOT-2", 7L, false))
    }

    @Test
    fun `history rejects invalid status before querying repository`() = runBlocking<Unit> {
        assertFailsWith<ValidationException> {
            service.listHistory(warehouseId = null, status = "UNKNOWN", page = 1, size = 10)
        }
    }

    @Test
    fun `history accepts valid status and preserves pagination`() = runBlocking {
        val expected = PageResult<StocktakeResponse>(
            items = emptyList(),
            page = 2,
            size = 5,
            totalItems = 0,
            totalPages = 0
        )
        every { stocktakeRepository.listHistory(1L, "REJECTED", 2, 5) } returns expected

        val result = service.listHistory(warehouseId = 1L, status = "REJECTED", page = 2, size = 5)

        assertEquals(expected, result)
    }

    @Test
    fun `reject records the admin decision`() = runBlocking {
        every { stocktakeRepository.reject(12L, 3L, "Recount required") } returns
            stocktakeResponse(status = "REJECTED")

        val result = service.reject(
            stocktakeId = 12L,
            adminId = 3L,
            request = com.sis.backend.dto.RejectStocktakeRequest("Recount required")
        )

        assertEquals(12L, result.transactionId)
        assertEquals("REJECTED", result.status)
    }

    @Test
    fun `apply returns completed status and adjustment identifiers`() = runBlocking {
        val response = stocktakeResponse(status = "COMPLETED")
        every { stocktakeRepository.apply(12L, 3L) } returns (response to listOf(44L))

        val result = service.apply(12L, 3L)

        assertEquals("COMPLETED", result.status)
        assertEquals(listOf(44L), result.adjustmentTransactionIds)
    }

    private fun stocktakeResponse(status: String) = StocktakeResponse(
        transactionId = 12L,
        warehouseId = 1L,
        warehouseName = "Kho A",
        status = status,
        note = null,
        rejectionReason = null,
        createdById = 7L,
        createdByName = "Staff",
        approvedById = 3L,
        approvedByName = "Admin",
        createdAt = "2026-12-11T10:00:00",
        submittedAt = "2026-12-11T10:01:00",
        approvedAt = "2026-12-11T10:02:00",
        completedAt = "2026-12-11T10:03:00",
        details = emptyList(),
        adjustmentTransactionIds = emptyList()
    )
}
