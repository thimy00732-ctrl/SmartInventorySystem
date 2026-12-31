package com.sis.backend.service

import com.sis.backend.config.TestDatabaseConfig
import com.sis.backend.fixture.InventoryFixture
import com.sis.backend.repository.TransactionRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import java.math.BigDecimal
import java.sql.Types
import javax.sql.DataSource
import kotlinx.coroutines.runBlocking
import kotlin.test.assertEquals
import kotlin.test.assertNull

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@Tag("database")
class TransactionPrintIntegrationTest {
    private lateinit var dataSource: DataSource
    private lateinit var service: TransactionService

    @BeforeAll
    fun connect() {
        dataSource = TestDatabaseConfig.createTestDataSource()
        service = TransactionService(TransactionRepository(dataSource))
    }

    @BeforeEach
    fun prepareData() {
        TestDatabaseConfig.cleanupTestData(dataSource)
        InventoryFixture.setupTestData(dataSource)
        insertUsers()
        insertTransaction(
            id = 101L,
            type = "IMPORT",
            subtype = "PURCHASE",
            supplierId = 1L,
            quantity = 2,
            unitPrice = BigDecimal("12.50")
        )
        insertTransaction(
            id = 102L,
            type = "EXPORT",
            subtype = "SALE",
            supplierId = null,
            quantity = 3,
            unitPrice = BigDecimal("8.00")
        )
        insertTransaction(
            id = 103L,
            type = "STOCKTAKE",
            subtype = "COUNT",
            supplierId = null,
            quantity = 1,
            unitPrice = BigDecimal.ZERO,
            systemQuantity = 200,
            actualQuantity = 198
        )
    }

    @Test
    fun `import and export print data loads product price and line value from database`() = runBlocking {
        val import = service.getPrintData(101L)
        val export = service.getPrintData(102L)

        assertEquals("IMPORT", import.transactionType)
        assertEquals("Vinamilk", import.supplierName)
        assertEquals("MILK-001", import.details.single().sku)
        assertEquals(BigDecimal("2"), import.details.single().quantity)
        assertEquals(BigDecimal("12.50"), import.details.single().unitPrice)
        assertEquals(BigDecimal("25.00"), import.details.single().lineValue)

        assertEquals("EXPORT", export.transactionType)
        assertNull(export.supplierName)
        assertEquals(BigDecimal("3"), export.details.single().quantity)
        assertEquals(BigDecimal("8.00"), export.details.single().unitPrice)
        assertEquals(BigDecimal("24.00"), export.details.single().lineValue)
    }

    @Test
    fun `stocktake print data reads generated difference and omits normal quantity fields`() = runBlocking {
        val stocktake = service.getPrintData(103L)
        val item = stocktake.details.single()

        assertEquals("STOCKTAKE", stocktake.transactionType)
        assertEquals(BigDecimal("200"), item.systemQuantity)
        assertEquals(BigDecimal("198"), item.actualQuantity)
        assertEquals(BigDecimal("-2"), item.differenceQuantity)
        assertNull(item.quantity)
        assertNull(item.unitPrice)
        assertNull(item.lineValue)
    }

    private fun insertUsers() {
        dataSource.connection.use { connection ->
            connection.createStatement().use { statement ->
                statement.execute(
                    """
                    INSERT INTO users (user_id, full_name, email, password_hash, role, status) VALUES
                    (1, 'Staff', 'staff@test.invalid', 'test-hash', 'WAREHOUSE_STAFF', 'ACTIVE'),
                    (2, 'Admin', 'admin@test.invalid', 'test-hash', 'ADMIN', 'ACTIVE')
                    """.trimIndent()
                )
            }
        }
    }

    private fun insertTransaction(
        id: Long,
        type: String,
        subtype: String,
        supplierId: Long?,
        quantity: Int,
        unitPrice: BigDecimal,
        systemQuantity: Int? = null,
        actualQuantity: Int? = null
    ) {
        dataSource.connection.use { connection ->
            connection.prepareStatement(
                """
                INSERT INTO transactions
                    (transaction_id, warehouse_id, supplier_id, user_id, approved_by,
                     transaction_type, transaction_subtype, status, note)
                VALUES (?, 1, ?, 1, 2, ?, ?, 'COMPLETED', 'Print integration test')
                """.trimIndent()
            ).use { statement ->
                statement.setLong(1, id)
                if (supplierId == null) statement.setNull(2, Types.BIGINT)
                else statement.setLong(2, supplierId)
                statement.setString(3, type)
                statement.setString(4, subtype)
                statement.executeUpdate()
            }
            connection.prepareStatement(
                """
                INSERT INTO transaction_details
                    (transaction_id, product_id, batch_code, quantity, unit_price,
                     system_quantity, actual_quantity)
                VALUES (?, 1, 'LOT2024-01', ?, ?, ?, ?)
                """.trimIndent()
            ).use { statement ->
                statement.setLong(1, id)
                statement.setInt(2, quantity)
                statement.setBigDecimal(3, unitPrice)
                if (systemQuantity == null) statement.setNull(4, Types.INTEGER)
                else statement.setInt(4, systemQuantity)
                if (actualQuantity == null) statement.setNull(5, Types.INTEGER)
                else statement.setInt(5, actualQuantity)
                statement.executeUpdate()
            }
        }
    }
}
