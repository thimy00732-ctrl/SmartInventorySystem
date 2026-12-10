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

class ExportTransactionServiceTest {

    private val transactionRepository = mockk<TransactionRepository>(relaxed = true)
    private val transactionService = TransactionService(transactionRepository)

    @Test
    fun `test createExportDraft throws ValidationException when warehouseId is invalid`() {
        val request = CreateExportTransactionRequest(
            warehouseId = 0,
            subtype = "SALE",
            items = listOf(
                ExportTransactionItemRequest(
                    productId = 1,
                    quantity = BigDecimal("10")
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
    fun `test createExportDraft throws ValidationException when items list is empty`() {
        val request = CreateExportTransactionRequest(
            warehouseId = 1,
            subtype = "SALE",
            items = emptyList()
        )

        assertThrows<ValidationException> {
            runBlocking {
                transactionService.createExportDraft(1, request)
            }
        }
    }

    @Test
    fun `test createExportDraft throws ValidationException when item quantity is zero or negative`() {
        val request = CreateExportTransactionRequest(
            warehouseId = 1,
            subtype = "SALE",
            items = listOf(
                ExportTransactionItemRequest(
                    productId = 1,
                    quantity = BigDecimal.ZERO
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
    fun `test createExportDraft throws ValidationException when subtype is invalid`() {
        val request = CreateExportTransactionRequest(
            warehouseId = 1,
            subtype = "INVALID_TYPE",
            items = listOf(
                ExportTransactionItemRequest(
                    productId = 1,
                    quantity = BigDecimal("5")
                )
            )
        )

        assertThrows<ValidationException> {
            runBlocking {
                transactionService.createExportDraft(1, request)
            }
        }
    }
}
