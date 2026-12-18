package com.sis.android.ui.dashboard

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sis.android.data.model.*
import com.sis.android.ui.viewmodel.DashboardDateRange
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.math.BigDecimal

@RunWith(AndroidJUnit4::class)
class DashboardScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<DashboardTestActivity>()

    @Test
    fun adminDashboardShowsInventoryValueAndAlertTabs() {
        composeRule.setContent {
            DashboardContent(
                data = dashboardData(),
                isAdmin = true,
                warehouseId = null,
                categoryId = null,
                dateRange = DashboardDateRange.LAST_30_DAYS,
                onWarehouseSelected = {},
                onCategorySelected = {},
                onDateRangeSelected = {}
            )
        }

        composeRule.onNodeWithText("Giá trị tồn kho").assertIsDisplayed()
        composeRule.onNodeWithText("2 SKU có tồn trong phạm vi lọc").assertIsDisplayed()
        composeRule.onNodeWithText("1.250.000", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Theo kho").performClick()
        composeRule.onNodeWithText("Kho A").assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard-list").performScrollToNode(hasText("Cảnh báo chi tiết"))
        composeRule.onNodeWithText("Sắp hết").performClick()
        composeRule.onNodeWithText("SP-LOW").performScrollTo()
        composeRule.onNodeWithText("SP-LOW").assertIsDisplayed()
        composeRule.onNodeWithText("Tồn 2 · Khả dụng 1 · Min 10").performScrollTo()
        composeRule.onNodeWithText("Tồn 2 · Khả dụng 1 · Min 10").assertIsDisplayed()
        composeRule.onNodeWithText("Thiếu 8").performScrollTo()
        composeRule.onNodeWithText("Thiếu 8").assertIsDisplayed()
        composeRule.onNodeWithText("Vượt mức").performClick()
        composeRule.onNodeWithText("SP-HIGH").performScrollTo()
        composeRule.onNodeWithText("SP-HIGH").assertIsDisplayed()
        composeRule.onNodeWithText("Tồn 100 · Max 50").performScrollTo()
        composeRule.onNodeWithText("Tồn 100 · Max 50").assertIsDisplayed()
        composeRule.onNodeWithText("Vượt 50", substring = true).performScrollTo()
        composeRule.onNodeWithText("Vượt 50", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Cận hạn").performClick()
        composeRule.onNodeWithText("LOT-EXP").performScrollTo()
        composeRule.onNodeWithText("LOT-EXP").assertIsDisplayed()
        composeRule.onNodeWithText("HSD 2026-12-20 · Tồn 5 · Khả dụng 4").assertIsDisplayed()
        composeRule.onNodeWithText("Sắp hết hạn · còn 9 ngày").assertIsDisplayed()
        composeRule.onNodeWithText("LOT-EXPIRED").performScrollTo()
        composeRule.onNodeWithText("LOT-EXPIRED").assertIsDisplayed()
        composeRule.onNodeWithText("Đã hết hạn 2 ngày").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Nhập 1 phiếu · 12 sản phẩm").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Tổng 19 · +12 / -7").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun staffDashboardHidesInventoryValue() {
        composeRule.setContent {
            DashboardContent(
                data = dashboardData(),
                isAdmin = false,
                warehouseId = null,
                categoryId = null,
                dateRange = DashboardDateRange.LAST_30_DAYS,
                onWarehouseSelected = {},
                onCategorySelected = {},
                onDateRangeSelected = {}
            )
        }

        composeRule.onAllNodesWithText("Giá trị tồn kho").assertCountEquals(0)
        composeRule.onNodeWithTag("dashboard-list").performScrollToNode(hasText("Sắp hết"))
        composeRule.onNodeWithText("Vượt mức").performClick()
        composeRule.onNodeWithText("SP-HIGH").performScrollTo()
        composeRule.onNodeWithText("SP-HIGH").assertIsDisplayed()
        composeRule.onNodeWithText("Tồn 100 · Max 50").performScrollTo()
        composeRule.onNodeWithText("Tồn 100 · Max 50").assertIsDisplayed()
        composeRule.onAllNodesWithText("1.250.000", substring = true).assertCountEquals(0)
    }

    @Test
    fun dashboardFilterSelectionsArePropagatedToCallbacks() {
        var selectedWarehouse: Long? = null
        var selectedCategory: Long? = null
        var selectedDateRange: DashboardDateRange? = null
        val data = dashboardData().copy(
            filters = DashboardFilters(
                warehouses = listOf(DashboardWarehouseOption(301, "Kho A")),
                categories = listOf(DashboardCategoryOption(302, "Danh mục B"))
            )
        )

        composeRule.setContent {
            DashboardContent(
                data = data,
                isAdmin = false,
                warehouseId = null,
                categoryId = null,
                dateRange = DashboardDateRange.LAST_30_DAYS,
                onWarehouseSelected = { selectedWarehouse = it },
                onCategorySelected = { selectedCategory = it },
                onDateRangeSelected = { selectedDateRange = it }
            )
        }

        composeRule.onNodeWithText("Tất cả Kho").performClick()
        composeRule.onNodeWithText("Kho A").performClick()
        composeRule.onNodeWithText("Tất cả Danh mục").performClick()
        composeRule.onNodeWithText("Danh mục B").performClick()
        composeRule.onNodeWithText("7 ngày qua").performClick()
        composeRule.runOnIdle {
            assertEquals(301L, selectedWarehouse)
            assertEquals(302L, selectedCategory)
            assertEquals(DashboardDateRange.LAST_7_DAYS, selectedDateRange)
        }
    }

    private fun dashboardData() = DashboardResponse(
        updatedAt = "2026-12-11T10:00:00",
        filters = DashboardFilters(emptyList(), emptyList()),
        kpis = DashboardKpis(
            activeProductCount = 3,
            lowStockCount = 1,
            overStockCount = 1,
            expiringLotCount = 1,
            expiringProductQuantity = 5,
            expiredLotCount = 1,
            expiredProductQuantity = 2,
            nearExpiryDays = 30
        ),
        productStatistics = DashboardProductStatistics(
            activeProductCount = 2,
            inventoryProductCount = 2
        ),
        transactionStatistics = DashboardTransactionStatistics(
            importSlipCount = 1,
            importQuantity = 12,
            exportSlipCount = 1,
            exportQuantity = 7
        ),
        inventoryValue = DashboardInventoryValue(
            totalValue = BigDecimal("1250000"),
            totalQuantity = 100,
            productCount = 3
        ),
        movementSeries = listOf(DashboardMovementPoint("2026-12-11", 12, 7)),
        warehouseMovementSeries = listOf(DashboardWarehouseMovement(1, "Kho A", 12, 7)),
        topMovingProducts = listOf(
            DashboardTopMovingProduct(1, "SP-MOVE", "Sản phẩm biến động", 12, 7, 19)
        ),
        lowStockProducts = listOf(
            DashboardLowStockProduct(1, "SP-LOW", "Sản phẩm sắp hết", 1, "Kho A", 2, 1, 10, 8)
        ),
        overStockProducts = listOf(
            DashboardOverStockProduct(2, "SP-HIGH", "Sản phẩm vượt mức", 1, "Kho A", 100, 50, 50, BigDecimal("500000"))
        ),
        expiringLots = listOf(
            DashboardExpiringLot(
                inventoryId = 1,
                batchCode = "LOT-EXP",
                noBatch = false,
                productId = 3,
                sku = "SP-EXP",
                productName = "Sản phẩm cận hạn",
                warehouseId = 1,
                warehouseName = "Kho A",
                manufactureDate = "2026-01-01",
                expiryDate = "2026-12-20",
                daysUntilExpiry = 9,
                stockQuantity = 5,
                availableQuantity = 4,
                status = "NEAR_EXPIRY"
            ),
            DashboardExpiringLot(
                inventoryId = 2,
                batchCode = "LOT-EXPIRED",
                noBatch = false,
                productId = 4,
                sku = "SP-EXP-OLD",
                productName = "Sản phẩm đã hết hạn",
                warehouseId = 1,
                warehouseName = "Kho A",
                manufactureDate = "2025-01-01",
                expiryDate = "2026-12-09",
                daysUntilExpiry = -2,
                stockQuantity = 3,
                availableQuantity = 2,
                status = "EXPIRED"
            )
        )
    )
}
