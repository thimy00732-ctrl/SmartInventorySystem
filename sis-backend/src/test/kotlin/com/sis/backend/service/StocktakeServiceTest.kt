package com.sis.backend.service

import com.sis.backend.dto.PageResult
import com.sis.backend.dto.AddStocktakeItemRequest
import com.sis.backend.dto.CreateStocktakeRequest
import com.sis.backend.dto.RecordStocktakeCountRequest
import com.sis.backend.dto.StocktakeCandidateResponse
import com.sis.backend.dto.StocktakeItemResponse
import com.sis.backend.dto.StocktakeResponse
import com.sis.backend.dto.StocktakeScanResponse
import com.sis.backend.exception.ResourceNotFoundException
import com.sis.backend.exception.ValidationException
import com.sis.backend.repository.StocktakeRepository
import com.sis.backend.repository.TransactionRepository
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class StocktakeServiceTest {
    private val stocktakeRepository = mockk<StocktakeRepository>()
    private val transactionRepository = mockk<TransactionRepository>()
    private val service = StocktakeService(stocktakeRepository)

    @Test
    fun `create creates draft and reloads the created stocktake`() = runBlocking {
        val expected = stocktakeResponse(status = "DRAFT")
        every { stocktakeRepository.create(1L, 7L, "Weekly count") } returns 12L
        every { stocktakeRepository.getById(12L) } returns expected

        val result = service.create(CreateStocktakeRequest(1L, "Weekly count"), userId = 7L)

        assertEquals(expected, result)
        verify(exactly = 1) { stocktakeRepository.create(1L, 7L, "Weekly count") }
        verify(exactly = 1) { stocktakeRepository.getById(12L) }
    }

    @Test
    fun `create reports missing stocktake when repository cannot reload it`() = runBlocking {
        every { stocktakeRepository.create(1L, 7L, null) } returns 12L
        every { stocktakeRepository.getById(12L) } returns null

        assertFailsWith<ResourceNotFoundException> {
            service.create(CreateStocktakeRequest(1L), userId = 7L)
        }
    }

    @Test
    fun `candidate listing item addition and count preserve request values and identity`() = runBlocking {
        val candidate = StocktakeCandidateResponse(
            productId = 2L,
            sku = "SKU-2",
            barcode = "1234567890",
            productName = "Product",
            unit = "Box",
            inventoryId = 3L,
            batchCode = "LOT-1",
            manufactureDate = null,
            expiryDate = null,
            systemQuantity = 8,
            reservedQuantity = 1
        )
        val item = StocktakeItemResponse(
            detailId = 4L,
            productId = 2L,
            sku = "SKU-2",
            barcode = "1234567890",
            productName = "Product",
            unit = "Box",
            inventoryId = 3L,
            batchCode = "LOT-1",
            manufactureDate = null,
            expiryDate = null,
            systemQuantity = 8,
            actualQuantity = 0,
            differenceQuantity = -8,
            reservedQuantity = 1
        )
        every { stocktakeRepository.listCandidates(12L, 7L, false) } returns listOf(candidate)
        every {
            stocktakeRepository.addItem(12L, AddStocktakeItemRequest(2L, "LOT-1"), 7L, false)
        } returns item
        every { stocktakeRepository.recordCount(12L, 4L, 0, 7L, false) } returns item

        assertEquals(listOf(candidate), service.listCandidates(12L, 7L, false))
        assertEquals(
            item,
            service.addItem(12L, AddStocktakeItemRequest(2L, "LOT-1"), 7L, false)
        )
        assertEquals(
            item,
            service.recordCount(12L, 4L, RecordStocktakeCountRequest(0), 7L, false)
        )
        verify(exactly = 1) { stocktakeRepository.listCandidates(12L, 7L, false) }
        verify(exactly = 1) {
            stocktakeRepository.addItem(12L, AddStocktakeItemRequest(2L, "LOT-1"), 7L, false)
        }
        verify(exactly = 1) { stocktakeRepository.recordCount(12L, 4L, 0, 7L, false) }
    }

    @Test
    fun `submit and approve map repository statuses into action responses`() = runBlocking {
        every { stocktakeRepository.submit(12L, 7L, false) } returns
            stocktakeResponse(status = "PENDING")
        every { stocktakeRepository.approve(12L, 3L) } returns
            stocktakeResponse(status = "APPROVED")

        assertEquals("PENDING", service.submit(12L, 7L, false).status)
        val approved = service.approve(12L, 3L)
        assertEquals("APPROVED", approved.status)
        assertEquals(3L, approved.approvedById)
        verify(exactly = 1) { stocktakeRepository.submit(12L, 7L, false) }
        verify(exactly = 1) { stocktakeRepository.approve(12L, 3L) }
    }

    @Test
    fun `get by id reports missing stocktake`() = runBlocking {
        every { stocktakeRepository.getById(404L) } returns null

        assertFailsWith<ResourceNotFoundException> { service.getById(404L) }
    }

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
