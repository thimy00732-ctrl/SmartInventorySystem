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
class DashboardTransactionStatisticsTest {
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
    fun `counts completed import and export slips and sums all detail quantities`() {
        dataSource.connection.use { connection ->
            connection.createStatement().use { statement ->
                statement.execute(
                    """
                    INSERT INTO transaction_details
                    (transaction_id, product_id, batch_code, quantity, unit_price)
                    VALUES (301, 305, 'US95-IMPORT-SECOND-LINE', 3, 7500)
                    """.trimIndent()
                )
            }
        }

        val today = LocalDate.now()
        val statistics = repository.getTransactionStatistics(
            warehouseId = 301L,
            categoryId = null,
            fromDate = today.minusDays(2),
            toExclusive = today.plusDays(1)
        )

        assertEquals(1, statistics.importSlipCount)
        assertEquals(15, statistics.importQuantity)
        assertEquals(1, statistics.exportSlipCount)
        assertEquals(7, statistics.exportQuantity)
    }

    @Test
    fun `transaction statistics respect warehouse category date and completed status`() {
        dataSource.connection.use { connection ->
            connection.createStatement().use { statement ->
                statement.execute(
                    """
                    INSERT INTO transactions
                    (transaction_id, warehouse_id, user_id, transaction_type, status, completed_at)
                    VALUES
                    (304, 302, 301, 'IMPORT', 'COMPLETED', CURRENT_TIMESTAMP - INTERVAL 1 DAY),
                    (305, 301, 301, 'EXPORT', 'COMPLETED', CURRENT_TIMESTAMP - INTERVAL 60 DAY)
                    """.trimIndent()
                )
                statement.execute(
                    """
                    INSERT INTO transaction_details
                    (transaction_id, product_id, batch_code, quantity, unit_price)
                    VALUES (301, 305, 'US95-CATEGORY-LINE', 3, 7500)
                    """.trimIndent()
                )
                statement.execute(
                    """
                    INSERT INTO transaction_details
                    (transaction_id, product_id, batch_code, quantity, unit_price)
                    VALUES
                    (304, 305, 'US95-OTHER-WAREHOUSE', 11, 7500),
                    (305, 301, 'US95-OUTSIDE-RANGE', 500, 10000)
                    """.trimIndent()
                )
            }
        }

        val today = LocalDate.now()
        val fromDate = today.minusDays(2)
        val toExclusive = today.plusDays(1)
        val categoryStatistics = repository.getTransactionStatistics(
            warehouseId = 301L,
            categoryId = 302L,
            fromDate = fromDate,
            toExclusive = toExclusive
        )
        val warehouseStatistics = repository.getTransactionStatistics(
            warehouseId = 302L,
            categoryId = 302L,
            fromDate = fromDate,
            toExclusive = toExclusive
        )
        val todayStatistics = repository.getTransactionStatistics(
            warehouseId = 301L,
            categoryId = null,
            fromDate = today,
            toExclusive = today.plusDays(1)
        )

        assertEquals(1, categoryStatistics.importSlipCount)
        assertEquals(3, categoryStatistics.importQuantity)
        assertEquals(0, categoryStatistics.exportSlipCount)
        assertEquals(1, warehouseStatistics.importSlipCount)
        assertEquals(11, warehouseStatistics.importQuantity)
        assertEquals(0, todayStatistics.importSlipCount)
        assertEquals(0, todayStatistics.exportSlipCount)
        assertEquals(0, todayStatistics.importQuantity)
        assertEquals(0, todayStatistics.exportQuantity)
    }
}
