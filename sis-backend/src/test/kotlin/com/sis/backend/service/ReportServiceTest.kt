package com.sis.backend.service

import com.sis.backend.dto.ReportFilter
import com.sis.backend.repository.ReportRepository
import com.sis.backend.dto.ImportReportRow
import java.math.BigDecimal
import io.mockk.mockk
import io.mockk.verify
import io.mockk.every
import org.junit.jupiter.api.assertThrows
import kotlin.test.Test
import kotlin.test.assertEquals

class ReportServiceTest {
    private val repository = mockk<ReportRepository>(relaxed = true)
    private val service = ReportService(repository)

    @Test
    fun `rejects invalid date range`() {
        val exception = assertThrows<IllegalArgumentException> {
            service.validateAndNormalize(
                ReportFilter(fromDate = "2026-12-31", toDate = "2026-12-01")
            )
        }
        assertEquals("fromDate không được lớn hơn toDate.", exception.message)
    }

    @Test
    fun `rejects invalid date format`() {
        val exception = assertThrows<IllegalArgumentException> {
            service.validateAndNormalize(ReportFilter(fromDate = "31-12-2026"))
        }
        assertEquals("fromDate phải có định dạng YYYY-MM-DD.", exception.message)
    }

    @Test
    fun `normalizes valid dates`() {
        val result = service.validateAndNormalize(
            ReportFilter(
                fromDate = "2026-12-01",
                toDate = "2026-12-31",
                expiryFrom = "2027-01-01",
                expiryTo = "2027-02-01",
                expiringDays = 45
            )
        )

        assertEquals("2026-12-01", result.fromDate)
        assertEquals("2026-12-31", result.toDate)
        assertEquals("2027-01-01", result.expiryFrom)
        assertEquals("2027-02-01", result.expiryTo)
        assertEquals(45, result.expiringDays)
    }

    @Test
    fun `export uses shared no-pagination repository method`() {
        val filter = ReportFilter(categoryId = 3)
        service.importsAll(filter)
        verify { repository.importsAll(match { it.categoryId == 3L }) }
    }

    @Test
    fun `export result is not truncated to a display page`() {
        val filter = ReportFilter(warehouseId = 2, fromDate = "2026-12-01", toDate = "2026-12-31")
        val rows = (1..250).map { id ->
            ImportReportRow(
                transactionId = id.toLong(),
                completedAt = "2026-12-12T10:00:00",
                warehouseName = "Warehouse",
                supplierId = 3,
                supplierName = "Supplier",
                performerName = "Staff",
                approverName = "Admin",
                sku = "SKU-$id",
                productName = "Product $id",
                batchCode = "LOT-$id",
                expiryDate = null,
                quantity = 1,
                unitPrice = BigDecimal.ONE,
                lineTotal = BigDecimal.ONE
            )
        }
        every { repository.importsAll(any()) } returns rows

        val result = service.importsAll(filter)

        assertEquals(250, result.size)
        verify {
            repository.importsAll(
                match {
                    it.warehouseId == 2L &&
                        it.fromDate == "2026-12-01" &&
                        it.toDate == "2026-12-31"
                }
            )
        }
    }

    @Test
    fun `all six report exports use their unpaged repository methods`() {
        val filter = ReportFilter(productId = 10)

        service.inventorySummaryAll(filter)
        service.importsAll(filter)
        service.exportsAll(filter)
        service.movementsAll(filter)
        service.expiringAll(filter)
        service.stocktakeAll(filter)

        verify { repository.inventorySummaryAll(match { it.productId == 10L }) }
        verify { repository.importsAll(match { it.productId == 10L }) }
        verify { repository.exportsAll(match { it.productId == 10L }) }
        verify { repository.movementsAll(match { it.productId == 10L }) }
        verify { repository.expiringAll(match { it.productId == 10L }) }
        verify { repository.stocktakeAll(match { it.productId == 10L }) }
    }

    @Test
    fun `rejects invalid expiry range and expiring days`() {
        assertThrows<IllegalArgumentException> {
            service.validateAndNormalize(
                ReportFilter(expiryFrom = "2027-02-01", expiryTo = "2027-01-01")
            )
        }
        assertThrows<IllegalArgumentException> {
            service.validateAndNormalize(ReportFilter(expiringDays = 0))
        }
    }
}
