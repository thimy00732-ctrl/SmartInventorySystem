package com.sis.backend.service

import com.sis.backend.dto.DashboardResponse
import com.sis.backend.dto.DashboardProductStatisticsResponse
import com.sis.backend.exception.ValidationException
import com.sis.backend.repository.DashboardRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

class DashboardService(
    private val dashboardRepository: DashboardRepository,
    private val nearExpiryDays: Int = 30
) {
    suspend fun getDashboard(
        warehouseId: Long?,
        categoryId: Long?,
        fromDate: LocalDate?,
        toDate: LocalDate?,
        includeInventoryValue: Boolean
    ): DashboardResponse = withContext(Dispatchers.IO) {
        validateFilters(warehouseId, categoryId, fromDate, toDate)

        val today = LocalDate.now()
        val effectiveFromDate = fromDate ?: today.minusDays(29)
        val effectiveToDate = toDate ?: today
        val toExclusive = effectiveToDate.plusDays(1)

        val movementSeries = dashboardRepository.getMovementSeries(
            warehouseId,
            categoryId,
            effectiveFromDate,
            toExclusive
        )
        val movementByDate = movementSeries.associateBy { it.date }
        val completeMovementSeries = generateSequence(effectiveFromDate) { date ->
            val next = date.plusDays(1)
            if (next <= effectiveToDate) next else null
        }.map { date ->
            movementByDate[date.toString()]
                ?: com.sis.backend.dto.DashboardMovementPointResponse(
                    date = date.toString(),
                    importQuantity = 0,
                    exportQuantity = 0
                )
        }.toList()

        val kpis = dashboardRepository.getKpis(warehouseId, categoryId, nearExpiryDays)

        DashboardResponse(
            updatedAt = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
            filters = dashboardRepository.getFilterOptions(),
            kpis = kpis,
            productStatistics = DashboardProductStatisticsResponse(
                activeProductCount = kpis.activeProductCount,
                inventoryProductCount = kpis.inventoryProductCount
            ),
            transactionStatistics = dashboardRepository.getTransactionStatistics(
                warehouseId,
                categoryId,
                effectiveFromDate,
                toExclusive
            ),
            inventoryValue = if (includeInventoryValue) {
                dashboardRepository.getInventoryValue(warehouseId, categoryId)
            } else {
                null
            },
            movementSeries = completeMovementSeries,
            warehouseMovementSeries = dashboardRepository.getWarehouseMovementSeries(
                warehouseId,
                categoryId,
                effectiveFromDate,
                toExclusive
            ),
            topMovingProducts = dashboardRepository.getTopMovingProducts(
                warehouseId,
                categoryId,
                effectiveFromDate,
                toExclusive
            ),
            lowStockProducts = dashboardRepository.getLowStockProducts(warehouseId, categoryId),
            overStockProducts = dashboardRepository.getOverStockProducts(
                warehouseId,
                categoryId,
                includeInventoryValue
            ),
            expiringLots = dashboardRepository.getExpiringLots(
                warehouseId,
                categoryId,
                nearExpiryDays
            )
        )
    }

    private fun validateFilters(
        warehouseId: Long?,
        categoryId: Long?,
        fromDate: LocalDate?,
        toDate: LocalDate?
    ) {
        if (warehouseId != null && warehouseId <= 0) {
            throw ValidationException("Mã kho không hợp lệ.")
        }
        if (categoryId != null && categoryId <= 0) {
            throw ValidationException("Mã danh mục không hợp lệ.")
        }
        if ((fromDate == null) != (toDate == null)) {
            throw ValidationException("fromDate và toDate phải được truyền cùng nhau.")
        }
        if (fromDate != null && toDate != null) {
            if (fromDate.isAfter(toDate)) {
                throw ValidationException("fromDate không được lớn hơn toDate.")
            }
            if (ChronoUnit.DAYS.between(fromDate, toDate) > 366) {
                throw ValidationException("Khoảng thời gian không được vượt quá 366 ngày.")
            }
        }
    }
}
