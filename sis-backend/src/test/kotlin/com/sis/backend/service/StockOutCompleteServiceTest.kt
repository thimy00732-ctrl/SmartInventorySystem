package com.sis.backend.service

import com.sis.backend.dto.TransactionDetailResponse
import com.sis.backend.exception.ValidationException
import com.sis.backend.repository.TransactionRepository
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class StockOutCompleteServiceTest {

    private val transactionRepository = mockk<TransactionRepository>(relaxed = true)
    private val transactionService = TransactionService(transactionRepository)

    @Test
    fun `test completeExport throws ValidationException when transaction is in REJECTED status`() {
        val transactionId = 1L
        val mockRejectedDetail = mockk<TransactionDetailResponse>(relaxed = true)
        every { mockRejectedDetail.status } returns "REJECTED"
        every { transactionRepository.getTransactionDetail(transactionId) } returns mockRejectedDetail

        assertThrows<ValidationException> {
            runBlocking {
                transactionService.completeExport(transactionId, 1)
            }
        }
    }

    @Test
    fun `test completeExport passes when status is APPROVED`() {
        val transactionId = 1L
        val mockApprovedDetail = mockk<TransactionDetailResponse>(relaxed = true)
        every { mockApprovedDetail.status } returns "APPROVED"
        every { transactionRepository.getTransactionDetail(transactionId) } returns mockApprovedDetail

        runBlocking {
            transactionService.completeExport(transactionId, 1)
        }
    }
}
