package com.sis.backend.routes

import com.sis.backend.dto.ReportFilter
import com.sis.backend.service.ReportExportService
import com.sis.backend.service.ReportService
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.route
import io.ktor.server.auth.authenticate
import com.sis.backend.security.AuthContract
import com.sis.backend.security.getUserRole
import com.sis.backend.security.getUserId
import com.sis.backend.entity.UserRole

fun Route.reportRoutes(reportService: ReportService, exportService: ReportExportService) {
    authenticate(AuthContract.PROVIDER) {
        route("/api/reports") {
        get("/filter-options") {
            call.respond(reportService.batchCodes())
        }
        get("/inventory-summary") {
            val filter = parseReportFilter(call)
            val page = parsePaginationParameter(call.request.queryParameters["page"], "page", 1)
            val size = parsePaginationParameter(call.request.queryParameters["size"], "size", 10)
            call.respond(reportService.inventorySummary(filter, page, size))
        }
        get("/imports") {
            val filter = parseReportFilter(call)
            val page = parsePaginationParameter(call.request.queryParameters["page"], "page", 1)
            val size = parsePaginationParameter(call.request.queryParameters["size"], "size", 10)
            call.respond(reportService.imports(filter, page, size))
        }
        get("/exports") {
            val filter = parseReportFilter(call)
            val page = parsePaginationParameter(call.request.queryParameters["page"], "page", 1)
            val size = parsePaginationParameter(call.request.queryParameters["size"], "size", 10)
            call.respond(reportService.exports(filter, page, size))
        }
        get("/inventory-movements") {
            val filter = parseReportFilter(call)
            val page = parsePaginationParameter(call.request.queryParameters["page"], "page", 1)
            val size = parsePaginationParameter(call.request.queryParameters["size"], "size", 10)
            call.respond(reportService.movements(filter, page, size))
        }
        get("/expiring-inventory") {
            val filter = parseReportFilter(call)
            val page = parsePaginationParameter(call.request.queryParameters["page"], "page", 1)
            val size = parsePaginationParameter(call.request.queryParameters["size"], "size", 10)
            call.respond(reportService.expiring(filter, page, size))
        }
        get("/stocktake-discrepancies") {
            val role = call.getUserRole()
            if (role != UserRole.ADMIN) {
                call.respond(HttpStatusCode.Forbidden, mapOf("message" to "Chỉ ADMIN được truy cập báo cáo kiểm kê."))
                return@get
            }
            val filter = parseReportFilter(call)
            val page = parsePaginationParameter(call.request.queryParameters["page"], "page", 1)
            val size = parsePaginationParameter(call.request.queryParameters["size"], "size", 10)
            call.respond(reportService.stocktake(filter, page, size))
        }

        get("/{reportType}/export/excel") {
            val reportType = call.parameters["reportType"].orEmpty()
            if (!supportedReportTypes.contains(reportType)) {
                call.respond(HttpStatusCode.BadRequest, mapOf("message" to "Loại báo cáo không hợp lệ."))
                return@get
            }
            val role = call.getUserRole()
            if (reportType == "stocktake-discrepancies" && role != UserRole.ADMIN) {
                call.respond(HttpStatusCode.Forbidden, mapOf("message" to "Chỉ ADMIN được xuất báo cáo kiểm kê."))
                return@get
            }
            val filter = parseReportFilter(call)
            val title = reportTitles[reportType].orEmpty()
            val rows = allRows(reportService, reportType, filter)
            val filterDescription = reportService.filterDescription(filter)
            val exporterName = reportService.exporterName(call.getUserId())
            val bytes = exportService.excel(reportType, title, rows, filterDescription, exporterName)
            val fileName = "$reportType-${System.currentTimeMillis()}.xlsx"
            call.response.header(HttpHeaders.ContentDisposition, "attachment; filename=\"$fileName\"")
            call.respondBytes(bytes, ContentType.parse("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
        }

        get("/{reportType}/export/pdf") {
            val reportType = call.parameters["reportType"].orEmpty()
            if (!supportedReportTypes.contains(reportType)) {
                call.respond(HttpStatusCode.BadRequest, mapOf("message" to "Loại báo cáo không hợp lệ."))
                return@get
            }
            val role = call.getUserRole()
            if (reportType == "stocktake-discrepancies" && role != UserRole.ADMIN) {
                call.respond(HttpStatusCode.Forbidden, mapOf("message" to "Chỉ ADMIN được xuất báo cáo kiểm kê."))
                return@get
            }
            val filter = parseReportFilter(call)
            val title = reportTitles[reportType].orEmpty()
            val rows = allRows(reportService, reportType, filter)
            val filterDescription = reportService.filterDescription(filter)
            val exporterName = reportService.exporterName(call.getUserId())
            val bytes = exportService.pdf(reportType, title, rows, filterDescription, exporterName)
            val fileName = "$reportType-${System.currentTimeMillis()}.pdf"
            call.response.header(HttpHeaders.ContentDisposition, "attachment; filename=\"$fileName\"")
            call.respondBytes(bytes, ContentType.Application.Pdf)
        }
        }
    }
}

private val supportedReportTypes = setOf(
    "inventory-summary", "imports", "exports", "inventory-movements",
    "expiring-inventory", "stocktake-discrepancies"
)

private val reportTitles = mapOf(
    "inventory-summary" to "Báo cáo tồn kho nhập xuất tồn",
    "imports" to "Báo cáo chi tiết nhập kho",
    "exports" to "Báo cáo chi tiết xuất kho",
    "inventory-movements" to "Báo cáo biến động kho",
    "expiring-inventory" to "Báo cáo hàng cận hạn",
    "stocktake-discrepancies" to "Báo cáo chênh lệch kiểm kê"
)

internal fun parsePaginationParameter(value: String?, name: String, default: Int): Int =
    value?.let {
        it.toIntOrNull() ?: throw IllegalArgumentException("$name phải là số nguyên.")
    } ?: default

private fun allRows(reportService: ReportService, reportType: String, filter: ReportFilter): List<*> =
    when (reportType) {
        "inventory-summary" -> reportService.inventorySummaryAll(filter)
        "imports" -> reportService.importsAll(filter)
        "exports" -> reportService.exportsAll(filter)
        "inventory-movements" -> reportService.movementsAll(filter)
        "expiring-inventory" -> reportService.expiringAll(filter)
        "stocktake-discrepancies" -> reportService.stocktakeAll(filter)
        else -> emptyList<Any>()
    }

private fun parseReportFilter(call: ApplicationCall): ReportFilter {
    val query = call.request.queryParameters
    fun long(name: String): Long? = query[name]?.let { value ->
        value.toLongOrNull() ?: throw IllegalArgumentException("$name phải là số nguyên.")
    }
    fun int(name: String): Int? = query[name]?.let { value ->
        value.toIntOrNull() ?: throw IllegalArgumentException("$name phải là số nguyên.")
    }
    return ReportFilter(
        warehouseId = long("warehouseId"),
        productId = long("productId"),
        categoryId = long("categoryId"),
        supplierId = long("supplierId"),
        userId = long("userId"),
        transactionId = long("transactionId"),
        fromDate = query["fromDate"]?.takeIf { it.isNotBlank() },
        toDate = query["toDate"]?.takeIf { it.isNotBlank() },
        transactionType = query["transactionType"]?.takeIf { it.isNotBlank() },
        transactionSubtype = query["transactionSubtype"]?.takeIf { it.isNotBlank() },
        status = query["status"]?.takeIf { it.isNotBlank() },
        batchCode = query["batchCode"]?.takeIf { it.isNotBlank() },
        expiryFrom = query["expiryFrom"]?.takeIf { it.isNotBlank() },
        expiryTo = query["expiryTo"]?.takeIf { it.isNotBlank() },
        expiringDays = int("expiringDays")
    )
}
