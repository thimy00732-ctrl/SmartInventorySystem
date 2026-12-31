package com.sis.backend.service

import com.sis.backend.dto.*
import com.sis.backend.exception.ValidationException
import com.sis.backend.repository.DashboardRepository
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class DashboardServiceTest {
    private val repository = mockk<DashboardRepository>()

    @BeforeEach
    fun stubTransactionStatistics() {
        every {
            repository.getTransactionStatistics(any(), any(), any(), any())
        } returns emptyTransactionStatistics()
    }

    @Test
    fun `staff dashboard omits inventory value`() = runBlocking {
        every { repository.getFilterOptions() } returns DashboardFiltersResponse(emptyList(), emptyList())
        every { repository.getKpis(any(), any(), any()) } returns emptyKpis()
        every { repository.getMovementSeries(any(), any(), any(), any()) } returns emptyList()
        every { repository.getWarehouseMovementSeries(any(), any(), any(), any()) } returns emptyList()
        every { repository.getTopMovingProducts(any(), any(), any(), any()) } returns emptyList()
        every { repository.getLowStockProducts(any(), any()) } returns emptyList()
        every { repository.getOverStockProducts(any(), any(), any()) } returns emptyList()
        every { repository.getExpiringLots(any(), any(), any()) } returns emptyList()

        val response = DashboardService(repository).getDashboard(
            warehouseId = null,
            categoryId = null,
            fromDate = null,
            toDate = null,
            includeInventoryValue = false
        )

        assertNull(response.inventoryValue)
        verify(exactly = 0) { repository.getInventoryValue(any(), any()) }
    }

    @Test
    fun `admin dashboard includes inventory value`() = runBlocking {
        every { repository.getFilterOptions() } returns DashboardFiltersResponse(emptyList(), emptyList())
        every { repository.getKpis(any(), any(), any()) } returns emptyKpis()
        every { repository.getMovementSeries(any(), any(), any(), any()) } returns emptyList()
        every { repository.getWarehouseMovementSeries(any(), any(), any(), any()) } returns emptyList()
        every { repository.getTopMovingProducts(any(), any(), any(), any()) } returns emptyList()
        every { repository.getLowStockProducts(any(), any()) } returns emptyList()
        every { repository.getOverStockProducts(any(), any(), any()) } returns emptyList()
        every { repository.getExpiringLots(any(), any(), any()) } returns emptyList()
        every { repository.getInventoryValue(any(), any()) } returns
            DashboardInventoryValueResponse(BigDecimal("125000.00"), 20, 2)

        val response = DashboardService(repository).getDashboard(
            warehouseId = null,
            categoryId = null,
            fromDate = null,
            toDate = null,
            includeInventoryValue = true
        )

        assertEquals(BigDecimal("125000.00"), response.inventoryValue?.totalValue)
    }

    @Test
    fun `dashboard passes warehouse and category filters to inventory value`() = runBlocking {
        every { repository.getFilterOptions() } returns DashboardFiltersResponse(emptyList(), emptyList())
        every { repository.getKpis(any(), any(), any()) } returns emptyKpis()
        every { repository.getMovementSeries(any(), any(), any(), any()) } returns emptyList()
        every { repository.getWarehouseMovementSeries(any(), any(), any(), any()) } returns emptyList()
        every { repository.getTopMovingProducts(any(), any(), any(), any()) } returns emptyList()
        every { repository.getLowStockProducts(any(), any()) } returns emptyList()
        every { repository.getOverStockProducts(any(), any(), any()) } returns emptyList()
        every { repository.getExpiringLots(any(), any(), any()) } returns emptyList()
        every {
            repository.getInventoryValue(301L, 20L)
        } returns DashboardInventoryValueResponse(BigDecimal("125000.00"), 10, 1)

        val response = DashboardService(repository).getDashboard(
            warehouseId = 301L,
            categoryId = 20L,
            fromDate = null,
            toDate = null,
            includeInventoryValue = true
        )

        assertEquals(BigDecimal("125000.00"), response.inventoryValue?.totalValue)
        verify(exactly = 1) { repository.getInventoryValue(301L, 20L) }
    }

    @Test
    fun `dashboard passes selected filters and inclusive dates to transaction statistics`() = runBlocking {
        val fromDate = LocalDate.of(2026, 12, 1)
        val toDate = LocalDate.of(2026, 12, 3)
        val toExclusive = toDate.plusDays(1)
        every { repository.getFilterOptions() } returns DashboardFiltersResponse(emptyList(), emptyList())
        every { repository.getKpis(301L, 20L, 30) } returns emptyKpis()
        every { repository.getMovementSeries(301L, 20L, fromDate, toExclusive) } returns emptyList()
        every { repository.getTransactionStatistics(301L, 20L, fromDate, toExclusive) } returns
            DashboardTransactionStatisticsResponse(2, 20, 1, 7)
        every { repository.getWarehouseMovementSeries(301L, 20L, fromDate, toExclusive) } returns emptyList()
        every { repository.getTopMovingProducts(301L, 20L, fromDate, toExclusive) } returns emptyList()
        every { repository.getLowStockProducts(301L, 20L) } returns emptyList()
        every { repository.getOverStockProducts(301L, 20L, false) } returns emptyList()
        every { repository.getExpiringLots(301L, 20L, 30) } returns emptyList()

        val response = DashboardService(repository).getDashboard(
            warehouseId = 301L,
            categoryId = 20L,
            fromDate = fromDate,
            toDate = toDate,
            includeInventoryValue = false
        )

        assertEquals(2, response.transactionStatistics.importSlipCount)
        assertEquals(20, response.transactionStatistics.importQuantity)
        assertEquals(1, response.transactionStatistics.exportSlipCount)
        assertEquals(7, response.transactionStatistics.exportQuantity)
        verify(exactly = 1) {
            repository.getTransactionStatistics(301L, 20L, fromDate, toExclusive)
        }
        verify(exactly = 1) { repository.getMovementSeries(301L, 20L, fromDate, toExclusive) }
        verify(exactly = 1) {
            repository.getWarehouseMovementSeries(301L, 20L, fromDate, toExclusive)
        }
        verify(exactly = 1) { repository.getTopMovingProducts(301L, 20L, fromDate, toExclusive) }
    }

    @Test
    fun `dashboard passes warehouse and category filters to low stock products`() = runBlocking {
        every { repository.getFilterOptions() } returns DashboardFiltersResponse(emptyList(), emptyList())
        every { repository.getKpis(any(), any(), any()) } returns emptyKpis()
        every { repository.getMovementSeries(any(), any(), any(), any()) } returns emptyList()
        every { repository.getWarehouseMovementSeries(any(), any(), any(), any()) } returns emptyList()
        every { repository.getTopMovingProducts(any(), any(), any(), any()) } returns emptyList()
        every { repository.getLowStockProducts(301L, 20L) } returns emptyList()
        every { repository.getOverStockProducts(any(), any(), any()) } returns emptyList()
        every { repository.getExpiringLots(any(), any(), any()) } returns emptyList()

        DashboardService(repository).getDashboard(
            warehouseId = 301L,
            categoryId = 20L,
            fromDate = null,
            toDate = null,
            includeInventoryValue = false
        )

        verify(exactly = 1) { repository.getLowStockProducts(301L, 20L) }
    }

    @Test
    fun `dashboard passes warehouse and category filters to overstock products`() = runBlocking {
        every { repository.getFilterOptions() } returns DashboardFiltersResponse(emptyList(), emptyList())
        every { repository.getKpis(any(), any(), any()) } returns emptyKpis()
        every { repository.getMovementSeries(any(), any(), any(), any()) } returns emptyList()
        every { repository.getWarehouseMovementSeries(any(), any(), any(), any()) } returns emptyList()
        every { repository.getTopMovingProducts(any(), any(), any(), any()) } returns emptyList()
        every { repository.getLowStockProducts(any(), any()) } returns emptyList()
        every { repository.getOverStockProducts(301L, 20L, true) } returns emptyList()
        every { repository.getExpiringLots(any(), any(), any()) } returns emptyList()
        every { repository.getInventoryValue(301L, 20L) } returns
            DashboardInventoryValueResponse(BigDecimal("125000.00"), 10, 1)

        DashboardService(repository).getDashboard(
            warehouseId = 301L,
            categoryId = 20L,
            fromDate = null,
            toDate = null,
            includeInventoryValue = true
        )

        verify(exactly = 1) { repository.getOverStockProducts(301L, 20L, true) }
    }

    @Test
    fun `invalid date range is rejected`() {
        assertFailsWith<ValidationException> {
            runBlocking {
                DashboardService(repository).getDashboard(
                    warehouseId = null,
                    categoryId = null,
                    fromDate = LocalDate.of(2026, 2, 2),
                    toDate = LocalDate.of(2026, 2, 1),
                    includeInventoryValue = false
                )
            }
        }
    }

    @Test
    fun `empty dashboard keeps all collections empty`() = runBlocking {
        every { repository.getFilterOptions() } returns DashboardFiltersResponse(emptyList(), emptyList())
        every { repository.getKpis(any(), any(), any()) } returns emptyKpis()
        every { repository.getMovementSeries(any(), any(), any(), any()) } returns emptyList()
        every { repository.getWarehouseMovementSeries(any(), any(), any(), any()) } returns emptyList()
        every { repository.getTopMovingProducts(any(), any(), any(), any()) } returns emptyList()
        every { repository.getLowStockProducts(any(), any()) } returns emptyList()
        every { repository.getOverStockProducts(any(), any(), any()) } returns emptyList()
        every { repository.getExpiringLots(any(), any(), any()) } returns emptyList()

        val response = DashboardService(repository).getDashboard(
            warehouseId = null,
            categoryId = null,
            fromDate = LocalDate.of(2026, 1, 1),
            toDate = LocalDate.of(2026, 1, 2),
            includeInventoryValue = false
        )

        assertEquals(2, response.movementSeries.size)
        assertEquals(0, response.topMovingProducts.size)
        assertEquals(0, response.lowStockProducts.size)
        assertEquals(0, response.overStockProducts.size)
        assertEquals(0, response.expiringLots.size)
    }

    private fun emptyKpis() = DashboardKpisResponse(0, 0, 0, 0, 0, 0, 0, 0, 30)

    private fun emptyTransactionStatistics() = DashboardTransactionStatisticsResponse(0, 0, 0, 0)
}
