package com.sis.backend.repository

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.math.BigDecimal
import java.sql.Connection
import java.sql.PreparedStatement
import java.sql.ResultSet
import java.time.LocalDate
import javax.sql.DataSource
import kotlin.test.Test

class StockLedgerRepositoryParameterBindingTest {

    @Test
    fun `getStockLedgerTotal binds filters after eleven date parameters`() {
        val dataSource = mockk<DataSource>()
        val connection = mockk<Connection>(relaxed = true)
        val statement = mockk<PreparedStatement>(relaxed = true)
        val resultSet = mockk<ResultSet>(relaxed = true)

        every { dataSource.connection } returns connection
        every { connection.prepareStatement(any<String>()) } returns statement
        every { statement.executeQuery() } returns resultSet
        every { resultSet.next() } returns true
        every { resultSet.getBigDecimal(any<String>()) } returns BigDecimal.ZERO

        StockLedgerRepository(dataSource).getStockLedgerTotal(
            fromDate = LocalDate.parse("2026-10-01"),
            toDate = LocalDate.parse("2026-10-31"),
            warehouseId = 3L,
            categoryId = 4L,
            keyword = "cáp"
        )

        verify { statement.setLong(12, 3L) }
        verify { statement.setLong(13, 4L) }
        verify { statement.setString(14, "%cáp%") }
        verify { statement.setString(15, "%cáp%") }
    }
}
