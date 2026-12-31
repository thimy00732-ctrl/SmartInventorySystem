package com.sis.backend.service

import com.sis.backend.dto.InventoryExpiryAlertItem
import com.sis.backend.repository.InventoryRepository
import com.sis.backend.repository.ProductRepository
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import kotlin.test.assertEquals

class InventoryExpiryAlertServiceTest {

    private val inventoryRepository = mockk<InventoryRepository>(relaxed = true)
    private val productRepository = mockk<ProductRepository>(relaxed = true)
    private val inventoryService = InventoryService(inventoryRepository, productRepository)

    @Test
    fun `test getExpiryAlerts counts alert levels correctly`() {
        val mockItems = listOf(
            InventoryExpiryAlertItem(
                inventoryId = 1,
                productId = 1,
                sku = "SKU001",
                productName = "Sản phẩm A",
                categoryName = "Bánh kẹo",
                warehouseId = 1,
                warehouseName = "Kho chính",
                batchCode = "LO001",
                expiryDate = "2026-12-15",
                daysRemaining = 4,
                alertLevel = "CRITICAL",
                stockQuantity = BigDecimal("10"),
                unit = "Hộp"
            ),
            InventoryExpiryAlertItem(
                inventoryId = 2,
                productId = 2,
                sku = "SKU002",
                productName = "Sản phẩm B",
                categoryName = "Bánh kẹo",
                warehouseId = 1,
                warehouseName = "Kho chính",
                batchCode = "LO002",
                expiryDate = "2026-12-28",
                daysRemaining = 17,
                alertLevel = "WARNING",
                stockQuantity = BigDecimal("20"),
                unit = "Hộp"
            )
        )

        every {
            inventoryRepository.getExpiryAlerts(
                warehouseId = 1,
                daysThreshold = 30,
                categoryId = null,
                supplierId = null,
                keyword = null,
                page = 1,
                size = 10
            )
        } returns Pair(mockItems, 2L)

        runBlocking {
            val response = inventoryService.getExpiryAlerts(
                warehouseId = 1,
                daysThreshold = 30,
                page = 1,
                size = 10
            )

            assertEquals(2, response.items.size)
            assertEquals(1, response.criticalCount)
            assertEquals(1, response.warningCount)
            assertEquals(0, response.infoCount)
            assertEquals("CRITICAL", response.items[0].alertLevel)
        }
    }
}
