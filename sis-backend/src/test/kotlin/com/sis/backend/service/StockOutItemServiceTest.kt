package com.sis.backend.service

import com.sis.backend.dto.CreateExportTransactionRequest
import com.sis.backend.dto.ExportTransactionItemRequest
import com.sis.backend.exception.ValidationException
import com.sis.backend.repository.TransactionRepository
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.math.BigDecimal

class StockOutItemServiceTest {

    private val transactionRepository = mockk<TransactionRepository>(relaxed = true)
    private val transactionService = TransactionService(transactionRepository)

    @Test
    fun `test createExportDraft throws ValidationException when duplicate product and batch in items`() {
        val request = CreateExportTransactionRequest(
            warehouseId = 1,
            subtype = "SALE",
            items = listOf(
                ExportTransactionItemRequest(productId = 1, batchCode = "LO001", quantity = BigDecimal("10")),
                ExportTransactionItemRequest(productId = 1, batchCode = "LO001", quantity = BigDecimal("5"))
            )
        )

        assertThrows<ValidationException> {
            runBlocking {
                transactionService.createExportDraft(1, request)
            }
        }
    }

    @Test
    fun `test createExportDraft throws ValidationException when item unit price is negative`() {
        val request = CreateExportTransactionRequest(
            warehouseId = 1,
            subtype = "SALE",
            items = listOf(
                ExportTransactionItemRequest(productId = 1, quantity = BigDecimal("10"), unitPrice = BigDecimal("-1000"))
            )
        )

        assertThrows<ValidationException> {
            runBlocking {
                transactionService.createExportDraft(1, request)
            }
        }
    }

    @Test
    fun `test createExportDraft throws ValidationException when item productId is zero`() {
        val request = CreateExportTransactionRequest(
            warehouseId = 1,
            subtype = "SALE",
            items = listOf(
                ExportTransactionItemRequest(productId = 0, quantity = BigDecimal("10"))
            )
        )

        assertThrows<ValidationException> {
            runBlocking {
                transactionService.createExportDraft(1, request)
            }
        }
    }

    @Test
    fun `test createExportDraft rejects fractional quantity`() {
        val request = CreateExportTransactionRequest(
            warehouseId = 1,
            subtype = "SALE",
            items = listOf(
                ExportTransactionItemRequest(productId = 1, quantity = BigDecimal("1.5"))
            )
        )

        assertThrows<ValidationException> {
            runBlocking {
                transactionService.createExportDraft(1, request)
            }
        }
    }
}
