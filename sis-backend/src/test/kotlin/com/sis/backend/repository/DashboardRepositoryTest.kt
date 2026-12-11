package com.sis.backend.repository

import com.sis.backend.config.TestDatabaseConfig
import com.sis.backend.fixture.DashboardFixture
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import java.math.BigDecimal
import java.time.LocalDate
import javax.sql.DataSource
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DashboardRepositoryTest {
    private lateinit var dataSource: DataSource
    private lateinit var repository: DashboardRepository

    @BeforeAll
    fun setupAll() {
        dataSource = TestDatabaseConfig.createTestDataSource()
        repository = DashboardRepository(dataSource)
    }

    @BeforeEach
    fun setup() {
        TestDatabaseConfig.cleanupTestData(dataSource)
        DashboardFixture.setupTestData(dataSource)
    }

    @AfterEach
    fun cleanup() {
        TestDatabaseConfig.cleanupTestData(dataSource)
    }

    @Test
    fun `kpis calculate per warehouse and exclude inactive records`() {
        val kpis = repository.getKpis(warehouseId = null, categoryId = null, nearExpiryDays = 30)

        assertEquals(3, kpis.activeProductCount)
        assertEquals(2, kpis.inventoryProductCount)
        assertEquals(2, kpis.lowStockCount)
        assertEquals(1, kpis.overStockCount)
        assertEquals(1, kpis.expiringLotCount)
        assertEquals(5, kpis.expiringProductQuantity)
        assertEquals(0, kpis.expiredLotCount)
    }

    @Test
    fun `active product count is zero when no active products exist`() {
        dataSource.connection.use { connection ->
            connection.createStatement().use { statement ->
                statement.execute("UPDATE products SET is_active = FALSE")
            }
        }

        val kpis = repository.getKpis(warehouseId = null, categoryId = null, nearExpiryDays = 30)

        assertEquals(0, kpis.activeProductCount)
        assertEquals(0, kpis.inventoryProductCount)
    }

    @Test
    fun `active product count follows selected warehouse`() {
        val warehouse301 = repository.getKpis(warehouseId = 301L, categoryId = null, nearExpiryDays = 30)
        val warehouse302 = repository.getKpis(warehouseId = 302L, categoryId = null, nearExpiryDays = 30)

        assertEquals(2, warehouse301.activeProductCount)
        assertEquals(2, warehouse302.activeProductCount)
        assertEquals(2, warehouse301.inventoryProductCount)
        assertEquals(1, warehouse302.inventoryProductCount)
    }

    @Test
    fun `low stock KPI excludes products not allocated to selected warehouse`() {
        val warehouse301 = repository.getKpis(warehouseId = 301L, categoryId = null, nearExpiryDays = 30)
        val warehouse302 = repository.getKpis(warehouseId = 302L, categoryId = null, nearExpiryDays = 30)

        assertEquals(1, warehouse301.lowStockCount)
        assertEquals(1, warehouse302.lowStockCount)
    }

    @Test
    fun `low stock rows are scoped by warehouse and include missing inventory`() {
        val rows = repository.getLowStockProducts(warehouseId = null, categoryId = null)

        assertEquals(2, rows.size)
        assertTrue(rows.all { it.warehouseId == 0L && it.warehouseName == "Tất cả kho" })
        assertTrue(rows.any { it.productId == 303L && it.stockQuantity == 0 })
        assertTrue(rows.none { it.warehouseId == 303L })
    }

    @Test
    fun `low stock rows follow selected warehouse and category`() {
        val warehouse301 = repository.getLowStockProducts(warehouseId = 301L, categoryId = null)
        val warehouse302 = repository.getLowStockProducts(warehouseId = 302L, categoryId = null)
        val category301 = repository.getLowStockProducts(warehouseId = null, categoryId = 301L)
        val category302 = repository.getLowStockProducts(warehouseId = null, categoryId = 302L)

        assertEquals(1, warehouse301.size)
        assertTrue(warehouse301.all { it.warehouseId == 301L })
        assertEquals(1, warehouse302.size)
        assertTrue(warehouse302.all { it.warehouseId == 302L })
        assertEquals(1, category301.size)
        assertTrue(category301.all { it.productId == 301L })
        assertEquals(1, category302.size)
        assertTrue(category302.all { it.productId == 303L })
    }

    @Test
    fun `low stock rows exclude products at or above minimum`() {
        val rows = repository.getLowStockProducts(warehouseId = 302L, categoryId = 301L)

        assertEquals(1, rows.size)
        assertEquals(301L, rows.single().productId)
        assertEquals(0, rows.single().stockQuantity)
        assertEquals(10, rows.single().shortageQuantity)
    }

    @Test
    fun `low stock rows are empty when filters have no matching products`() {
        val rows = repository.getLowStockProducts(warehouseId = 303L, categoryId = 302L)

        assertTrue(rows.isEmpty())
    }

    @Test
    fun `overstock rows expose excess quantity and value`() {
        val rows = repository.getOverStockProducts(
            warehouseId = 301L,
            categoryId = null,
            includeValue = true
        )

        assertEquals(1, rows.size)
        assertEquals(30, rows.single().excessQuantity)
        assertEquals("750000.00", rows.single().stockValue?.toPlainString())
    }

    @Test
    fun `overstock rows follow selected warehouse and category`() {
        val warehouse301 = repository.getOverStockProducts(301L, null, true)
        val warehouse302 = repository.getOverStockProducts(302L, null, true)
        val category301 = repository.getOverStockProducts(null, 301L, true)
        val category302 = repository.getOverStockProducts(null, 302L, true)

        assertEquals(1, warehouse301.size)
        assertTrue(warehouse301.all { it.warehouseId == 301L })
        assertTrue(warehouse302.isEmpty())
        assertEquals(1, category301.size)
        assertTrue(category301.all { it.productId == 302L })
        assertTrue(category302.isEmpty())
    }

    @Test
    fun `overstock rows aggregate to one row per product across all warehouses`() {
        val rows = repository.getOverStockProducts(null, null, true)

        assertEquals(1, rows.size)
        assertEquals(302L, rows.single().productId)
        assertEquals(0L, rows.single().warehouseId)
        assertEquals("Tất cả kho", rows.single().warehouseName)
        assertEquals(100, rows.single().stockQuantity)
        assertEquals(50, rows.single().excessQuantity)
    }

    @Test
    fun `overstock rows exclude products at or below maximum`() {
        val rows = repository.getOverStockProducts(302L, 301L, true)

        assertTrue(rows.isEmpty())
    }

    @Test
    fun `overstock rows exclude inactive products`() {
        val rows = repository.getOverStockProducts(301L, 301L, true)

        assertTrue(rows.none { it.productId == 304L })
    }

    @Test
    fun `overstock rows are empty for unmatched filters`() {
        val rows = repository.getOverStockProducts(303L, 302L, true)

        assertTrue(rows.isEmpty())
    }

    @Test
    fun `overstock value is omitted for staff`() {
        val rows = repository.getOverStockProducts(301L, null, false)

        assertEquals(1, rows.size)
        assertEquals(null, rows.single().stockValue)
    }

    @Test
    fun `movement series includes only completed import and export transactions`() {
        val today = LocalDate.now()
        val rows = repository.getMovementSeries(
            warehouseId = 301L,
            categoryId = null,
            fromDate = today.minusDays(2),
            toExclusive = today.plusDays(1)
        )

        assertEquals(1, rows.size)
        assertEquals(12, rows.single().importQuantity)
        assertEquals(7, rows.single().exportQuantity)
    }

    @Test
    fun `warehouse movement series compares completed import and export quantities`() {
        val today = LocalDate.now()
        val rows = repository.getWarehouseMovementSeries(
            warehouseId = null,
            categoryId = null,
            fromDate = today.minusDays(2),
            toExclusive = today.plusDays(1)
        )

        assertEquals(1, rows.size)
        assertEquals("Kho A", rows.single().warehouseName)
        assertEquals(12, rows.single().importQuantity)
        assertEquals(7, rows.single().exportQuantity)
    }

    @Test
    fun `inventory value follows warehouse and category filters`() {
        val all = repository.getInventoryValue(warehouseId = null, categoryId = null)
        val warehouse301 = repository.getInventoryValue(warehouseId = 301L, categoryId = null)
        val warehouse302 = repository.getInventoryValue(warehouseId = 302L, categoryId = null)
        val category302 = repository.getInventoryValue(warehouseId = null, categoryId = 302L)

        assertEquals(BigDecimal("2550000.00"), all.totalValue)
        assertEquals(105, all.totalQuantity)
        assertEquals(2, all.productCount)
        assertEquals(BigDecimal("2050000.00"), warehouse301.totalValue)
        assertEquals(85, warehouse301.totalQuantity)
        assertEquals(2, warehouse301.productCount)
        assertEquals(BigDecimal("500000.00"), warehouse302.totalValue)
        assertEquals(20, warehouse302.totalQuantity)
        assertEquals(1, warehouse302.productCount)
        assertEquals(0, category302.totalValue.compareTo(BigDecimal.ZERO))
        assertEquals(0, category302.totalQuantity)
        assertEquals(0, category302.productCount)
    }

    @Test
    fun `inventory value is zero when no stock exists`() {
        dataSource.connection.use { connection ->
            connection.createStatement().use { statement ->
                statement.execute("DELETE FROM inventory")
            }
        }

        val value = repository.getInventoryValue(warehouseId = null, categoryId = null)

        assertEquals(0, value.totalValue.compareTo(BigDecimal.ZERO))
        assertEquals(0, value.totalQuantity)
        assertEquals(0, value.productCount)
    }

    @Test
    fun `expiring lots distinguish near expiry and expired lots`() {
        val rows = repository.getExpiringLots(
            warehouseId = null,
            categoryId = null,
            nearExpiryDays = 30
        )

        assertEquals(1, rows.size)
        assertEquals("NEAR_EXPIRY", rows.single().status)
        assertEquals(10L, rows.single().daysUntilExpiry)
    }
}
