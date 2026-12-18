package com.sis.backend.routes

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.sis.backend.config.configureStatusPages
import com.sis.backend.controller.TransactionController
import com.sis.backend.dto.TransactionDetailResponse
import com.sis.backend.dto.TransactionSummaryResponse
import com.sis.backend.security.configureAuthentication
import io.ktor.client.request.*
import io.ktor.client.statement.bodyAsText
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.routing.*
import io.ktor.server.testing.*
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TransactionImportRoutesTest {
	private val transactionController = mockk<TransactionController>()

	private fun ApplicationTestBuilder.configureTestApplication() {
		application {
			configureStatusPages()
			configureAuthentication()
			install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
			routing { transactionRoutes(transactionController) }
		}
	}

	private fun createToken(userId: Int, role: String): String {
		val secret = System.getenv("JWT_SECRET_KEY")
			?: "smart-inventory-secret-key-do-not-use-in-production"
		return JWT.create()
			.withIssuer("smart-inventory-system")
			.withSubject(userId.toString())
			.withClaim("email", "test@example.test")
			.withClaim("role", role)
			.withClaim("type", "access")
			.sign(Algorithm.HMAC256(secret))
	}

	@Test
	fun `creating empty import draft requires authentication`() = testApplication {
		configureTestApplication()

		val response = client.post("/api/transactions") {
			contentType(ContentType.Application.Json)
			setBody("""{"transactionType":"IMPORT","transactionSubtype":"PURCHASE","warehouseId":1,"details":[]}""")
		}

		assertEquals(HttpStatusCode.Unauthorized, response.status)
	}

	@Test
	fun `staff can create an empty import draft`() = testApplication {
		configureTestApplication()
		val expected = TransactionDetailResponse(
			transactionId = 31L,
			transactionType = "IMPORT",
			transactionSubtype = "PURCHASE",
			status = "DRAFT",
			note = null,
			rejectionReason = null,
			createdAt = "2026-12-10T00:00:00",
			submittedAt = null,
			approvedAt = null,
			completedAt = null,
			cancelledAt = null,
			warehouseId = 1L,
			warehouseName = "Kho thử nghiệm",
			targetWarehouseId = null,
			targetWarehouseName = null,
			supplierId = null,
			supplierName = null,
			createdById = 7L,
			createdByName = "Nhân viên thử nghiệm",
			approvedById = null,
			approvedByName = null,
			details = emptyList(),
			summary = TransactionSummaryResponse(0, BigDecimal.ZERO, BigDecimal.ZERO)
		)
		coEvery { transactionController.createImportDraft(any(), 7L) } returns expected

		val response = client.post("/api/transactions") {
			header(HttpHeaders.Authorization, "Bearer ${createToken(7, "WAREHOUSE_STAFF")}")
			contentType(ContentType.Application.Json)
			setBody("""{"transactionType":"IMPORT","transactionSubtype":"PURCHASE","warehouseId":1,"details":[]}""")
		}

		assertEquals(HttpStatusCode.Created, response.status)
		assertTrue(response.bodyAsText().contains("\"status\":\"DRAFT\""))
	}

	@Test
	fun `staff cannot approve an import`() = testApplication {
		configureTestApplication()

		val response = client.post("/api/transactions/31/approve") {
			header(HttpHeaders.Authorization, "Bearer ${createToken(7, "WAREHOUSE_STAFF")}")
		}

		assertEquals(HttpStatusCode.Forbidden, response.status)
	}
}
