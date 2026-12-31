package com.sis.backend.repository

import com.sis.backend.config.TestDatabaseConfig
import com.sis.backend.dto.AddStocktakeItemRequest
import com.sis.backend.dto.StocktakeResponse
import com.sis.backend.exception.ForbiddenException
import com.sis.backend.exception.ResourceNotFoundException
import com.sis.backend.exception.ValidationException
import com.sis.backend.fixture.InventoryFixture
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.Tag
import java.sql.Connection
import java.time.LocalDate
import javax.sql.DataSource
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@Tag("database")
class StocktakeRepositoryTest {
    private lateinit var dataSource: DataSource
    private lateinit var repository: StocktakeRepository

    @BeforeAll
    fun connect() {
        dataSource = TestDatabaseConfig.createTestDataSource()
        repository = StocktakeRepository(dataSource)
    }

    @BeforeEach
    fun prepareData() {
        TestDatabaseConfig.cleanupTestData(dataSource)
        InventoryFixture.setupTestData(dataSource)
        dataSource.connection.use { connection ->
            connection.createStatement().use { statement ->
                statement.execute(
                    """
                    INSERT INTO users (user_id, full_name, email, password_hash, role, status) VALUES
                    (1, 'Staff', 'staff@test.invalid', 'test-hash', 'WAREHOUSE_STAFF', 'ACTIVE'),
                    (2, 'Admin', 'admin@test.invalid', 'test-hash', 'ADMIN', 'ACTIVE'),
                    (3, 'Other Admin', 'other-admin@test.invalid', 'test-hash', 'ADMIN', 'ACTIVE')
                    """.trimIndent()
                )
            }
        }
    }

    @Test
    fun `apply completes stocktake and applies one adjustment to inventory and ledger`() {
        val stocktake = createCountedStocktake(actualQuantity = 199)

        val (completed, adjustmentIds) = repository.apply(stocktake.transactionId, adminId = 2L)

        assertEquals("COMPLETED", completed.status)
        assertEquals(1, adjustmentIds.size)
        assertEquals(adjustmentIds, completed.adjustmentTransactionIds)
        assertEquals(-1, completed.details.single().differenceQuantity)
        assertEquals(199, stockQuantity(inventoryId = 1L))

        val (replayed, replayedIds) = repository.apply(stocktake.transactionId, adminId = 2L)
        assertEquals("COMPLETED", replayed.status)
        assertEquals(adjustmentIds, replayedIds)

        val ledger = StockLedgerRepository(dataSource).getStockLedger(
            fromDate = LocalDate.of(2000, 1, 1),
            toDate = LocalDate.of(2099, 12, 31),
            warehouseId = 1L,
            page = 1,
            size = 100
        ).first.single { it.productId == 1L }
        assertEquals("-1", ledger.adjustNet.stripTrailingZeros().toPlainString())

        val movementPage = TransactionRepository(dataSource).getTransactionMovements(
            type = "STOCKTAKE",
            page = 1,
            size = 100
        )
        assertEquals(1L, movementPage.second)
        assertEquals("-1", movementPage.first.single().delta.stripTrailingZeros().toPlainString())

        val adjustmentPage = TransactionRepository(dataSource).getTransactionMovements(
            type = "ADJUSTMENT",
            page = 1,
            size = 100
        )
        assertEquals(0L, adjustmentPage.second)
    }

    @Test
    fun `apply refuses changed stock and leaves approved count untouched`() {
        val stocktake = createCountedStocktake(actualQuantity = 199)
        dataSource.connection.use { connection ->
            connection.prepareStatement(
                "UPDATE inventory SET stock_quantity = 201 WHERE inventory_id = 1"
            ).use { it.executeUpdate() }
        }

        assertFailsWith<ValidationException> {
            repository.apply(stocktake.transactionId, adminId = 2L)
        }
        assertEquals(201, stockQuantity(inventoryId = 1L))
        val afterFailure = repository.getById(stocktake.transactionId)
        assertEquals("APPROVED", afterFailure?.status)
        assertNull(afterFailure?.completedAt)
        assertEquals(emptyList(), afterFailure?.adjustmentTransactionIds)
    }

    @Test
    fun `scan returns lot choices and only adds selected existing inventory row`() {
        dataSource.connection.use { connection ->
            connection.createStatement().use { statement ->
                statement.execute(
                    """
                    INSERT INTO inventory
                        (warehouse_id, product_id, batch_code, stock_quantity, reserved_quantity)
                    VALUES (1, 1, 'LOT2024-03', 12, 0)
                    """.trimIndent()
                )
            }
        }
        val stocktakeId = repository.create(warehouseId = 1L, userId = 1L, note = null)

        val choices = repository.scan(stocktakeId, "MILK-001", null, userId = 1L, isAdmin = false)
        assertEquals(2, choices.candidates.size)
        assertNull(choices.addedItem)

        val selected = repository.scan(
            stocktakeId,
            "1234567890",
            "LOT2024-03",
            userId = 1L,
            isAdmin = false
        )
        assertEquals("LOT2024-03", selected.addedItem?.batchCode)
        assertEquals(12, selected.addedItem?.systemQuantity)
    }

    @Test
    fun `zero actual quantity is stored and difference is generated`() {
        val stocktakeId = repository.create(warehouseId = 1L, userId = 1L, note = null)
        val item = repository.addItem(
            stocktakeId,
            AddStocktakeItemRequest(productId = 1L, batchCode = "LOT2024-01"),
            userId = 1L,
            isAdmin = false
        )

        val counted = repository.recordCount(
            stocktakeId,
            item.detailId,
            actualQuantity = 0,
            userId = 1L,
            isAdmin = false
        )

        assertEquals(0, counted.actualQuantity)
        assertEquals(-200, counted.differenceQuantity)
    }

    @Test
    fun `admin cannot approve own stocktake`() {
        val stocktakeId = repository.create(warehouseId = 1L, userId = 2L, note = null)
        val item = repository.addItem(
            stocktakeId,
            AddStocktakeItemRequest(productId = 1L, batchCode = "LOT2024-01"),
            userId = 2L,
            isAdmin = true
        )
        repository.recordCount(stocktakeId, item.detailId, 200, userId = 2L, isAdmin = true)
        repository.submit(stocktakeId, userId = 2L, isAdmin = true)

        assertFailsWith<ForbiddenException> { repository.approve(stocktakeId, adminId = 2L) }
        assertEquals("PENDING", repository.getById(stocktakeId)?.status)
    }

    @Test
    fun `staff cannot access another staff members draft`() {
        val stocktakeId = repository.create(warehouseId = 1L, userId = 1L, note = null)

        assertFailsWith<ForbiddenException> {
            repository.listCandidates(stocktakeId, userId = 4L, isAdmin = false)
        }
        assertFailsWith<ForbiddenException> {
            repository.addItem(
                stocktakeId,
                AddStocktakeItemRequest(productId = 1L, batchCode = "LOT2024-01"),
                userId = 4L,
                isAdmin = false
            )
        }
    }

    @Test
    fun `create returns draft and candidates snapshot only active inventory in selected warehouse`() {
        val stocktakeId = repository.create(warehouseId = 1L, userId = 1L, note = "  Weekly count  ")
        val draft = assertNotNull(repository.getById(stocktakeId))

        assertEquals("DRAFT", draft.status)
        assertEquals("Weekly count", draft.note)

        val candidates = repository.listCandidates(stocktakeId, userId = 1L, isAdmin = false)
        assertEquals(
            setOf(1L to "LOT2024-01", 2L to "", 3L to ""),
            candidates.map { it.productId to it.batchCode }.toSet()
        )
        val filtered = repository.listCandidates(
            stocktakeId,
            userId = 1L,
            isAdmin = false,
            code = "1234567890"
        )
        assertEquals(listOf("LOT2024-01"), filtered.map { it.batchCode })

        val item = repository.addItem(
            stocktakeId,
            AddStocktakeItemRequest(productId = 1L, batchCode = "LOT2024-01"),
            userId = 1L,
            isAdmin = false
        )
        assertEquals(200, item.systemQuantity)
        assertEquals(10, item.reservedQuantity)

        dataSource.connection.use { connection ->
            connection.prepareStatement(
                "UPDATE inventory SET stock_quantity = 210 WHERE inventory_id = 1"
            ).use { it.executeUpdate() }
        }
        assertEquals(200, repository.getById(stocktakeId)?.details?.single()?.systemQuantity)

        val duplicate = repository.addItem(
            stocktakeId,
            AddStocktakeItemRequest(productId = 1L, batchCode = "LOT2024-01"),
            userId = 1L,
            isAdmin = false
        )
        assertEquals(item.detailId, duplicate.detailId)
    }

    @Test
    fun `create refuses an inactive warehouse`() {
        assertFailsWith<ResourceNotFoundException> {
            repository.create(warehouseId = 3L, userId = 1L, note = null)
        }

        assertEquals(0L, repository.listHistory(warehouseId = 3L, status = null, page = 1, size = 10).totalItems)
    }

    @Test
    fun `scan rejects unknown inactive products and invalid batch selection`() {
        val stocktakeId = repository.create(warehouseId = 1L, userId = 1L, note = null)

        assertFailsWith<ValidationException> {
            repository.scan(stocktakeId, "  ", null, userId = 1L, isAdmin = false)
        }
        assertFailsWith<ResourceNotFoundException> {
            repository.scan(stocktakeId, "NO-SUCH-SKU", null, userId = 1L, isAdmin = false)
        }
        assertFailsWith<ResourceNotFoundException> {
            repository.scan(
                stocktakeId,
                "MILK-001",
                "NO-SUCH-BATCH",
                userId = 1L,
                isAdmin = false
            )
        }

        dataSource.connection.use { connection ->
            connection.prepareStatement(
                "UPDATE products SET is_active = FALSE WHERE product_id = 1"
            ).use { it.executeUpdate() }
        }
        assertFailsWith<ResourceNotFoundException> {
            repository.scan(stocktakeId, "MILK-001", null, userId = 1L, isAdmin = false)
        }
        assertTrue(repository.getById(stocktakeId)?.details.isNullOrEmpty())
    }

    @Test
    fun `negative counts and submitting empty or uncounted drafts are rejected`() {
        val emptyStocktakeId = repository.create(warehouseId = 1L, userId = 1L, note = null)
        assertFailsWith<ValidationException> {
            repository.submit(emptyStocktakeId, userId = 1L, isAdmin = false)
        }

        val stocktakeId = repository.create(warehouseId = 1L, userId = 1L, note = null)
        val item = repository.addItem(
            stocktakeId,
            AddStocktakeItemRequest(productId = 1L, batchCode = "LOT2024-01"),
            userId = 1L,
            isAdmin = false
        )
        assertFailsWith<ValidationException> {
            repository.recordCount(
                stocktakeId,
                item.detailId,
                actualQuantity = -1,
                userId = 1L,
                isAdmin = false
            )
        }
        assertFailsWith<ValidationException> {
            repository.submit(stocktakeId, userId = 1L, isAdmin = false)
        }

        val zeroCount = repository.recordCount(
            stocktakeId,
            item.detailId,
            actualQuantity = 0,
            userId = 1L,
            isAdmin = false
        )
        assertEquals(-200, zeroCount.differenceQuantity)
        assertEquals("PENDING", repository.submit(stocktakeId, userId = 1L, isAdmin = false).status)
    }

    @Test
    fun `admin rejection records reason and rejected history`() {
        val stocktakeId = repository.create(warehouseId = 1L, userId = 1L, note = "Recount")
        val item = repository.addItem(
            stocktakeId,
            AddStocktakeItemRequest(productId = 1L, batchCode = "LOT2024-01"),
            userId = 1L,
            isAdmin = false
        )
        repository.recordCount(stocktakeId, item.detailId, 200, userId = 1L, isAdmin = false)
        repository.submit(stocktakeId, userId = 1L, isAdmin = false)

        val rejected = repository.reject(stocktakeId, adminId = 2L, rejectionReason = "  Recount required  ")

        assertEquals("REJECTED", rejected.status)
        assertEquals("Recount required", rejected.rejectionReason)
        assertEquals(2L, rejected.approvedById)
        assertFailsWith<ValidationException> {
            repository.reject(stocktakeId, adminId = 2L, rejectionReason = " ")
        }

        val history = repository.listHistory(warehouseId = 1L, status = "REJECTED", page = 1, size = 10)
        assertEquals(1L, history.totalItems)
        assertEquals(stocktakeId, history.items.single().transactionId)
        assertEquals("Recount required", history.items.single().rejectionReason)
        assertEquals(0L, repository.listHistory(warehouseId = 2L, status = "REJECTED", page = 1, size = 10).totalItems)
    }

    @Test
    fun `apply creates a surplus adjustment`() {
        val surplusStocktake = createCountedStocktake(actualQuantity = 201)
        val (completed, adjustmentIds) = repository.apply(surplusStocktake.transactionId, adminId = 2L)

        assertEquals("COMPLETED", completed.status)
        assertEquals(1, adjustmentIds.size)
        assertEquals(201, stockQuantity(inventoryId = 1L))
        assertEquals(adjustmentIds, completed.adjustmentTransactionIds)
        dataSource.connection.use { connection ->
            connection.prepareStatement(
                "SELECT transaction_subtype FROM transactions WHERE transaction_id = ?"
            ).use { statement ->
                statement.setLong(1, adjustmentIds.single())
                statement.executeQuery().use { result ->
                    assertTrue(result.next())
                    assertEquals("SURPLUS", result.getString(1))
                }
            }
        }
    }

    @Test
    fun `apply creates separate surplus and shortage adjustments for mixed counts`() {
        val stocktakeId = repository.create(warehouseId = 1L, userId = 1L, note = "Mixed count")
        val shortageItem = repository.addItem(
            stocktakeId,
            AddStocktakeItemRequest(productId = 1L, batchCode = "LOT2024-01"),
            userId = 1L,
            isAdmin = false
        )
        val surplusItem = repository.addItem(
            stocktakeId,
            AddStocktakeItemRequest(productId = 2L, batchCode = ""),
            userId = 1L,
            isAdmin = false
        )
        repository.recordCount(stocktakeId, shortageItem.detailId, 199, userId = 1L, isAdmin = false)
        repository.recordCount(stocktakeId, surplusItem.detailId, 501, userId = 1L, isAdmin = false)
        repository.submit(stocktakeId, userId = 1L, isAdmin = false)
        repository.approve(stocktakeId, adminId = 2L)

        val (_, adjustmentIds) = repository.apply(stocktakeId, adminId = 2L)

        assertEquals(2, adjustmentIds.size)
        assertEquals(199, stockQuantity(inventoryId = 1L))
        assertEquals(501, stockQuantity(inventoryId = 3L))
        val adjustmentLines = dataSource.connection.use { connection ->
            connection.prepareStatement(
                """
                SELECT t.transaction_subtype, d.product_id, d.quantity
                FROM transactions t
                JOIN transaction_details d ON d.transaction_id = t.transaction_id
                WHERE t.transaction_id IN (?, ?)
                """.trimIndent()
            ).use { statement ->
                statement.setLong(1, adjustmentIds[0])
                statement.setLong(2, adjustmentIds[1])
                statement.executeQuery().use { result ->
                    buildSet {
                        while (result.next()) {
                            add(
                                "${result.getString("transaction_subtype")}:" +
                                    "${result.getLong("product_id")}:${result.getInt("quantity")}"
                            )
                        }
                    }
                }
            }
        }
        assertEquals(setOf("SHORTAGE:1:1", "SURPLUS:2:1"), adjustmentLines)
    }

    @Test
    fun `apply completes an unchanged count without creating adjustments`() {
        val stocktake = createCountedStocktake(actualQuantity = 200)

        val (completed, adjustmentIds) = repository.apply(stocktake.transactionId, adminId = 2L)

        assertEquals("COMPLETED", completed.status)
        assertEquals(emptyList(), adjustmentIds)
        assertEquals(emptyList(), completed.adjustmentTransactionIds)
        assertEquals(200, stockQuantity(inventoryId = 1L))
    }

    @Test
    fun `apply rejects actual count below reserved quantity without changing inventory`() {
        val belowReserved = createCountedStocktake(actualQuantity = 9)

        assertFailsWith<ValidationException> {
            repository.apply(belowReserved.transactionId, adminId = 2L)
        }
        assertEquals("APPROVED", repository.getById(belowReserved.transactionId)?.status)
        assertEquals(200, stockQuantity(inventoryId = 1L))
        assertEquals(emptyList(), repository.getById(belowReserved.transactionId)?.adjustmentTransactionIds)
    }

    private fun createCountedStocktake(actualQuantity: Int): StocktakeResponse {
        val stocktakeId = repository.create(warehouseId = 1L, userId = 1L, note = "Test count")
        val item = repository.addItem(
            stocktakeId,
            AddStocktakeItemRequest(productId = 1L, batchCode = "LOT2024-01"),
            userId = 1L,
            isAdmin = false
        )
        repository.recordCount(stocktakeId, item.detailId, actualQuantity, userId = 1L, isAdmin = false)
        repository.submit(stocktakeId, userId = 1L, isAdmin = false)
        repository.approve(stocktakeId, adminId = 2L)
        return assertNotNull(repository.getById(stocktakeId))
    }

    private fun stockQuantity(inventoryId: Long): Int =
        dataSource.connection.use { connection ->
            connection.prepareStatement(
                "SELECT stock_quantity FROM inventory WHERE inventory_id = ?"
            ).use { statement ->
                statement.setLong(1, inventoryId)
                statement.executeQuery().use { result -> result.next(); result.getInt(1) }
            }
        }
}
