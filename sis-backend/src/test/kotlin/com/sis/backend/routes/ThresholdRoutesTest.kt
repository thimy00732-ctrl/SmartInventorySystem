package com.sis.backend.routes

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.sis.backend.config.TestDatabaseConfig
import com.sis.backend.config.configureStatusPages
import com.sis.backend.controller.ProductController
import com.sis.backend.controller.ThresholdController
import com.sis.backend.dto.UpdateThresholdRequest
import com.sis.backend.entity.UserRole
import com.sis.backend.fixture.ThresholdFixture
import com.sis.backend.repository.CategoryRepository
import com.sis.backend.repository.ProductRepository
import com.sis.backend.repository.SupplierRepository
import com.sis.backend.repository.ThresholdRepository
import com.sis.backend.security.AuthContract
import com.sis.backend.security.configureAuthentication
import com.sis.backend.service.ProductService
import com.sis.backend.service.ThresholdService
import io.ktor.serialization.kotlinx.json.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.routing.*
import io.ktor.server.testing.*
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.*
import org.junit.jupiter.api.Tag
import com.sis.backend.routes.productRoutes
import javax.sql.DataSource
import kotlin.test.assertEquals

/**
 * Test routes cho UC33 Thresholds.
 * 
 * Kiểm tra xác thực, phân quyền và validation qua route Ktor thật.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@Tag("database")
class ThresholdRoutesTest {
    
    private lateinit var dataSource: DataSource
    
    @BeforeAll
    fun setupAll() {
        dataSource = TestDatabaseConfig.createTestDataSource()
    }
    
    private fun ApplicationTestBuilder.configureTestApplication() {
        application {
            configureStatusPages()
            configureAuthentication()
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
            routing {
                val productRepository = ProductRepository(dataSource)
                productRoutes(
                    productController = ProductController(
                        ProductService(
                            productRepository,
                            CategoryRepository(dataSource),
                            SupplierRepository(dataSource)
                        )
                    ),
                    thresholdController = ThresholdController(
                        ThresholdService(
                            productRepository,
                            ThresholdRepository(dataSource)
                        )
                    ),
                    categoryRepository = CategoryRepository(dataSource),
                    supplierRepository = SupplierRepository(dataSource)
                )
            }
        }
    }

    private fun createTestToken(role: UserRole): String {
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

    @BeforeEach
    fun setup() {
        TestDatabaseConfig.cleanupTestData(dataSource)
        ThresholdFixture.setupTestData(dataSource)
    }
    
    @AfterEach
    fun cleanup() {
        ThresholdFixture.cleanupTestData(dataSource)
    }
    
    @Test
    fun `test GET thresholds without token - should require authentication`() = testApplication {
        configureTestApplication()
        val response = client.get("/api/products/thresholds")
        assertEquals(HttpStatusCode.Unauthorized, response.status)
    }
    
    @Test
    fun `test PATCH thresholds với minStock âm - should return 400`() = testApplication {
        configureTestApplication()
        val request = UpdateThresholdRequest(
            minStock = -1,
            maxStock = 100
        )
        
        val response = client.patch("/api/products/101/thresholds") {
            header(HttpHeaders.Authorization, "Bearer ${createTestToken(UserRole.ADMIN)}")
            contentType(ContentType.Application.Json)
            setBody(Json.encodeToString(UpdateThresholdRequest.serializer(), request))
        }
        assertEquals(HttpStatusCode.BadRequest, response.status)
    }
    
    @Test
    fun `test PATCH thresholds với maxStock nhỏ hơn minStock - should return 400`() = testApplication {
        configureTestApplication()
        val request = UpdateThresholdRequest(
            minStock = 100,
            maxStock = 50
        )
        
        val response = client.patch("/api/products/101/thresholds") {
            header(HttpHeaders.Authorization, "Bearer ${createTestToken(UserRole.ADMIN)}")
            contentType(ContentType.Application.Json)
            setBody(Json.encodeToString(UpdateThresholdRequest.serializer(), request))
        }
        assertEquals(HttpStatusCode.BadRequest, response.status)
    }

    @Test
    fun `test STAFF cannot PATCH thresholds`() = testApplication {
        configureTestApplication()
        val response = client.patch("/api/products/101/thresholds") {
            header(HttpHeaders.Authorization, "Bearer ${createTestToken(UserRole.WAREHOUSE_STAFF)}")
            contentType(ContentType.Application.Json)
            setBody(
                Json.encodeToString(
                    UpdateThresholdRequest.serializer(),
                    UpdateThresholdRequest(minStock = 10, maxStock = 100)
                )
            )
        }
        assertEquals(HttpStatusCode.Forbidden, response.status)
    }
}
