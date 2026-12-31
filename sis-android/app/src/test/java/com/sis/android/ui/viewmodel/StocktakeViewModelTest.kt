package com.sis.android.ui.viewmodel

import com.sis.android.data.model.Stocktake
import com.sis.android.data.model.StocktakeCandidate
import com.sis.android.data.model.StocktakeItem
import com.sis.android.data.model.StocktakePageResponse
import com.sis.android.data.model.StocktakeScanResponse
import com.sis.android.data.model.WarehouseOption
import com.sis.android.data.repository.StocktakeRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StocktakeViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repository = mockk<StocktakeRepository>()
    private lateinit var viewModel: StocktakeViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        viewModel = StocktakeViewModel(repository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `loading history forwards filters and normalizes empty page count`() = runTest(dispatcher) {
        coEvery { repository.getStocktakes(4L, "COMPLETED", 3) } returns
            StocktakePageResponse(emptyList(), page = 3, size = 10, totalItems = 0, totalPages = 0)

        viewModel.loadStocktakes(warehouseId = 4L, status = "COMPLETED", page = 3)
        advanceUntilIdle()

        assertFalse(viewModel.listState.value.isLoading)
        assertEquals(3, viewModel.listState.value.page)
        assertEquals(1, viewModel.listState.value.totalPages)
        assertEquals(0L, viewModel.listState.value.totalItems)
        coVerify(exactly = 1) { repository.getStocktakes(4L, "COMPLETED", 3) }
    }

    @Test
    fun `loading warehouse detail and candidates populates their states`() = runTest(dispatcher) {
        val warehouses = listOf(WarehouseOption(2L, "Kho A"))
        val candidates = listOf(candidate(batch = "LOT-1"))
        coEvery { repository.getWarehouses() } returns warehouses
        coEvery { repository.getStocktake(21L) } returns stocktake(id = 21L)
        coEvery { repository.getCandidates(21L) } returns candidates

        viewModel.loadWarehouses()
        viewModel.loadStocktake(21L)
        viewModel.loadCandidates(21L)
        advanceUntilIdle()

        assertEquals(warehouses, viewModel.listState.value.warehouses)
        assertEquals(stocktake(id = 21L), viewModel.detailState.value.stocktake)
        assertEquals(candidates, viewModel.detailState.value.candidates)
        assertFalse(viewModel.listState.value.isLoadingWarehouses)
        assertFalse(viewModel.detailState.value.isLoading)
        assertFalse(viewModel.detailState.value.isLoadingCandidates)
    }

    @Test
    fun `loading failures are surfaced in the matching list and detail states`() = runTest(dispatcher) {
        coEvery { repository.getWarehouses() } throws IllegalStateException("Warehouse error")
        coEvery { repository.getStocktakes(null, null, 1) } throws IllegalStateException("History error")
        coEvery { repository.getStocktake(21L) } throws IllegalStateException("Detail error")
        coEvery { repository.getCandidates(21L) } throws IllegalStateException("Candidate error")

        viewModel.loadWarehouses()
        viewModel.loadStocktakes()
        viewModel.loadStocktake(21L)
        viewModel.loadCandidates(21L)
        advanceUntilIdle()

        assertEquals("Warehouse error", viewModel.listState.value.warehouseErrorMessage)
        assertEquals("History error", viewModel.listState.value.errorMessage)
        assertEquals("Detail error", viewModel.detailState.value.errorMessage)
        assertEquals("Candidate error", viewModel.detailState.value.candidateErrorMessage)
        assertFalse(viewModel.listState.value.isLoadingWarehouses)
        assertFalse(viewModel.listState.value.isLoading)
        assertFalse(viewModel.detailState.value.isLoading)
        assertFalse(viewModel.detailState.value.isLoadingCandidates)
    }

    @Test
    fun `creating stocktake emits open event and refreshes history`() = runTest(dispatcher) {
        coEvery { repository.createStocktake(2L, "Weekly count") } returns stocktake(id = 21L)
        coEvery { repository.getStocktakes(null, null, 1) } returns emptyPage()
        val event = backgroundScope.async(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.events.first()
        }

        viewModel.createStocktake(2L, "Weekly count")
        advanceUntilIdle()

        assertEquals(StocktakeEvent.OpenStocktake(21L), event.await())
        assertFalse(viewModel.listState.value.isCreating)
        coVerify(exactly = 1) { repository.createStocktake(2L, "Weekly count") }
        coVerify(exactly = 1) { repository.getStocktakes(null, null, 1) }
    }

    @Test
    fun `create and scan failures are shown and clear messages resets them`() = runTest(dispatcher) {
        coEvery { repository.createStocktake(2L, "Count") } throws IllegalStateException("Create error")
        coEvery { repository.scan(21L, "BAD", null) } throws IllegalArgumentException("Scan error")

        viewModel.createStocktake(2L, "Count")
        advanceUntilIdle()
        viewModel.scanCode(21L, "BAD")
        advanceUntilIdle()

        assertEquals("Create error", viewModel.listState.value.createErrorMessage)
        assertEquals("Scan error", viewModel.detailState.value.actionErrorMessage)
        assertFalse(viewModel.listState.value.isCreating)
        assertFalse(viewModel.detailState.value.isRunningAction)

        viewModel.clearMessages()

        assertEquals(null, viewModel.listState.value.createErrorMessage)
        assertEquals(null, viewModel.detailState.value.actionErrorMessage)
    }

    @Test
    fun `adding a listed candidate refreshes detail and reports success`() = runTest(dispatcher) {
        val selected = candidate(batch = "LOT-1")
        coEvery { repository.addItem(21L, 3L, "LOT-1") } returns item()
        coEvery { repository.getStocktake(21L) } returns stocktake(id = 21L)
        coEvery { repository.getStocktakes(null, null, 1) } returns emptyPage()

        viewModel.addCandidate(21L, selected)
        advanceUntilIdle()

        assertEquals("Đã thêm sản phẩm vào phiếu.", viewModel.detailState.value.successMessage)
        assertEquals(stocktake(id = 21L), viewModel.detailState.value.stocktake)
        coVerify(exactly = 1) { repository.addItem(21L, 3L, "LOT-1") }
    }

    @Test
    fun `scan with batch choices exposes candidates without refreshing detail`() = runTest(dispatcher) {
        val candidates = listOf(candidate(batch = "LOT-1"), candidate(batch = "LOT-2"))
        coEvery { repository.scan(21L, "SKU-1", null) } returns
            StocktakeScanResponse(candidates = candidates)

        viewModel.scanCode(21L, "SKU-1")
        advanceUntilIdle()

        assertEquals(candidates, viewModel.detailState.value.pendingCandidates)
        assertFalse(viewModel.detailState.value.isRunningAction)
        assertEquals(null, viewModel.detailState.value.actionErrorMessage)
        coVerify(exactly = 1) { repository.scan(21L, "SKU-1", null) }
        coVerify(exactly = 0) { repository.getStocktake(any()) }
    }

    @Test
    fun `scanning selected batch adds it and refreshes detail`() = runTest(dispatcher) {
        coEvery { repository.scan(21L, "1234567890", "LOT-1") } returns
            StocktakeScanResponse(addedItem = item())
        coEvery { repository.getStocktake(21L) } returns stocktake(id = 21L)
        coEvery { repository.getStocktakes(null, null, 1) } returns emptyPage()

        viewModel.scanCode(21L, "1234567890", "LOT-1")
        advanceUntilIdle()

        assertEquals(stocktake(id = 21L), viewModel.detailState.value.stocktake)
        assertEquals("Đã quét và thêm sản phẩm vào phiếu.", viewModel.detailState.value.successMessage)
        assertFalse(viewModel.detailState.value.isRunningAction)
        coVerify(exactly = 1) { repository.scan(21L, "1234567890", "LOT-1") }
        coVerify(exactly = 1) { repository.getStocktake(21L) }
    }

    @Test
    fun `scan failure is surfaced in detail state`() = runTest(dispatcher) {
        coEvery { repository.scan(21L, "BAD-CODE", null) } throws
            IllegalArgumentException("Không tìm thấy mã sản phẩm.")

        viewModel.scanCode(21L, "BAD-CODE")
        advanceUntilIdle()

        assertEquals("Không tìm thấy mã sản phẩm.", viewModel.detailState.value.actionErrorMessage)
        assertFalse(viewModel.detailState.value.isRunningAction)
        assertTrue(viewModel.detailState.value.pendingCandidates.isEmpty())
    }

    @Test
    fun `selecting scanned candidate adds its product and clears pending choices`() = runTest(dispatcher) {
        val selected = candidate(batch = "LOT-2")
        coEvery { repository.scan(21L, "SKU-1", null) } returns
            StocktakeScanResponse(candidates = listOf(candidate("LOT-1"), selected))
        coEvery { repository.addItem(21L, 3L, "LOT-2") } returns item()
        coEvery { repository.getStocktake(21L) } returns stocktake(id = 21L)
        coEvery { repository.getStocktakes(null, null, 1) } returns emptyPage()

        viewModel.scanCode(21L, "SKU-1")
        advanceUntilIdle()
        assertEquals(listOf(candidate("LOT-1"), selected), viewModel.detailState.value.pendingCandidates)

        viewModel.addScannedCandidate(21L, selected)
        advanceUntilIdle()

        assertTrue(viewModel.detailState.value.pendingCandidates.isEmpty())
        assertEquals("Đã thêm lô LOT-2 vào phiếu.", viewModel.detailState.value.successMessage)
        coVerify(exactly = 1) { repository.addItem(21L, 3L, "LOT-2") }
    }

    @Test
    fun `dismissing scanned candidates clears the pending selection`() = runTest(dispatcher) {
        coEvery { repository.scan(21L, "SKU-1", null) } returns
            StocktakeScanResponse(candidates = listOf(candidate("LOT-1"), candidate("LOT-2")))

        viewModel.scanCode(21L, "SKU-1")
        advanceUntilIdle()
        assertEquals(2, viewModel.detailState.value.pendingCandidates.size)

        viewModel.dismissPendingCandidates()

        assertTrue(viewModel.detailState.value.pendingCandidates.isEmpty())
    }

    @Test
    fun `recording count refreshes detail and reports success`() = runTest(dispatcher) {
        coEvery { repository.recordCount(21L, 7L, 0) } returns item(actual = 0, difference = -5)
        coEvery { repository.getStocktake(21L) } returns stocktake(id = 21L)
        coEvery { repository.getStocktakes(null, null, 1) } returns emptyPage()

        viewModel.recordCount(21L, 7L, 0)
        advanceUntilIdle()

        assertEquals("Đã lưu số lượng thực tế.", viewModel.detailState.value.successMessage)
        assertEquals(stocktake(id = 21L), viewModel.detailState.value.stocktake)
        coVerify(exactly = 1) { repository.recordCount(21L, 7L, 0) }
    }

    @Test
    fun `workflow actions call repository and expose refreshed status`() = runTest(dispatcher) {
        coEvery { repository.submit(21L) } returns mockk()
        coEvery { repository.approve(21L) } returns mockk()
        coEvery { repository.reject(21L, "Recount required") } returns mockk()
        coEvery { repository.apply(21L) } returns mockk()
        coEvery { repository.getStocktake(21L) } returns stocktake(id = 21L)
        coEvery { repository.getStocktakes(null, null, 1) } returns emptyPage()

        viewModel.submit(21L)
        advanceUntilIdle()
        assertEquals("Phiếu đã được gửi chờ duyệt.", viewModel.detailState.value.successMessage)

        viewModel.approve(21L)
        advanceUntilIdle()
        assertEquals("Đã duyệt phiếu kiểm kê.", viewModel.detailState.value.successMessage)

        viewModel.reject(21L, "Recount required")
        advanceUntilIdle()
        assertEquals("Đã từ chối phiếu kiểm kê.", viewModel.detailState.value.successMessage)

        viewModel.apply(21L)
        advanceUntilIdle()
        assertEquals("Đã áp dụng chênh lệch vào tồn kho.", viewModel.detailState.value.successMessage)

        coVerify(exactly = 1) { repository.submit(21L) }
        coVerify(exactly = 1) { repository.approve(21L) }
        coVerify(exactly = 1) { repository.reject(21L, "Recount required") }
        coVerify(exactly = 1) { repository.apply(21L) }
    }

    private fun emptyPage() = StocktakePageResponse(
        items = emptyList(),
        page = 1,
        size = 10,
        totalItems = 0,
        totalPages = 0
    )

    private fun stocktake(id: Long) = Stocktake(
        transactionId = id,
        warehouseId = 2L,
        warehouseName = "Kho A",
        status = "DRAFT",
        note = null,
        rejectionReason = null,
        createdById = 5L,
        createdByName = "Staff",
        approvedById = null,
        approvedByName = null,
        createdAt = "2026-12-12T10:00:00",
        submittedAt = null,
        approvedAt = null,
        completedAt = null,
        details = emptyList(),
        adjustmentTransactionIds = emptyList()
    )

    private fun candidate(batch: String) = StocktakeCandidate(
        productId = 3L,
        sku = "SKU-1",
        barcode = "1234567890",
        productName = "Product",
        unit = "Box",
        inventoryId = batch.hashCode().toLong(),
        batchCode = batch,
        manufactureDate = null,
        expiryDate = null,
        systemQuantity = 5,
        reservedQuantity = 0
    )

    private fun item(actual: Int? = null, difference: Int? = null) = StocktakeItem(
        detailId = 7L,
        productId = 3L,
        sku = "SKU-1",
        barcode = "1234567890",
        productName = "Product",
        unit = "Box",
        inventoryId = 4L,
        batchCode = "LOT-1",
        manufactureDate = null,
        expiryDate = null,
        systemQuantity = 5,
        actualQuantity = actual,
        differenceQuantity = difference,
        reservedQuantity = 0
    )
}
