package com.sis.backend.repository

import io.mockk.every
import io.mockk.mockk
import java.math.BigDecimal
import java.sql.Connection
import java.sql.PreparedStatement
import java.sql.ResultSet
import java.sql.SQLException
import java.sql.Timestamp
import javax.sql.DataSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TransactionRepositoryTest {

    @Test
    fun `getTransactionDetail maps warehouse data from transaction header`() {
        val dataSource = mockk<DataSource>()
        val connection = mockk<Connection>(relaxed = true)
        val headerStatement = mockk<PreparedStatement>(relaxed = true)
        val detailsStatement = mockk<PreparedStatement>(relaxed = true)
        val headerResult = mockk<ResultSet>(relaxed = true)
        val detailsResult = mockk<ResultSet>(relaxed = true)

        every { dataSource.connection } returns connection
        every { connection.prepareStatement(any<String>()) } returnsMany listOf(headerStatement, detailsStatement)
        every { headerStatement.executeQuery() } returns headerResult
        every { detailsStatement.executeQuery() } returns detailsResult
        every { headerResult.next() } returnsMany listOf(true, false)
        every { detailsResult.next() } returnsMany listOf(true, false)

        val headerLongs = mapOf(
            "transaction_id" to 6L,
            "warehouse_id" to 6L,
            "target_warehouse_id" to null,
            "supplier_id" to null,
            "created_by_id" to 7L,
            "approved_by_id" to null
        )
        var headerLastLongWasNull = false
        every { headerResult.getLong(any<String>()) } answers {
            val value = headerLongs[firstArg()]
            headerLastLongWasNull = value == null
            value ?: 0L
        }
        every { headerResult.wasNull() } answers { headerLastLongWasNull }
        val headerStrings = mapOf(
            "transaction_type" to "STOCKTAKE",
            "transaction_subtype" to "COUNT",
            "status" to "DRAFT",
            "note" to "Kiểm kê định kỳ",
            "rejection_reason" to null,
            "warehouse_name" to "Kho 6",
            "target_warehouse_name" to null,
            "supplier_name" to null,
            "created_by_name" to "Nhân viên 7",
            "approved_by_name" to null
        )
        every { headerResult.getString(any<String>()) } answers { headerStrings[firstArg()] }
        val createdAt = Timestamp.valueOf("2026-11-30 09:00:00")
        every { headerResult.getTimestamp(any<String>()) } answers {
            if (firstArg<String>() == "created_at") createdAt else null
        }

        val detailLongs = mapOf("detail_id" to 6L, "product_id" to 6L)
        every { detailsResult.getLong(any<String>()) } answers {
            val column = firstArg<String>()
            detailLongs[column] ?: throw SQLException("Column not selected: $column")
        }
        val detailStrings = mapOf(
            "sku" to "SKU-006",
            "product_name" to "Dây điện",
            "unit" to "Cuộn",
            "batch_code" to "LO006",
            "note" to "Kiểm kê dây điện"
        )
        every { detailsResult.getString(any<String>()) } answers { detailStrings[firstArg()] }
        every { detailsResult.getDate(any<String>()) } returns null
        val detailDecimals = mapOf(
            "quantity" to BigDecimal("1"),
            "unit_price" to BigDecimal("80000.00"),
            "system_quantity" to BigDecimal("120"),
            "actual_quantity" to BigDecimal("118"),
            "difference_quantity" to BigDecimal("-2")
        )
        every { detailsResult.getBigDecimal(any<String>()) } answers { detailDecimals[firstArg()] }

        val result = TransactionRepository(dataSource).getTransactionDetail(6L)

        assertEquals("DRAFT", result?.status)
        val detail = result?.details?.single()
        assertEquals(6L, detail?.warehouseId)
        assertEquals("Kho 6", detail?.warehouseName)
        assertNull(detail?.targetWarehouseId)
        assertNull(detail?.targetWarehouseName)
        assertEquals(BigDecimal("1"), result?.summary?.totalQuantity)
        assertNull(result?.summary?.totalValue)
    }
}
