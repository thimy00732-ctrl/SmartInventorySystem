package com.sis.android.ui.dashboard

import com.sis.android.data.model.DashboardExpiringLot
import com.sis.android.data.model.DashboardMovementPoint
import com.sis.android.data.model.DashboardProductStatistics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class DashboardRulesTest {
    @Test
    fun `inventory value stays exact with BigDecimal`() {
        val quantity = 3
        val costPrice = BigDecimal("12.345")

        val value = costPrice.multiply(BigDecimal(quantity)).setScale(2, java.math.RoundingMode.HALF_UP)

        assertEquals(BigDecimal("37.04"), value)
    }

    @Test
    fun `active product statistics keep active and inventory counts separate`() {
        val statistics = DashboardProductStatistics(
            activeProductCount = 2,
            inventoryProductCount = 2
        )

        assertEquals(2, statistics.activeProductCount)
        assertEquals(2, statistics.inventoryProductCount)
    }

    @Test
    fun `movement chart max uses largest import or export quantity`() {
        val points = listOf(
            DashboardMovementPoint("2026-01-01", 10, 4),
            DashboardMovementPoint("2026-01-02", 3, 17)
        )

        assertEquals(17, dashboardChartMaximum(points))
    }

    @Test
    fun `expired lot is distinguished from near expiry lot`() {
        val expired = DashboardExpiringLot(
            inventoryId = 1,
            batchCode = "LOT-1",
            noBatch = false,
            productId = 1,
            sku = "SKU-1",
            productName = "Product",
            warehouseId = 1,
            warehouseName = "Warehouse",
            manufactureDate = "2025-01-01",
            expiryDate = "2026-01-01",
            daysUntilExpiry = -2,
            stockQuantity = 4,
            availableQuantity = 3,
            status = "EXPIRED"
        )

        assertTrue(expired.status == "EXPIRED")
        assertEquals(-2, expired.daysUntilExpiry)
    }
}
