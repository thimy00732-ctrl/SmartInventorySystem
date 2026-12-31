package com.sis.backend.service

import com.sis.backend.dto.ExportTransactionItemRequest
import com.sis.backend.dto.TransactionDetailResponse
import com.sis.backend.dto.UpdateExportTransactionRequest
import com.sis.backend.exception.ValidationException
import com.sis.backend.repository.TransactionRepository
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.math.BigDecimal

class StockOutUpdateDraftServiceTest {

    private val transactionRepository = mockk<TransactionRepository>(relaxed = true)
    private val transactionService = TransactionService(transactionRepository)

    @Test
    fun `test updateExportDraft throws ValidationException when transaction is not DRAFT`() {
        val transactionId = 1L
        val mockCompletedDetail = mockk<TransactionDetailResponse>(relaxed = true)
        every { mockCompletedDetail.status } returns "COMPLETED"
        every { transactionRepository.getTransactionDetail(transactionId) } returns mockCompletedDetail

        val request = UpdateExportTransactionRequest(
            warehouseId = 1,
            subtype = "SALE",
            items = listOf(
                ExportTransactionItemRequest(productId = 1, quantity = BigDecimal("10"))
            )
        )

        assertThrows<ValidationException> {
            runBlocking {
                transactionService.updateExportDraft(transactionId, 1, request)
            }
        }
    }

    @Test
    fun `test updateExportDraft passes when transaction is DRAFT`() {
        val transactionId = 1L
        val mockDraftDetail = mockk<TransactionDetailResponse>(relaxed = true)
        every { mockDraftDetail.status } returns "DRAFT"
        every { transactionRepository.getTransactionDetail(transactionId) } returns mockDraftDetail
        every { transactionRepository.getAvailableQuantity(any(), any(), any()) } returns BigDecimal("100")

        val request = UpdateExportTransactionRequest(
            warehouseId = 1,
            subtype = "SALE",
            items = listOf(
                ExportTransactionItemRequest(productId = 1, quantity = BigDecimal("10"))
            )
        )

        runBlocking {
            transactionService.updateExportDraft(transactionId, 1, request)
        }
    }
}
