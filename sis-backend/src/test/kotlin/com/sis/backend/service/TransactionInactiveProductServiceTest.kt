package com.sis.backend.service

import com.sis.backend.dto.CreateTransactionDetailRequest
import com.sis.backend.dto.CreateTransactionRequest
import com.sis.backend.entity.Product
import com.sis.backend.exception.ValidationException
import com.sis.backend.repository.ProductRepository
import com.sis.backend.repository.TransactionRepository
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import java.math.BigDecimal
import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertTrue

class TransactionInactiveProductServiceTest {
    @Test
    fun `create import rejects inactive product`() = runBlocking {
        val transactionRepository = mockk<TransactionRepository>()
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

        val exception = try {
            service.createImportDraft(
                CreateTransactionRequest(
                    transactionType = "IMPORT",
                    warehouseId = 1L,
                    details = listOf(
                        CreateTransactionDetailRequest(
                            productId = 3L,
                            quantity = BigDecimal.ONE
                        )
                    )
                ),
                userId = 9L
            )
            null
        } catch (e: ValidationException) {
            e
        }

        assertTrue(exception?.message?.contains("đã ngừng kinh doanh") == true)
        verify(exactly = 0) { transactionRepository.createDraft(any(), any()) }
    }
}
