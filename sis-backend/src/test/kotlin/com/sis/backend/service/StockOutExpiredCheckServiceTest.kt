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
import java.time.LocalDate

class StockOutExpiredCheckServiceTest {

    private val transactionRepository = mockk<TransactionRepository>(relaxed = true)
    private val transactionService = TransactionService(transactionRepository)

    @Test
    fun `test createExportDraft throws ValidationException when batch is expired and subtype is SALE`() {
        val warehouseId = 1L
        val productId = 1L
        val batchCode = "LO001"

        every { transactionRepository.getAvailableQuantity(warehouseId, productId, batchCode) } returns BigDecimal("100")
        every { transactionRepository.getBatchExpiryDate(warehouseId, productId, batchCode) } returns LocalDate.now().minusDays(10)

        val request = CreateExportTransactionRequest(
            warehouseId = warehouseId,
            subtype = "SALE",
            items = listOf(
                ExportTransactionItemRequest(productId = productId, batchCode = batchCode, quantity = BigDecimal("10"))
            )
        )

        assertThrows<ValidationException> {
            runBlocking {
                transactionService.createExportDraft(1, request)
            }
        }
    }

    @Test
    fun `test createExportDraft passes when batch is expired but subtype is DISPOSAL`() {
        val warehouseId = 1L
        val productId = 1L
        val batchCode = "LO001"

        every { transactionRepository.getAvailableQuantity(warehouseId, productId, batchCode) } returns BigDecimal("100")
        every { transactionRepository.getBatchExpiryDate(warehouseId, productId, batchCode) } returns LocalDate.now().minusDays(10)

        val request = CreateExportTransactionRequest(
            warehouseId = warehouseId,
            subtype = "DISPOSAL",
            note = "Xuất hủy hàng đã hết hạn sử dụng",
            items = listOf(
                ExportTransactionItemRequest(productId = productId, batchCode = batchCode, quantity = BigDecimal("10"))
            )
        )

        runBlocking {
            transactionService.createExportDraft(1, request)
        }
    }
}
