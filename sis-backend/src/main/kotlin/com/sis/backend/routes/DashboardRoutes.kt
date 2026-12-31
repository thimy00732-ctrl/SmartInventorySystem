package com.sis.backend.routes

import com.sis.backend.controller.DashboardController
import com.sis.backend.exception.ValidationException
import io.ktor.server.auth.jwt.JWTPrincipal
import com.sis.backend.security.requireStaffOrAdmin
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.principal
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.route
import java.time.LocalDate
import java.time.format.DateTimeParseException

fun Route.dashboardRoutes(dashboardController: DashboardController) {
    route(ApiRoutes.DASHBOARD) {
        requireStaffOrAdmin {
            get {
                val query = call.request.queryParameters
                val warehouseId = query["warehouseId"]?.toLongOrNull()
                    ?: if (query["warehouseId"].isNullOrBlank()) null
                    else throw ValidationException("Mã kho không hợp lệ.")
                val categoryId = query["categoryId"]?.toLongOrNull()
                    ?: if (query["categoryId"].isNullOrBlank()) null
                    else throw ValidationException("Mã danh mục không hợp lệ.")
                val fromDate = parseDate(query["fromDate"], "fromDate")
                val toDate = parseDate(query["toDate"], "toDate")
                val role = call.principal<JWTPrincipal>()?.payload?.getClaim("role")?.asString()
                    ?: throw ValidationException("Không xác định được quyền người dùng.")

                val result = dashboardController.getDashboard(
                    warehouseId = warehouseId,
                    categoryId = categoryId,
                    fromDate = fromDate,
                    toDate = toDate,
                    includeInventoryValue = role == "ADMIN"
                )

                call.respond(HttpStatusCode.OK, result)
            }
        }
    }
}

private fun parseDate(value: String?, fieldName: String): LocalDate? {
    if (value.isNullOrBlank()) return null
    return try {
        LocalDate.parse(value)
    } catch (_: DateTimeParseException) {
        throw ValidationException("$fieldName phải có định dạng yyyy-MM-dd.")
    }
}
