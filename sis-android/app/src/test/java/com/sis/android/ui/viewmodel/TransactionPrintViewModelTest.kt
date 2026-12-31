package com.sis.android.ui.viewmodel

import com.sis.android.data.model.TransactionPrintData
import com.sis.android.data.repository.TransactionPrintRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TransactionPrintViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repository = mockk<TransactionPrintRepository>()
    private lateinit var viewModel: TransactionPrintViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        viewModel = TransactionPrintViewModel(repository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `load returns print data for transaction`() = runTest(dispatcher) {
        val printData = transactionPrintData("IMPORT")
        coEvery { repository.getPrintData(42L) } returns printData

        viewModel.load(42L)
        advanceUntilIdle()

        assertEquals(TransactionPrintUiState.Success(printData), viewModel.state.value)
        coVerify(exactly = 1) { repository.getPrintData(42L) }
    }

    @Test
    fun `load exposes repository failure`() = runTest(dispatcher) {
        coEvery { repository.getPrintData(42L) } throws
            IllegalStateException("Không tải được dữ liệu phiếu.")

        viewModel.load(42L)
        advanceUntilIdle()

        assertEquals(
            TransactionPrintUiState.Error("Không tải được dữ liệu phiếu."),
            viewModel.state.value
        )
    }

    private fun transactionPrintData(type: String) = TransactionPrintData(
        transactionId = 42L,
        transactionType = type,
        transactionSubtype = null,
        status = "COMPLETED",
        note = null,
        createdAt = "2026-12-12T10:00:00",
        submittedAt = null,
        approvedAt = null,
        completedAt = "2026-12-12T10:01:00",
        warehouseId = 1L,
        warehouseName = "Kho A",
        supplierId = null,
        supplierName = null,
        createdById = 5L,
        createdByName = "Staff",
        approvedById = 2L,
        approvedByName = "Admin",
        details = emptyList()
    )
}
