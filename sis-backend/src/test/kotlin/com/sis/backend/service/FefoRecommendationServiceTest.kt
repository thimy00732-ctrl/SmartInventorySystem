package com.sis.backend.service

import com.sis.backend.dto.FefoRecommendationItem
import com.sis.backend.repository.InventoryRepository
import com.sis.backend.repository.ProductRepository
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FefoRecommendationServiceTest {

    private val inventoryRepository = mockk<InventoryRepository>(relaxed = true)
    private val productRepository = mockk<ProductRepository>(relaxed = true)
    private val inventoryService = InventoryService(inventoryRepository, productRepository)

    @Test
    fun `test recommendFefoBatches allocates from earliest expiry date first`() {
        val warehouseId = 1L
        val productId = 1L
        val requestedQty = BigDecimal("15")

        val mockBatches = listOf(
            FefoRecommendationItem(
                inventoryId = 1,
                productId = productId,
                warehouseId = warehouseId,
                batchCode = "LO001",
                expiryDate = "2026-12-20",
                daysRemaining = 9,
                availableQuantity = BigDecimal("10"),
                allocatedQuantity = BigDecimal.ZERO
            ),
            FefoRecommendationItem(
                inventoryId = 2,
                productId = productId,
                warehouseId = warehouseId,
                batchCode = "LO002",
                expiryDate = "2027-01-15",
                daysRemaining = 35,
                availableQuantity = BigDecimal("20"),
                allocatedQuantity = BigDecimal.ZERO
            )
        )

        every { inventoryRepository.getFefoBatchesForProduct(warehouseId, productId) } returns mockBatches

        runBlocking {
            val response = inventoryService.recommendFefoBatches(warehouseId, productId, requestedQty)

            assertTrue(response.isFullyAllocated)
            assertEquals(2, response.allocations.size)
            assertEquals("LO001", response.allocations[0].batchCode)
            assertEquals(BigDecimal("10"), response.allocations[0].allocatedQuantity)
            assertEquals("LO002", response.allocations[1].batchCode)
            assertEquals(BigDecimal("5"), response.allocations[1].allocatedQuantity)
        }
    }
}
