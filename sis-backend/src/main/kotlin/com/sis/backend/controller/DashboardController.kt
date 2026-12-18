package com.sis.backend.controller

import com.sis.backend.dto.DashboardResponse
import com.sis.backend.service.DashboardService
import java.time.LocalDate

class DashboardController(
    private val dashboardService: DashboardService
) {
    suspend fun getDashboard(
        warehouseId: Long?,
        categoryId: Long?,
        fromDate: LocalDate?,
        toDate: LocalDate?,
        includeInventoryValue: Boolean
    ): DashboardResponse {
        return dashboardService.getDashboard(
            warehouseId,
            categoryId,
            fromDate,
            toDate,
            includeInventoryValue
        )
    }
}
