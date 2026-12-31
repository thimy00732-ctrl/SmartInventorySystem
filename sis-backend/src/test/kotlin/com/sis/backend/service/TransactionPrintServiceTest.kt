package com.sis.backend.service

import com.sis.backend.dto.TransactionDetailItemResponse
import com.sis.backend.dto.TransactionDetailResponse
import com.sis.backend.dto.TransactionSummaryResponse
import com.sis.backend.exception.ResourceNotFoundException
import com.sis.backend.exception.ValidationException
import com.sis.backend.repository.TransactionRepository
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class TransactionPrintServiceTest {
    private val transactionRepository = mockk<TransactionRepository>()
    private val service = TransactionService(transactionRepository)

    @Test
    fun `print data includes count values but omits technical stocktake quantity`() = runBlocking {
        every { transactionRepository.getTransactionDetail(20L) } returns transactionDetail("STOCKTAKE")

        val result = service.getPrintData(20L)

        assertEquals("STOCKTAKE", result.transactionType)
        assertEquals(BigDecimal("5"), result.details.single().systemQuantity)
        assertEquals(BigDecimal("4"), result.details.single().actualQuantity)
        assertEquals(BigDecimal("-1"), result.details.single().differenceQuantity)
        assertNull(result.details.single().quantity)
        assertNull(result.details.single().lineValue)
    }

    @Test
    fun `print endpoint rejects transaction types outside import export and stocktake`() = runBlocking<Unit> {
        every { transactionRepository.getTransactionDetail(20L) } returns transactionDetail("TRANSFER")

        assertFailsWith<ValidationException> { service.getPrintData(20L) }
    }

    @Test
    fun `print endpoint reports a missing transaction`() = runBlocking<Unit> {
        every { transactionRepository.getTransactionDetail(404L) } returns null

        assertFailsWith<ResourceNotFoundException> { service.getPrintData(404L) }
    }

    @Test
    fun `print data supports import and export transactions`() = runBlocking {
        every {
            transactionRepository.getTransactionDetail(20L)
        } returnsMany listOf(transactionDetail("IMPORT"), transactionDetail("EXPORT"))

        for (type in listOf("IMPORT", "EXPORT")) {
            val result = service.getPrintData(20L)

            assertEquals(type, result.transactionType)
            assertEquals(BigDecimal.ONE, result.details.single().quantity)
            assertEquals(BigDecimal.ZERO, result.details.single().unitPrice)
        }
    }

    private fun transactionDetail(type: String) = TransactionDetailResponse(
        transactionId = 20L,
        transactionType = type,
        transactionSubtype = null,
        status = "COMPLETED",
        note = null,
        rejectionReason = null,
        createdAt = "2026-12-11T10:00:00",
        submittedAt = null,
        approvedAt = null,
        completedAt = "2026-12-11T10:01:00",
        cancelledAt = null,
        warehouseId = 1L,
        warehouseName = "Kho A",
        targetWarehouseId = null,
        targetWarehouseName = null,
        supplierId = null,
        supplierName = null,
        createdById = 1L,
        createdByName = "Staff",
        approvedById = 2L,
        approvedByName = "Admin",
        details = listOf(
            TransactionDetailItemResponse(
                detailId = 1L,
                productId = 2L,
                sku = "SKU-2",
                productName = "Product",
                unit = "Box",
                batchCode = "LOT-1",
                manufactureDate = null,
                expiryDate = null,
                warehouseId = 1L,
                warehouseName = "Kho A",
                targetWarehouseId = null,
                targetWarehouseName = null,
                quantity = BigDecimal.ONE,
                unitPrice = BigDecimal.ZERO,
                lineValue = BigDecimal.ZERO,
                systemQuantity = BigDecimal("5"),
                actualQuantity = BigDecimal("4"),
                differenceQuantity = BigDecimal("-1"),
                note = null
            )
        ),
        summary = TransactionSummaryResponse(1, BigDecimal.ONE, null)
    )
}
