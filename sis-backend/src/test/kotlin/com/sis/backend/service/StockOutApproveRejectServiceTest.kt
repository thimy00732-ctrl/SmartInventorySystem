package com.sis.backend.service

import com.sis.backend.dto.TransactionDetailResponse
import com.sis.backend.exception.ValidationException
import com.sis.backend.repository.TransactionRepository
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class StockOutApproveRejectServiceTest {

    private val transactionRepository = mockk<TransactionRepository>(relaxed = true)
    private val transactionService = TransactionService(transactionRepository)

    @Test
    fun `test approveExport throws ValidationException when transaction is not PENDING`() {
        val transactionId = 1L
        val mockDraftDetail = mockk<TransactionDetailResponse>(relaxed = true)
        every { mockDraftDetail.status } returns "DRAFT"
        every { transactionRepository.getTransactionDetail(transactionId) } returns mockDraftDetail

        assertThrows<ValidationException> {
            runBlocking {
                transactionService.approveExport(transactionId, 1)
            }
        }
    }

    @Test
    fun `test approveExport passes when status is PENDING`() {
        val transactionId = 1L
        val mockPendingDetail = mockk<TransactionDetailResponse>(relaxed = true)
        every { mockPendingDetail.status } returns "PENDING"
        every { transactionRepository.getTransactionDetail(transactionId) } returns mockPendingDetail

        runBlocking {
            transactionService.approveExport(transactionId, 1)
        }
    }

    @Test
    fun `test rejectExport throws ValidationException when rejectionReason is blank`() {
        val transactionId = 1L

        assertThrows<ValidationException> {
            runBlocking {
                transactionService.rejectExport(transactionId, 1, "")
            }
        }
    }

    @Test
    fun `test rejectExport passes when status is PENDING and rejectionReason is valid`() {
        val transactionId = 1L
        val mockPendingDetail = mockk<TransactionDetailResponse>(relaxed = true)
        every { mockPendingDetail.status } returns "PENDING"
        every { transactionRepository.getTransactionDetail(transactionId) } returns mockPendingDetail

        runBlocking {
            transactionService.rejectExport(transactionId, 1, "Không đủ số lượng thực tế trong kho")
        }
    }
}
