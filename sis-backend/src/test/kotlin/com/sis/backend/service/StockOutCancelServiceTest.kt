package com.sis.backend.service

import com.sis.backend.dto.TransactionDetailResponse
import com.sis.backend.exception.ValidationException
import com.sis.backend.repository.TransactionRepository
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class StockOutCancelServiceTest {

    private val transactionRepository = mockk<TransactionRepository>(relaxed = true)
    private val transactionService = TransactionService(transactionRepository)

    @Test
    fun `test cancelExport throws ValidationException when cancellationReason is blank`() {
        val transactionId = 1L

        assertThrows<ValidationException> {
            runBlocking {
                transactionService.cancelExport(transactionId, 1, "")
            }
        }
    }

    @Test
    fun `test cancelExport throws ValidationException when transaction is in COMPLETED status`() {
        val transactionId = 1L
        val mockCompletedDetail = mockk<TransactionDetailResponse>(relaxed = true)
        every { mockCompletedDetail.status } returns "COMPLETED"
        every { transactionRepository.getTransactionDetail(transactionId) } returns mockCompletedDetail

        assertThrows<ValidationException> {
            runBlocking {
                transactionService.cancelExport(transactionId, 1, "Hủy do nhập sai thông tin")
            }
        }
    }

    @Test
    fun `test cancelExport passes when transaction is DRAFT`() {
        val transactionId = 1L
        val mockDraftDetail = mockk<TransactionDetailResponse>(relaxed = true)
        every { mockDraftDetail.status } returns "DRAFT"
        every { transactionRepository.getTransactionDetail(transactionId) } returns mockDraftDetail

        runBlocking {
            transactionService.cancelExport(transactionId, 1, "Hủy phiếu xuất DRAFT")
        }
    }

    @Test
    fun `test cancelExport passes when transaction is PENDING`() {
        val transactionId = 1L
        val mockPendingDetail = mockk<TransactionDetailResponse>(relaxed = true)
        every { mockPendingDetail.status } returns "PENDING"
        every { transactionRepository.getTransactionDetail(transactionId) } returns mockPendingDetail

        runBlocking {
            transactionService.cancelExport(transactionId, 1, "Hủy phiếu xuất PENDING")
        }
    }
}
