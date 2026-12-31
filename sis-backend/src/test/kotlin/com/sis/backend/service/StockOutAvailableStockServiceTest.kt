package com.sis.backend.service

import com.sis.backend.dto.CreateExportTransactionRequest
import com.sis.backend.dto.ExportTransactionItemRequest
import com.sis.backend.exception.ValidationException
import com.sis.backend.repository.TransactionRepository
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.math.BigDecimal

class StockOutAvailableStockServiceTest {

    private val transactionRepository = mockk<TransactionRepository>(relaxed = true)
    private val transactionService = TransactionService(transactionRepository)

    @Test
    fun `test createExportDraft throws ValidationException when requested quantity exceeds available quantity`() {
        val warehouseId = 1L
        val productId = 1L
        val batchCode = "LO001"

        // Available quantity in warehouse is only 5
        every {
            transactionRepository.getAvailableQuantity(warehouseId, productId, batchCode)
        } returns BigDecimal("5")

        val request = CreateExportTransactionRequest(
            warehouseId = warehouseId,
            subtype = "SALE",
            items = listOf(
                ExportTransactionItemRequest(
                    productId = productId,
                    batchCode = batchCode,
                    quantity = BigDecimal("20")
                )
            )
        )

        assertThrows<ValidationException> {
            runBlocking {
                transactionService.createExportDraft(1, request)
            }
        }
    }

    @Test
    fun `test createExportDraft passes when requested quantity is within available quantity`() {
        val warehouseId = 1L
        val productId = 1L
        val batchCode = "LO001"

        // Available quantity is 50
        every {
            transactionRepository.getAvailableQuantity(warehouseId, productId, batchCode)
        } returns BigDecimal("50")
        every {
            transactionRepository.getBatchExpiryDate(warehouseId, productId, batchCode)
        } returns null

        val request = CreateExportTransactionRequest(
            warehouseId = warehouseId,
            subtype = "SALE",
            items = listOf(
                ExportTransactionItemRequest(
                    productId = productId,
                    batchCode = batchCode,
                    quantity = BigDecimal("20")
                )
            )
        )

        runBlocking {
            transactionService.createExportDraft(1, request)
        }
    }

    @Test
    fun `test createExportDraft allows quantity equal to available quantity`() {
        val warehouseId = 1L
        val productId = 1L
        val batchCode = "LO001"

        every {
            transactionRepository.getAvailableQuantity(warehouseId, productId, batchCode)
        } returns BigDecimal("6")
        every {
            transactionRepository.getBatchExpiryDate(warehouseId, productId, batchCode)
        } returns null
        every {
            transactionRepository.createExportDraftTransaction(any(), any())
        } returns mockk(relaxed = true)

        val request = CreateExportTransactionRequest(
            warehouseId = warehouseId,
            subtype = "SALE",
            items = listOf(
                ExportTransactionItemRequest(
                    productId = productId,
                    batchCode = batchCode,
                    quantity = BigDecimal("6")
                )
            )
        )

        runBlocking {
            transactionService.createExportDraft(1, request)
        }
    }
}
