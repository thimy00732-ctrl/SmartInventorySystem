package com.sis.backend.repository

import com.sis.backend.config.TestDatabaseConfig
import com.sis.backend.fixture.DashboardFixture
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import java.time.LocalDate
import javax.sql.DataSource
import kotlin.test.assertEquals

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DashboardTopMovingProductsTest {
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
        dataSource.connection.use { connection ->
            connection.createStatement().use { statement ->
                statement.execute(
                    """
                    INSERT INTO transactions
                    (transaction_id, warehouse_id, user_id, transaction_type, status, completed_at)
                    VALUES
                    (304, 301, 301, 'IMPORT', 'COMPLETED', CURRENT_TIMESTAMP - INTERVAL 1 DAY),
                    (305, 302, 301, 'EXPORT', 'COMPLETED', CURRENT_TIMESTAMP - INTERVAL 1 DAY)
                    """.trimIndent()
                )
                statement.execute(
                    """
                    INSERT INTO transaction_details
                    (transaction_id, product_id, batch_code, quantity, unit_price)
                    VALUES
                    (304, 302, 'US96-TOP-IMPORT', 25, 25000),
                    (305, 305, 'US96-TOP-EXPORT', 30, 7500)
                    """.trimIndent()
                )
            }
        }
    }

    @AfterEach
    fun cleanup() {
        TestDatabaseConfig.cleanupTestData(dataSource)
    }

    @Test
    fun `ranks products by completed import and export quantities and applies filters and limit`() {
        val today = LocalDate.now()
        val fromDate = today.minusDays(2)
        val toExclusive = today.plusDays(1)

        val allProducts = repository.getTopMovingProducts(
            warehouseId = null,
            categoryId = null,
            fromDate = fromDate,
            toExclusive = toExclusive,
            limit = 2
        )
        val warehouseProducts = repository.getTopMovingProducts(
            warehouseId = 301L,
            categoryId = null,
            fromDate = fromDate,
            toExclusive = toExclusive
        )
        val categoryProducts = repository.getTopMovingProducts(
            warehouseId = null,
            categoryId = 302L,
            fromDate = fromDate,
            toExclusive = toExclusive
        )
        val todayProducts = repository.getTopMovingProducts(
            warehouseId = null,
            categoryId = null,
            fromDate = today,
            toExclusive = today.plusDays(1)
        )

        assertEquals(2, allProducts.size)
        assertEquals(305L, allProducts[0].productId)
        assertEquals(30, allProducts[0].totalQuantity)
        assertEquals(302L, allProducts[1].productId)
        assertEquals(25, allProducts[1].totalQuantity)
        assertEquals(listOf(302L, 301L), warehouseProducts.map { it.productId })
        assertEquals(listOf(305L), categoryProducts.map { it.productId })
        assertEquals(emptyList(), todayProducts)
    }
}
