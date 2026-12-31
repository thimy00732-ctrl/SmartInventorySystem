package com.sis.backend.routes

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.sis.backend.config.configureStatusPages
import com.sis.backend.controller.TransactionController
import com.sis.backend.dto.TransactionPrintResponse
import com.sis.backend.entity.UserRole
import com.sis.backend.security.AuthContract
import com.sis.backend.security.configureAuthentication
import com.sis.backend.service.TransactionService
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.install
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.routing.routing
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TransactionPrintRoutesTest {
    private val service = mockk<TransactionService>()

    private fun token(role: UserRole): String {
        val secret = System.getenv("JWT_SECRET_KEY")
            ?: "smart-inventory-secret-key-do-not-use-in-production"
        return JWT.create()
            .withIssuer("smart-inventory-system")
            .withSubject("1")
            .withClaim("email", "test@example.test")
            .withClaim(AuthContract.ROLE_CLAIM, role.name)
            .withClaim("type", "access")
            .sign(Algorithm.HMAC256(secret))
    }

    private fun ApplicationTestBuilder.configureRoutes() {
        val controller = TransactionController(service)
        application {
            configureStatusPages()
            configureAuthentication()
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
            routing { transactionRoutes(controller) }
        }
    }

    @Test
    fun `print data endpoint requires authentication`() = testApplication {
        configureRoutes()

        assertEquals(HttpStatusCode.Unauthorized, client.get("/api/transactions/9/print").status)
    }

    @Test
    fun `staff can retrieve print data for a transaction`() = testApplication {
        configureRoutes()
        coEvery { service.getPrintData(9L) } returns printResponse("STOCKTAKE")

        val response = client.get("/api/transactions/9/print") {
            header(HttpHeaders.Authorization, "Bearer ${token(UserRole.WAREHOUSE_STAFF)}")
        }

        assertEquals(HttpStatusCode.OK, response.status)
        assertTrue(response.bodyAsText().contains("\"transactionType\":\"STOCKTAKE\""))
    }

    @Test
    fun `print route returns import and export response types`() = testApplication {
        configureRoutes()
        coEvery { service.getPrintData(9L) } returnsMany listOf(
            printResponse("IMPORT"),
            printResponse("EXPORT")
        )

        for (type in listOf("IMPORT", "EXPORT")) {
            val response = client.get("/api/transactions/9/print") {
                header(HttpHeaders.Authorization, "Bearer ${token(UserRole.WAREHOUSE_STAFF)}")
            }

            assertEquals(HttpStatusCode.OK, response.status)
            assertTrue(response.bodyAsText().contains("\"transactionType\":\"$type\""))
        }
    }

    private fun printResponse(type: String) = TransactionPrintResponse(
        transactionId = 9L,
        transactionType = type,
        transactionSubtype = if (type == "STOCKTAKE") "COUNT" else null,
        status = "COMPLETED",
        note = null,
        createdAt = "2026-12-11T10:00:00",
        submittedAt = null,
        approvedAt = null,
        completedAt = "2026-12-11T10:01:00",
        warehouseId = 1L,
        warehouseName = "Kho A",
        supplierId = null,
        supplierName = null,
        createdById = 1L,
        createdByName = "Staff",
        approvedById = 2L,
        approvedByName = "Admin",
        details = emptyList()
    )
}
