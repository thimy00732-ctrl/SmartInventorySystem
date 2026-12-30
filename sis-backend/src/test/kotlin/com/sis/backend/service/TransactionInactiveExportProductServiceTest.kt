package com.sis.backend.service

import com.sis.backend.dto.CreateExportTransactionRequest
import com.sis.backend.dto.ExportTransactionItemRequest
import com.sis.backend.entity.Product
import com.sis.backend.exception.ValidationException
import com.sis.backend.repository.ProductRepository
import com.sis.backend.repository.TransactionRepository
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.math.BigDecimal
import java.time.LocalDateTime
import kotlin.test.assertTrue

class TransactionInactiveExportProductServiceTest {
    @Test
    fun `create export rejects inactive product with specific message`() {
        val transactionRepository = mockk<TransactionRepository>(relaxed = true)
        val productRepository = mockk<ProductRepository>()
        val service = TransactionService(transactionRepository, productRepository)
        val inactiveProduct = Product(
            productId = 3L,
            sku = "TEST-003",
            barcode = null,
            productName = "Sản phẩm ngừng",
            imageUrl = null,
            categoryId = null,
            supplierId = null,
            unit = "Cái",
            costPrice = BigDecimal("1000"),
            salePrice = BigDecimal("1500"),
            minStock = 0,
            maxStock = 100,
            isActive = false,
            createdAt = LocalDateTime.now(),
            updatedAt = LocalDateTime.now()
        )
        every { productRepository.findById(3L) } returns inactiveProduct

        val exception = assertThrows<ValidationException> {
            runBlocking {
                service.createExportDraft(
                    userId = 9L,
                    request = CreateExportTransactionRequest(
                        warehouseId = 1L,
                        subtype = "SALE",
                        items = listOf(
                            ExportTransactionItemRequest(
                                productId = 3L,
                                quantity = BigDecimal.ONE
                            )
                        )
                    )
                )
            }
        }

        assertTrue(exception.message?.contains("đã ngừng kinh doanh") == true)
        verify(exactly = 0) {
            transactionRepository.createExportDraftTransaction(any(), any())
        }
    }
}
