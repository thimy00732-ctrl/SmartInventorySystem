package com.sis.backend.repository

import com.sis.backend.config.TestDatabaseConfig
import com.sis.backend.dto.CreateTransactionDetailRequest
import com.sis.backend.dto.CreateTransactionRequest
import com.sis.backend.dto.UpdateImportDraftRequest
import com.sis.backend.exception.ValidationException
import com.sis.backend.service.TransactionService
import java.math.BigDecimal
import javax.sql.DataSource
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.TestInstance

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@Tag("database")
class TransactionImportWorkflowTest {
	private lateinit var dataSource: DataSource
	private lateinit var repository: TransactionRepository
	private lateinit var service: TransactionService

	@BeforeAll
	fun connect() {
		dataSource = TestDatabaseConfig.createTestDataSource()
		repository = TransactionRepository(dataSource)
		service = TransactionService(repository)
	}

	@BeforeTest
	fun seedIsolatedDatabase() {
		TestDatabaseConfig.cleanupTestData(dataSource)
		dataSource.connection.use { connection ->
			connection.prepareStatement(
				"INSERT INTO users (full_name, email, password_hash, role, status) VALUES (?, ?, ?, ?, 'ACTIVE'), (?, ?, ?, ?, 'ACTIVE')"
			).use { statement ->
				statement.setString(1, "Nhân viên test")
				statement.setString(2, "import-staff@test.local")
				statement.setString(3, "test-hash")
				statement.setString(4, "WAREHOUSE_STAFF")
				statement.setString(5, "Quản trị test")
				statement.setString(6, "import-admin@test.local")
				statement.setString(7, "test-hash")
				statement.setString(8, "ADMIN")
				statement.executeUpdate()
			}
			connection.prepareStatement("INSERT INTO warehouses (warehouse_name, is_active) VALUES ('Kho nhập test', TRUE)")
				.use { it.executeUpdate() }
			connection.prepareStatement(
				"INSERT INTO products (sku, product_name, unit, cost_price, sale_price, min_stock, max_stock, is_active) VALUES ('IMPORT-TEST-001', 'Sản phẩm test nhập', 'Cái', 10.00, 20.00, 0, 1000, TRUE)"
			).use { it.executeUpdate() }
			connection.prepareStatement(
				"INSERT INTO inventory (warehouse_id, product_id, batch_code, stock_quantity, reserved_quantity) VALUES (1, 1, 'OLD-BATCH', 2, 0)"
			).use { it.executeUpdate() }
		}
	}

	@AfterAll
	fun close() {
		(dataSource as? AutoCloseable)?.close()
	}

	@Test
	fun `US40 to US48 creates edits approves confirms and searches import by product and lot`() {
		val created = kotlinx.coroutines.runBlocking {
			service.createImportDraft(
				CreateTransactionRequest("IMPORT", "PURCHASE", warehouseId = 1L),
				userId = 1L
			)
		}
		assertEquals("DRAFT", created.status)
		assertEquals(0, created.details.size)
		assertEquals(BigDecimal("2"), currentStock(1L))
		assertFailsWith<ValidationException> {
			kotlinx.coroutines.runBlocking { service.submitImportDraft(created.transactionId, 1L, "WAREHOUSE_STAFF") }
		}

		val updated = kotlinx.coroutines.runBlocking {
			service.updateImportDraft(
				created.transactionId,
				userId = 1L,
				role = "WAREHOUSE_STAFF",
				request = UpdateImportDraftRequest(
					warehouseId = 1L,
					supplierId = null,
					note = "Kiểm thử US-40 đến US-79",
					details = listOf(
						CreateTransactionDetailRequest(
							productId = 1L,
							batchCode = "LOT-US79",
							manufactureDate = "2026-01-15",
							expiryDate = "2027-01-15",
							quantity = BigDecimal("4"),
							unitPrice = BigDecimal("16.00")
						)
					)
				)
			)
		}
		assertEquals("DRAFT", updated.status)
		assertEquals("LOT-US79", updated.details.single().batchCode)
		assertEquals("2026-01-15", updated.details.single().manufactureDate)
		assertEquals("2027-01-15", updated.details.single().expiryDate)

		val submitted = kotlinx.coroutines.runBlocking { service.submitImportDraft(created.transactionId, 1L, "WAREHOUSE_STAFF") }
		assertEquals("PENDING", submitted.status)
		assertFailsWith<ValidationException> {
			kotlinx.coroutines.runBlocking { service.approveImport(created.transactionId, 1L, "ADMIN") }
		}
		val approved = kotlinx.coroutines.runBlocking { service.approveImport(created.transactionId, 2L, "ADMIN") }
		assertEquals("APPROVED", approved.status)

		val completed = kotlinx.coroutines.runBlocking { service.confirmImport(created.transactionId, "WAREHOUSE_STAFF") }
		assertEquals("COMPLETED", completed.status)
		assertNotNull(completed.completedAt)
		assertEquals(BigDecimal("6"), currentStock(1L))
		assertEquals(BigDecimal("14.00"), currentCost())
		val lotInventory = InventoryRepository(dataSource).findPage(
			filter = com.sis.backend.dto.InventorySearchFilter(
				warehouseId = 1L,
				batchCode = "LOT-US79",
				manufactureDateFrom = "2026-01-15",
				expiryDateTo = "2027-01-15"
			),
			page = 1,
			size = 10
		)
		assertEquals(1L, lotInventory.totalItems)
		assertEquals("LOT-US79", lotInventory.items.single().batchCode)
		val literalWildcardSearch = InventoryRepository(dataSource).findPage(
			filter = com.sis.backend.dto.InventorySearchFilter(warehouseId = 1L, batchCode = "LOT%"),
			page = 1,
			size = 10
		)
		assertEquals(0L, literalWildcardSearch.totalItems)
		assertFailsWith<ValidationException> {
			kotlinx.coroutines.runBlocking { service.confirmImport(created.transactionId, "WAREHOUSE_STAFF") }
		}

		val importPage = kotlinx.coroutines.runBlocking {
			service.listImports(
				warehouseId = 1L,
				supplierId = null,
				productId = 1L,
				status = "COMPLETED",
				userId = 1L,
				fromDate = null,
				toDate = null,
				page = 1,
				size = 10
			)
		}
		assertEquals(1L, importPage.totalElements)
		assertEquals(created.transactionId, importPage.items.single().transactionId)
		assertEquals("Sản phẩm test nhập", importPage.items.single().products)
	}

	private fun currentStock(warehouseId: Long): BigDecimal = dataSource.connection.use { connection ->
		connection.prepareStatement("SELECT COALESCE(SUM(stock_quantity), 0) FROM inventory WHERE warehouse_id = ? AND product_id = 1").use { statement ->
			statement.setLong(1, warehouseId)
			statement.executeQuery().use { result -> result.next(); result.getBigDecimal(1) }
		}
	}

	private fun currentCost(): BigDecimal = dataSource.connection.use { connection ->
		connection.createStatement().use { statement ->
			statement.executeQuery("SELECT cost_price FROM products WHERE product_id = 1").use { result ->
				check(result.next())
				result.getBigDecimal(1)
			}
		}
	}
}
