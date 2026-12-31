package com.sis.backend.routes

import com.sis.backend.controller.AlertController
import com.sis.backend.security.RolePolicy
import com.sis.backend.security.requireRole
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.route

/**
 * Khai báo các API cảnh báo tồn kho (UC34, UC35).
 * 
 * @param alertController Controller xử lý cảnh báo.
 */
fun Route.alertRoutes(
    alertController: AlertController
) {
    listOf("/api/inventory/alerts", "/api/alerts").forEach { prefix ->
        route(prefix) {
        
        /**
         * UC34: Lấy danh sách sản phẩm có tồn kho thấp.
         * 
         * GET /api/inventory/alerts/low-stock
         * 
         * ADMIN và STAFF đều được xem (RolePolicy.ALERTS_LOW_STOCK).
         */
        requireRole(*RolePolicy.ALERTS_LOW_STOCK.toTypedArray()) {
            get("/low-stock") {
                val categoryId = call.request.queryParameters["categoryId"]?.toLongOrNull()
                    ?: call.request.queryParameters["categoryId"]?.let {
                        throw IllegalArgumentException("categoryId không hợp lệ")
                    }
                val supplierId = call.request.queryParameters["supplierId"]?.toLongOrNull()
                    ?: call.request.queryParameters["supplierId"]?.let {
                        throw IllegalArgumentException("supplierId không hợp lệ")
                    }
                val keyword = call.request.queryParameters["keyword"]?.takeIf { it.isNotBlank() }
                val result = alertController.getLowStockAlerts(categoryId, supplierId, keyword)
                call.respond(HttpStatusCode.OK, result)
            }
        }
        
        /**
         * UC35: Lấy danh sách sản phẩm có tồn kho vượt mức.
         * 
         * GET /api/inventory/alerts/over-stock
         * 
         * ADMIN và STAFF đều được xem (RolePolicy.ALERTS_OVER_STOCK).
         */
        requireRole(*RolePolicy.ALERTS_OVER_STOCK.toTypedArray()) {
            get("/over-stock") {
                val categoryId = call.request.queryParameters["categoryId"]?.toLongOrNull()
                    ?: call.request.queryParameters["categoryId"]?.let {
                        throw IllegalArgumentException("categoryId không hợp lệ")
                    }
                val keyword = call.request.queryParameters["keyword"]?.takeIf { it.isNotBlank() }
                val result = alertController.getOverStockAlerts(categoryId, keyword)
                call.respond(HttpStatusCode.OK, result)
            }
        }
        
        /**
         * UC35: Lấy tổng quan cảnh báo.
         * 
         * GET /api/inventory/alerts/summary
         * 
         * ADMIN và STAFF đều được xem (RolePolicy.ALERTS_SUMMARY).
         */
        requireRole(*RolePolicy.ALERTS_SUMMARY.toTypedArray()) {
            get("/summary") {
                val categoryId = call.request.queryParameters["categoryId"]?.toLongOrNull()
                    ?: call.request.queryParameters["categoryId"]?.let {
                        throw IllegalArgumentException("categoryId không hợp lệ")
                    }
                val supplierId = call.request.queryParameters["supplierId"]?.toLongOrNull()
                    ?: call.request.queryParameters["supplierId"]?.let {
                        throw IllegalArgumentException("supplierId không hợp lệ")
                    }
                val keyword = call.request.queryParameters["keyword"]?.takeIf { it.isNotBlank() }
                val result = alertController.getAlertSummary(categoryId, supplierId, keyword)
                call.respond(HttpStatusCode.OK, result)
            }
        }
        }
    }
}
