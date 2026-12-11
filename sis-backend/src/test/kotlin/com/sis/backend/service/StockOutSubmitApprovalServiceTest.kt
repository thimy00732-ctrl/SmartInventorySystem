package com.sis.backend.service

import com.sis.backend.dto.TransactionDetailResponse
import com.sis.backend.exception.ValidationException
import com.sis.backend.repository.TransactionRepository
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.math.BigDecimal

class StockOutSubmitApprovalServiceTest {

    private val transactionRepository = mockk<TransactionRepository>(relaxed = true)
    private val transactionService = TransactionService(transactionRepository)

    @Test
    fun `test submitExportForApproval throws ValidationException when transaction is not DRAFT`() {
        val transactionId = 1L
        val mockCompletedDetail = mockk<TransactionDetailResponse>(relaxed = true)
        every { mockCompletedDetail.status } returns "COMPLETED"
        every { transactionRepository.getTransactionDetail(transactionId) } returns mockCompletedDetail

        assertThrows<ValidationException> {
            runBlocking {
                transactionService.submitExportForApproval(transactionId, 1)
            }
        }
    }

    @Test
    fun `test submitExportForApproval passes when status is DRAFT and available quantity is sufficient`() {
        val transactionId = 1L
        val mockDraftDetail = mockk<TransactionDetailResponse>(relaxed = true)
        every { mockDraftDetail.status } returns "DRAFT"
        every { mockDraftDetail.warehouseId } returns 1L
        every { transactionRepository.getTransactionDetail(transactionId) } returns mockDraftDetail
        every { transactionRepository.getAvailableQuantity(any(), any(), any()) } returns BigDecimal("100")

        runBlocking {
            transactionService.submitExportForApproval(transactionId, 1)
        }
    }
}
