package com.sis.backend.routes

import com.sis.backend.repository.WarehouseRepository
import com.sis.backend.security.RolePolicy
import com.sis.backend.security.requireRole
import io.ktor.http.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import javax.sql.DataSource

/**
 * WarehouseRoutes: API kho hàng
 * - GET /api/warehouses — Lấy danh sách kho (dùng cho dropdown)
 */
fun Route.warehouseRoutes(dataSource: DataSource) {
    val warehouseRepository = WarehouseRepository(dataSource)

    route("/api/warehouses") {

        /**
         * GET /api/warehouses
         * Lấy danh sách kho đang hoạt động (dùng cho dropdown chọn kho).
         * Cả ADMIN và WAREHOUSE_STAFF đều có quyền xem (cho phép gọi công khai để phục vụ dropdown).
         *
         * Response (200 OK):
         * [
         *   { "warehouseId": 1, "warehouseName": "Kho trung tâm", "location": "Quy Nhon" },
         *   ...
         * ]
         */
        get {
            val warehouses = warehouseRepository.findAllActiveForDropdown()
            call.respond(HttpStatusCode.OK, warehouses)
        }
    }
}
