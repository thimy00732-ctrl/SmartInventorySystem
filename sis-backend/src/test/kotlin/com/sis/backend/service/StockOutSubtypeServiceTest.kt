package com.sis.backend.service

import com.sis.backend.dto.CreateExportTransactionRequest
import com.sis.backend.dto.ExportTransactionItemRequest
import com.sis.backend.entity.TransactionSubtype
import com.sis.backend.exception.ValidationException
import com.sis.backend.repository.TransactionRepository
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.math.BigDecimal
import kotlin.test.assertEquals

class StockOutSubtypeServiceTest {

    private val transactionRepository = mockk<TransactionRepository>(relaxed = true)
    private val transactionService = TransactionService(transactionRepository)

    @Test
    fun `test TransactionSubtype enum mapping`() {
        assertEquals("Bán hàng", TransactionSubtype.SALE.displayName)
        assertEquals("Hủy / Thanh lý hàng", TransactionSubtype.DISPOSAL.displayName)
        assertEquals("Xuất chuyển nội bộ", TransactionSubtype.INTERNAL.displayName)
        assertEquals("Khác", TransactionSubtype.OTHER.displayName)

        assertEquals(TransactionSubtype.SALE, TransactionSubtype.fromCode("SALE"))
        assertEquals(TransactionSubtype.INTERNAL, TransactionSubtype.fromCode("internal"))
        assertEquals(null, TransactionSubtype.fromCode("INVALID"))
    }

    @Test
    fun `test createExportDraft throws ValidationException when INTERNAL subtype lacks targetWarehouseId`() {
        val request = CreateExportTransactionRequest(
            warehouseId = 1,
            targetWarehouseId = null,
            subtype = "INTERNAL",
            items = listOf(
                ExportTransactionItemRequest(productId = 1, quantity = BigDecimal("10"))
            )
        )

        assertThrows<ValidationException> {
            runBlocking {
                transactionService.createExportDraft(1, request)
            }
        }
    }

    @Test
    fun `test createExportDraft throws ValidationException when INTERNAL subtype has same source and target warehouse`() {
        val request = CreateExportTransactionRequest(
            warehouseId = 1,
            targetWarehouseId = 1,
            subtype = "INTERNAL",
            items = listOf(
                ExportTransactionItemRequest(productId = 1, quantity = BigDecimal("10"))
            )
        )

        assertThrows<ValidationException> {
            runBlocking {
                transactionService.createExportDraft(1, request)
            }
        }
    }

    @Test
    fun `test createExportDraft throws ValidationException when DISPOSAL subtype lacks note`() {
        val request = CreateExportTransactionRequest(
            warehouseId = 1,
            subtype = "DISPOSAL",
            note = "",
            items = listOf(
                ExportTransactionItemRequest(productId = 1, quantity = BigDecimal("5"))
            )
        )

        assertThrows<ValidationException> {
            runBlocking {
                transactionService.createExportDraft(1, request)
            }
        }
    }
}
