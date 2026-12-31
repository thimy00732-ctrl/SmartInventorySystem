package com.sis.backend.service

import com.sis.backend.entity.Inventory
import com.sis.backend.exception.InvalidReservedQuantityException
import com.sis.backend.exception.ResourceNotFoundException
import com.sis.backend.repository.InventoryRepository
import com.sis.backend.repository.ProductRepository
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

class ReservedQuantityServiceTest {
    private lateinit var inventoryRepository: InventoryRepository
    private lateinit var service: InventoryService

    @BeforeEach
    fun setUp() {
        inventoryRepository = mockk()
        service = InventoryService(inventoryRepository, mockk<ProductRepository>())
    }

    @Test
    fun `maps updated reserved and available quantities`() = runBlocking {
        every { inventoryRepository.updateReserved(1L, 1) } returns inventory(
            stockQuantity = 100,
            reservedQuantity = 1,
            availableQuantity = 99
        )

        val result = service.updateReservedQuantity(1L, 1)

        assertEquals(1L, result.inventoryId)
        assertEquals(100, result.stockQuantity)
        assertEquals(1, result.reservedQuantity)
        assertEquals(99, result.availableQuantity)
    }

    @Test
    fun `converts repository quantity validation error`() {
        every {
            inventoryRepository.updateReserved(1L, 101)
        } throws IllegalArgumentException("Số lượng giữ chỗ vượt quá tồn kho hiện tại.")

        assertThrows(InvalidReservedQuantityException::class.java) {
            runBlocking { service.updateReservedQuantity(1L, 101) }
        }
    }

    @Test
    fun `reports missing inventory row`() {
        every { inventoryRepository.updateReserved(999L, 0) } returns null

        assertThrows(ResourceNotFoundException::class.java) {
            runBlocking { service.updateReservedQuantity(999L, 0) }
        }
    }

    private fun inventory(
        stockQuantity: Int,
        reservedQuantity: Int,
        availableQuantity: Int
    ) = Inventory(
        inventoryId = 1L,
        warehouseId = 1L,
        warehouseName = "Kho test",
        productId = 1L,
        productName = "Sản phẩm test",
        sku = "TEST-001",
        barcode = null,
        categoryId = null,
        categoryName = null,
        supplierId = null,
        supplierName = null,
        unit = "cái",
        batchCode = "",
        manufactureDate = null,
        expiryDate = null,
        stockQuantity = stockQuantity,
        reservedQuantity = reservedQuantity,
        availableQuantity = availableQuantity,
        updatedAt = LocalDateTime.of(2026, 11, 30, 12, 0)
    )
}
