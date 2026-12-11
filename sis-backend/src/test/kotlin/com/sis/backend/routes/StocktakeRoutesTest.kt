package com.sis.backend.routes

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.sis.backend.config.configureStatusPages
import com.sis.backend.controller.StocktakeController
import com.sis.backend.dto.AddStocktakeItemRequest
import com.sis.backend.dto.CreateStocktakeRequest
import com.sis.backend.dto.PageResult
import com.sis.backend.dto.RejectStocktakeRequest
import com.sis.backend.dto.StocktakeActionResponse
import com.sis.backend.dto.StocktakeCandidateResponse
import com.sis.backend.dto.StocktakeItemResponse
import com.sis.backend.dto.StocktakeResponse
import com.sis.backend.dto.StocktakeScanResponse
import com.sis.backend.entity.UserRole
import com.sis.backend.security.AuthContract
import com.sis.backend.security.configureAuthentication
import com.sis.backend.service.StocktakeService
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.patch
import io.ktor.client.request.setBody
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.routing.routing
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StocktakeRoutesTest {
    private val service = mockk<StocktakeService>()

    private fun ApplicationTestBuilder.configureTestApplication() {
        val controller = StocktakeController(service)
        application {
            configureStatusPages()
            configureAuthentication()
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
            routing { stocktakeRoutes(controller) }
        }
    }

    private fun token(role: UserRole, userId: Long = 1L): String {
        val secret = System.getenv("JWT_SECRET_KEY")
            ?: "smart-inventory-secret-key-do-not-use-in-production"
        return JWT.create()
            .withIssuer("smart-inventory-system")
            .withSubject(userId.toString())
            .withClaim("email", "test@example.test")
            .withClaim(AuthContract.ROLE_CLAIM, role.name)
            .withClaim("type", "access")
            .sign(Algorithm.HMAC256(secret))
    }

    @Test
    fun `stocktake endpoints require authentication`() = testApplication {
        configureTestApplication()

        assertEquals(HttpStatusCode.Unauthorized, client.get("/api/stocktakes").status)
    }

    @Test
    fun `staff can create a stocktake draft`() = testApplication {
        configureTestApplication()
        val responseBody = stocktakeResponse()
        coEvery { service.create(any(), 1L) } returns responseBody

        val response = client.post("/api/stocktakes") {
            header(HttpHeaders.Authorization, "Bearer ${token(UserRole.WAREHOUSE_STAFF)}")
            contentType(ContentType.Application.Json)
            setBody("""{"warehouseId":1,"note":"Count"}""")
        }

        assertEquals(HttpStatusCode.Created, response.status)
        assertTrue(response.bodyAsText().contains("\"status\":\"DRAFT\""))
        coVerify(exactly = 1) {
            service.create(CreateStocktakeRequest(warehouseId = 1L, note = "Count"), 1L)
        }
    }

    @Test
    fun `staff cannot approve a stocktake`() = testApplication {
        configureTestApplication()

        val response = client.post("/api/stocktakes/10/approve") {
            header(HttpHeaders.Authorization, "Bearer ${token(UserRole.WAREHOUSE_STAFF)}")
        }

        assertEquals(HttpStatusCode.Forbidden, response.status)
        coVerify(exactly = 0) { service.approve(any(), any()) }
    }

    @Test
    fun `staff cannot apply a stocktake`() = testApplication {
        configureTestApplication()

        val response = client.post("/api/stocktakes/10/apply") {
            header(HttpHeaders.Authorization, "Bearer ${token(UserRole.WAREHOUSE_STAFF)}")
        }

        assertEquals(HttpStatusCode.Forbidden, response.status)
        coVerify(exactly = 0) { service.apply(any(), any()) }
    }

    @Test
    fun `staff can query stocktake history candidates and details`() = testApplication {
        configureTestApplication()
        val response = stocktakeResponse()
        val candidate = stocktakeCandidate()
        coEvery { service.listHistory(1L, "DRAFT", 2, 5) } returns
            PageResult(listOf(response), page = 2, size = 5, totalItems = 6, totalPages = 2)
        coEvery { service.listCandidates(10L, 1L, false) } returns listOf(candidate)
        coEvery { service.getById(10L) } returns response

        val history = client.get("/api/stocktakes?warehouseId=1&status=DRAFT&page=2&size=5") {
            header(HttpHeaders.Authorization, "Bearer ${token(UserRole.WAREHOUSE_STAFF)}")
        }
        val candidates = client.get("/api/stocktakes/10/candidates") {
            header(HttpHeaders.Authorization, "Bearer ${token(UserRole.WAREHOUSE_STAFF)}")
        }
        val details = client.get("/api/stocktakes/10") {
            header(HttpHeaders.Authorization, "Bearer ${token(UserRole.WAREHOUSE_STAFF)}")
        }

        assertEquals(HttpStatusCode.OK, history.status)
        assertEquals(HttpStatusCode.OK, candidates.status)
        assertEquals(HttpStatusCode.OK, details.status)
        assertTrue(details.bodyAsText().contains("\"transactionId\":10"))
        coVerify(exactly = 1) { service.listHistory(1L, "DRAFT", 2, 5) }
        coVerify(exactly = 1) { service.listCandidates(10L, 1L, false) }
        coVerify(exactly = 1) { service.getById(10L) }
    }

    @Test
    fun `staff can scan a batch and record a zero count`() = testApplication {
        configureTestApplication()
        coEvery { service.scan(10L, "1234567890", "LOT-1", 1L, false) } returns
            StocktakeScanResponse(addedItem = stocktakeItem(actualQuantity = null))
        coEvery {
            service.recordCount(10L, 12L, any(), 1L, false)
        } returns stocktakeItem(actualQuantity = 0, differenceQuantity = -5)

        val scan = client.post("/api/stocktakes/10/scan") {
            header(HttpHeaders.Authorization, "Bearer ${token(UserRole.WAREHOUSE_STAFF)}")
            contentType(ContentType.Application.Json)
            setBody("""{"code":"1234567890","batchCode":"LOT-1"}""")
        }
        val count = client.patch("/api/stocktakes/10/items/12/count") {
            header(HttpHeaders.Authorization, "Bearer ${token(UserRole.WAREHOUSE_STAFF)}")
            contentType(ContentType.Application.Json)
            setBody("""{"actualQuantity":0}""")
        }

        assertEquals(HttpStatusCode.OK, scan.status)
        assertTrue(scan.bodyAsText().contains("\"addedItem\""))
        assertEquals(HttpStatusCode.OK, count.status)
        assertTrue(count.bodyAsText().contains("\"actualQuantity\":0"))
        coVerify(exactly = 1) { service.scan(10L, "1234567890", "LOT-1", 1L, false) }
        coVerify(exactly = 1) { service.recordCount(10L, 12L, any(), 1L, false) }
    }

    @Test
    fun `admin can reject a stocktake with a reason`() = testApplication {
        configureTestApplication()
        coEvery { service.reject(10L, 2L, RejectStocktakeRequest("Recount required")) } returns
            StocktakeActionResponse(transactionId = 10L, status = "REJECTED")

        val response = client.post("/api/stocktakes/10/reject") {
            header(HttpHeaders.Authorization, "Bearer ${token(UserRole.ADMIN, userId = 2L)}")
            contentType(ContentType.Application.Json)
            setBody("""{"rejectionReason":"Recount required"}""")
        }

        assertEquals(HttpStatusCode.OK, response.status)
        assertTrue(response.bodyAsText().contains("\"status\":\"REJECTED\""))
        coVerify(exactly = 1) {
            service.reject(10L, 2L, RejectStocktakeRequest("Recount required"))
        }
    }

    @Test
    fun `stocktake item submission approval and apply routes call their services`() = testApplication {
        configureTestApplication()
        coEvery {
            service.addItem(10L, AddStocktakeItemRequest(1L, "LOT-1"), 1L, false)
        } returns stocktakeItem(actualQuantity = null)
        coEvery { service.submit(10L, 1L, false) } returns
            StocktakeActionResponse(transactionId = 10L, status = "PENDING")
        coEvery { service.approve(10L, 2L) } returns
            StocktakeActionResponse(transactionId = 10L, status = "APPROVED")
        coEvery { service.apply(10L, 2L) } returns
            StocktakeActionResponse(transactionId = 10L, status = "COMPLETED", adjustmentTransactionIds = listOf(20L))

        val item = client.post("/api/stocktakes/10/items") {
            header(HttpHeaders.Authorization, "Bearer ${token(UserRole.WAREHOUSE_STAFF)}")
            contentType(ContentType.Application.Json)
            setBody("""{"productId":1,"batchCode":"LOT-1"}""")
        }
        val submit = client.post("/api/stocktakes/10/submit") {
            header(HttpHeaders.Authorization, "Bearer ${token(UserRole.WAREHOUSE_STAFF)}")
        }
        val approve = client.post("/api/stocktakes/10/approve") {
            header(HttpHeaders.Authorization, "Bearer ${token(UserRole.ADMIN, userId = 2L)}")
        }
        val apply = client.post("/api/stocktakes/10/apply") {
            header(HttpHeaders.Authorization, "Bearer ${token(UserRole.ADMIN, userId = 2L)}")
        }

        assertEquals(HttpStatusCode.Created, item.status)
        assertEquals(HttpStatusCode.OK, submit.status)
        assertEquals(HttpStatusCode.OK, approve.status)
        assertEquals(HttpStatusCode.OK, apply.status)
        assertTrue(submit.bodyAsText().contains("\"status\":\"PENDING\""))
        assertTrue(approve.bodyAsText().contains("\"status\":\"APPROVED\""))
        assertTrue(apply.bodyAsText().contains("\"status\":\"COMPLETED\""))
        coVerify(exactly = 1) {
            service.addItem(10L, AddStocktakeItemRequest(1L, "LOT-1"), 1L, false)
        }
        coVerify(exactly = 1) { service.submit(10L, 1L, false) }
        coVerify(exactly = 1) { service.approve(10L, 2L) }
        coVerify(exactly = 1) { service.apply(10L, 2L) }
    }

    @Test
    fun `staff cannot reject a stocktake`() = testApplication {
        configureTestApplication()

        val response = client.post("/api/stocktakes/10/reject") {
            header(HttpHeaders.Authorization, "Bearer ${token(UserRole.WAREHOUSE_STAFF)}")
            contentType(ContentType.Application.Json)
            setBody("""{"rejectionReason":"No permission"}""")
        }

        assertEquals(HttpStatusCode.Forbidden, response.status)
        coVerify(exactly = 0) { service.reject(any(), any(), any()) }
    }

    private fun stocktakeResponse() = StocktakeResponse(
        transactionId = 10L,
        warehouseId = 1L,
        warehouseName = "Kho A",
        status = "DRAFT",
        note = "Count",
        rejectionReason = null,
        createdById = 1L,
        createdByName = "Nhân viên",
        approvedById = null,
        approvedByName = null,
        createdAt = "2026-12-11T10:00:00",
        submittedAt = null,
        approvedAt = null,
        completedAt = null,
        details = emptyList(),
        adjustmentTransactionIds = emptyList()
    )

    private fun stocktakeCandidate() = StocktakeCandidateResponse(
        productId = 1L,
        sku = "MILK-001",
        barcode = "1234567890",
        productName = "Sữa",
        unit = "Hộp",
        inventoryId = 1L,
        batchCode = "LOT-1",
        manufactureDate = null,
        expiryDate = null,
        systemQuantity = 5,
        reservedQuantity = 0
    )

    private fun stocktakeItem(
        actualQuantity: Int?,
        differenceQuantity: Int? = null
    ) = StocktakeItemResponse(
        detailId = 12L,
        productId = 1L,
        sku = "MILK-001",
        barcode = "1234567890",
        productName = "Sữa",
        unit = "Hộp",
        inventoryId = 1L,
        batchCode = "LOT-1",
        manufactureDate = null,
        expiryDate = null,
        systemQuantity = 5,
        actualQuantity = actualQuantity,
        differenceQuantity = differenceQuantity,
        reservedQuantity = 0
    )
}
