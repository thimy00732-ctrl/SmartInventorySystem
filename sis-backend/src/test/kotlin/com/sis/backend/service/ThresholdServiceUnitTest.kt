package com.sis.backend.service

import com.sis.backend.dto.ProductThresholdResponse
import com.sis.backend.dto.UpdateThresholdRequest
import com.sis.backend.entity.Product
import com.sis.backend.exception.InvalidThresholdException
import com.sis.backend.repository.ProductRepository
import com.sis.backend.repository.ThresholdRepository
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.LocalDateTime

class ThresholdServiceUnitTest {
    private lateinit var productRepository: ProductRepository
    private lateinit var thresholdRepository: ThresholdRepository
    private lateinit var service: ThresholdService

    @BeforeEach
    fun setUp() {
        productRepository = mockk()
        thresholdRepository = mockk()
        service = ThresholdService(productRepository, thresholdRepository)
    }

    @Test
    fun `updates thresholds and returns refreshed alert level`() = runBlocking {
        every { productRepository.findById(101L) } returns activeProduct()
        every { productRepository.updateThresholds(101L, 10, 100) } returns true
        every {
            thresholdRepository.findProductsWithThresholds(null, null, null, 101L)
        } returns listOf(
            ProductThresholdResponse(
                productId = 101L,
                sku = "TEST-101",
                productName = "Sản phẩm test",
                unit = "cái",
                totalStock = 8,
                totalReserved = 1,
                totalAvailable = 7,
                minStock = 10,
                maxStock = 100,
                alertLevel = "LOW"
            )
        )

        val result = service.updateThresholds(
            101L,
            UpdateThresholdRequest(minStock = 10, maxStock = 100)
        )

        assertEquals(101L, result.productId)
        assertEquals(10, result.minStock)
        assertEquals(100, result.maxStock)
        assertEquals(8, result.totalStock)
        assertEquals("LOW", result.alertLevel)
    }

    @Test
    fun `rejects invalid minimum before accessing repositories`() {
        assertThrows(InvalidThresholdException::class.java) {
            runBlocking {
                service.updateThresholds(
                    101L,
                    UpdateThresholdRequest(minStock = -1, maxStock = 100)
                )
            }
        }

        verify(exactly = 0) { productRepository.findById(any()) }
    }

    @Test
    fun `rejects maximum below minimum before accessing repositories`() {
        assertThrows(InvalidThresholdException::class.java) {
            runBlocking {
                service.updateThresholds(
                    101L,
                    UpdateThresholdRequest(minStock = 100, maxStock = 50)
                )
            }
        }

        verify(exactly = 0) { productRepository.findById(any()) }
    }

    private fun activeProduct() = Product(
        productId = 101L,
        sku = "TEST-101",
        barcode = null,
        productName = "Sản phẩm test",
        imageUrl = null,
        categoryId = null,
        supplierId = null,
        unit = "cái",
        costPrice = BigDecimal.ZERO,
        salePrice = BigDecimal.ZERO,
        minStock = 1,
        maxStock = 100,
        isActive = true,
        createdAt = LocalDateTime.of(2026, 11, 30, 12, 0),
        updatedAt = LocalDateTime.of(2026, 11, 30, 12, 0)
    )
}
