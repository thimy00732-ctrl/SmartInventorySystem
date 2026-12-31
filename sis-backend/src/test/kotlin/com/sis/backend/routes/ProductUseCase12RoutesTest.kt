package com.sis.backend.routes

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.sis.backend.config.configureStatusPages
import com.sis.backend.controller.ProductController
import com.sis.backend.controller.TransactionController
import com.sis.backend.entity.Product
import com.sis.backend.exception.ErrorCode
import com.sis.backend.repository.CategoryRepository
import com.sis.backend.repository.ProductRepository
import com.sis.backend.repository.SupplierRepository
import com.sis.backend.repository.TransactionRepository
import com.sis.backend.security.configureAuthentication
import com.sis.backend.service.ProductService
import com.sis.backend.service.TransactionService
import io.ktor.client.request.header
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.install
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import io.mockk.every
import io.mockk.mockk
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.LocalDateTime
import kotlin.test.assertEquals

class ProductUseCase12RoutesTest {
    @Test
    fun `TC-PROD-020 deactivate with remaining stock returns warning and error id`() = testApplication {
        val productRepository = mockk<ProductRepository>()
        every { productRepository.findById(1L) } returns sampleProduct(
            id = 1L,
            active = true,
            stockQuantity = 8
        )
        val controller = ProductController(
            ProductService(
                productRepository,
                mockk<CategoryRepository>(relaxed = true),
                mockk<SupplierRepository>(relaxed = true)
            )
        )

        application {
            configureStatusPages()
            configureAuthentication()
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
            routing { productRoutes(controller) }
        }

        val response = client.patch("/api/products/1/deactivate") {
            header(HttpHeaders.Authorization, "Bearer ${adminToken()}")
            contentType(ContentType.Application.Json)
            setBody("""{"confirm_deactivate":false}""")
        }

        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertErrorCode(response.bodyAsText(), ErrorCode.PRODUCT_STOCK_REMAINS)
    }

    @Test
    fun `TC-PROD-023 inactive product export returns specific error id`() = testApplication {
        val productRepository = mockk<ProductRepository>()
        every { productRepository.findById(3L) } returns sampleProduct(
            id = 3L,
            active = false
        )
        val transactionController = TransactionController(
            TransactionService(
                mockk<TransactionRepository>(relaxed = true),
                productRepository
            )
        )

        application {
            configureStatusPages()
            configureAuthentication()
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
            routing { transactionRoutes(transactionController) }
        }

        val response = client.post("/api/transactions/export") {
            header(HttpHeaders.Authorization, "Bearer ${adminToken()}")
            contentType(ContentType.Application.Json)
            setBody("""{"warehouseId":1,"subtype":"SALE","items":[{"productId":3,"quantity":"1","unitPrice":"0"}]}""")
        }

        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertErrorCode(response.bodyAsText(), ErrorCode.PRODUCT_INACTIVE)
    }

    private fun sampleProduct(
        id: Long,
        active: Boolean,
        stockQuantity: Int = 0
    ) = Product(
        productId = id,
        sku = "TEST-$id",
        barcode = null,
        productName = "Sản phẩm kiểm thử",
        imageUrl = null,
        categoryId = null,
        supplierId = null,
        unit = "Cái",
        costPrice = BigDecimal("1000.00"),
        salePrice = BigDecimal("1500.00"),
        minStock = 0,
        maxStock = 100,
        isActive = active,
        createdAt = LocalDateTime.now(),
        updatedAt = LocalDateTime.now(),
        stockQuantity = stockQuantity
    )

    private fun adminToken(): String {
        val secret = System.getenv("JWT_SECRET_KEY")
            ?: "smart-inventory-secret-key-do-not-use-in-production"
        return JWT.create()
            .withIssuer("smart-inventory-system")
            .withSubject("7")
            .withClaim("email", "admin@example.test")
            .withClaim("role", "ADMIN")
            .withClaim("type", "access")
            .sign(Algorithm.HMAC256(secret))
    }

    private fun assertErrorCode(body: String, expected: ErrorCode) {
        val code = Json.parseToJsonElement(body).jsonObject["code"]?.jsonPrimitive?.content
        assertEquals(expected.name, code, body)
    }
}
