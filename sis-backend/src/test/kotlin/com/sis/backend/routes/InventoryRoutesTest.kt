package com.sis.backend.routes

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.sis.backend.config.configureStatusPages
import com.sis.backend.controller.InventoryController
import com.sis.backend.dto.InventoryItemResponse
import com.sis.backend.dto.PageResult
import com.sis.backend.entity.UserRole
import com.sis.backend.repository.CategoryRepository
import com.sis.backend.repository.SupplierRepository
import com.sis.backend.repository.WarehouseRepository
import com.sis.backend.security.AuthContract
import com.sis.backend.security.configureAuthentication
import com.sis.backend.service.InventoryService
import io.ktor.client.request.*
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
import kotlin.test.assertEquals

class InventoryRoutesTest {

    private fun ApplicationTestBuilder.configureTestApplication() {
        val inventoryService = mockk<InventoryService>()
        coEvery { inventoryService.getInventoryPage(any(), any(), any()) } returns PageResult(
            items = emptyList<InventoryItemResponse>(),
            page = 1,
            size = 10,
            totalItems = 0,
            totalPages = 0
        )
        val inventoryController = InventoryController(inventoryService)

        application {
            configureStatusPages()
            configureAuthentication()
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
            routing {
                inventoryRoutes(
                    inventoryController = inventoryController,
                    warehouseRepository = mockk(relaxed = true),
                    categoryRepository = mockk(relaxed = true),
                    supplierRepository = mockk(relaxed = true)
                )
            }
        }
    }

    private fun createTestToken(role: UserRole, userId: Long = 1L): String {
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
    fun `GET inventory without token returns 401`() = testApplication {
        configureTestApplication()

        val response = client.get("/api/inventory")
        assertEquals(HttpStatusCode.Unauthorized, response.status)
    }

    @Test
    fun `GET inventory with STAFF token returns 200`() = testApplication {
        configureTestApplication()

        val token = createTestToken(UserRole.WAREHOUSE_STAFF)
        val response = client.get("/api/inventory") {
            header(HttpHeaders.Authorization, "Bearer $token")
        }
        assertEquals(HttpStatusCode.OK, response.status)
    }

    @Test
    fun `GET inventory filter options without token returns 401`() = testApplication {
        configureTestApplication()

        val response = client.get("/api/inventory/filter-options")
        assertEquals(HttpStatusCode.Unauthorized, response.status)
    }

    @Test
    fun `GET inventory filter options with STAFF token returns 200`() = testApplication {
        configureTestApplication()

        val token = createTestToken(UserRole.WAREHOUSE_STAFF)
        val response = client.get("/api/inventory/filter-options") {
            header(HttpHeaders.Authorization, "Bearer $token")
        }
        assertEquals(HttpStatusCode.OK, response.status)
    }

    @Test
    fun `PATCH reserved with invalid ID returns 400`() = testApplication {
        configureTestApplication()

        val token = createTestToken(UserRole.ADMIN)
        val response = client.patch("/api/inventory/abc/reserved") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody("""{"reservedQuantity":10}""")
        }
        assertEquals(HttpStatusCode.BadRequest, response.status)
    }
}
