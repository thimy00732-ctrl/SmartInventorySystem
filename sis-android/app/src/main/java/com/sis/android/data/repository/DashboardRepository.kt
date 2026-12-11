package com.sis.android.data.repository

import com.sis.android.data.model.DashboardResponse
import com.sis.android.data.remote.ApiService

class DashboardRepository(
    private val apiService: ApiService
) {
    suspend fun getDashboard(
        warehouseId: Long?,
        categoryId: Long?,
        fromDate: String?,
        toDate: String?
    ): DashboardResponse {
        return apiService.getDashboard(
            warehouseId = warehouseId,
            categoryId = categoryId,
            fromDate = fromDate,
            toDate = toDate
        )
    }
}
