package com.sis.backend.service

import com.sis.backend.dto.TransactionMovementResponse
import com.sis.backend.repository.TransactionRepository
import com.sis.backend.util.DeltaCalculator
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import kotlin.test.assertEquals

class StockOutHistoryServiceTest {

    private val transactionRepository = mockk<TransactionRepository>(relaxed = true)
    private val transactionService = TransactionService(transactionRepository)

    @Test
    fun `test getMovementLabel for EXPORT subtypes`() {
        assertEquals("Xuất bán hàng", DeltaCalculator.getMovementLabel("EXPORT", "SALE"))
        assertEquals("Xuất hủy / thanh lý", DeltaCalculator.getMovementLabel("EXPORT", "DISPOSAL"))
        assertEquals("Xuất chuyển nội bộ", DeltaCalculator.getMovementLabel("EXPORT", "INTERNAL"))
        assertEquals("Xuất kho khác", DeltaCalculator.getMovementLabel("EXPORT", "OTHER"))
    }

    @Test
    fun `test getExportMovements calls repository with EXPORT type`() {
        val mockItems = listOf(
            TransactionMovementResponse(
                transactionId = 1,
                transactionType = "EXPORT",
                transactionSubtype = "SALE",
                status = "COMPLETED",
                txTime = "2026-12-11 10:00:00",
                productId = 1,
                sku = "SKU001",
                productName = "Sản phẩm test",
                unit = "Cái",
                batchCode = "LO001",
                quantity = BigDecimal("10"),
                differenceQuantity = null,
                warehouseId = 1,
                warehouseName = "Kho chính",
                targetWarehouseId = null,
                targetWarehouseName = null,
                createdById = 1,
                createdByName = "Admin",
                delta = BigDecimal("-10"),
                movementLabel = "Xuất bán hàng",
                affectsStock = true
            )
        )

        every {
            transactionRepository.getTransactionMovements(
                productId = null,
                warehouseId = 1,
                type = "EXPORT",
                status = null,
                userId = null,
                fromDate = null,
                toDate = null,
                sortBy = "txTime",
                sortDir = "DESC",
                page = 1,
                size = 10
            )
        } returns Pair(mockItems, 1L)

        runBlocking {
            val result = transactionService.getTransactionMovements(
                warehouseId = 1,
                type = "EXPORT",
                page = 1,
                size = 10
            )

            assertEquals(1, result.items.size)
            assertEquals("EXPORT", result.items[0].transactionType)
            assertEquals("Xuất bán hàng", result.items[0].movementLabel)
        }
    }
}
