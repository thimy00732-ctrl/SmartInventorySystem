package com.sis.backend.rag.routes

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.sis.backend.config.configureStatusPages
import com.sis.backend.rag.controller.RagController
import com.sis.backend.rag.repository.RagProxyRepository
import com.sis.backend.rag.service.RagProxyService
import com.sis.backend.security.configureAuthentication
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.install
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation as ServerContentNegotiation
import io.ktor.server.response.respond
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import io.ktor.utils.io.ByteChannel
import io.ktor.utils.io.readRemaining
import io.ktor.utils.io.core.readBytes
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.patch
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.concurrent.atomic.AtomicReference

class RagRoutesTest {
    private val secret = System.getenv("JWT_SECRET_KEY")
        ?: "smart-inventory-secret-key-do-not-use-in-production"

    @Test
    fun `query requires authentication`() = testApplication {
        var upstreamCalled = false
        application {
            installTestAuth()
            val controller = createController {
                upstreamCalled = true
            }
            routing { ragRoutes(controller) }
        }

        val response = client.get("/api/rag/documents")

        assertEquals(HttpStatusCode.Unauthorized, response.status)
        assertFalse(upstreamCalled)
    }

    @Test
    fun `query identity is derived from the verified token`() = testApplication {
        val forwardedBody = AtomicReference("")
        application {
            installTestAuth()
            val controller = createController(onRequest = { body ->
                forwardedBody.set(body)
            })
            routing { ragRoutes(controller) }
        }

        val response = client.post("/api/rag/query") {
            header(HttpHeaders.Authorization, "Bearer ${token("WAREHOUSE_STAFF", 41)}")
            headers.append(HttpHeaders.ContentType, "application/json")
            setBody(
                """{"question":"hello","role":"ADMIN","userId":"999","sessionId":"33","documentId":12}"""
            )
        }

        assertEquals(HttpStatusCode.OK, response.status)
        val body = forwardedBody.get()
        assertTrue(body.contains("WAREHOUSE_STAFF"), "Forwarded request body: $body")
        assertTrue(body.contains("\"userId\":\"41\""))
        assertFalse(body.contains("\"userId\":\"999\""))
        assertFalse(body.contains("\"role\":\"ADMIN\""))
        assertTrue(body.contains("\"documentId\":12"))
    }

    @Test
    fun `staff cannot update RAG documents`() = testApplication {
        var upstreamCalled = false
        application {
            installTestAuth()
            val controller = createController {
                upstreamCalled = true
            }
            routing { ragRoutes(controller) }
        }

        val response = client.patch("/api/rag/documents/2") {
            header(HttpHeaders.Authorization, "Bearer ${token("WAREHOUSE_STAFF", 41)}")
            headers.append(HttpHeaders.ContentType, "application/json")
            setBody("""{"title":"not allowed"}""")
        }

        assertEquals(HttpStatusCode.Forbidden, response.status)
        assertFalse(upstreamCalled)
    }

    @Test
    fun `staff cannot replace RAG document content`() = testApplication {
        var upstreamCalled = false
        application {
            installTestAuth()
            val controller = createController {
                upstreamCalled = true
            }
            routing { ragRoutes(controller) }
        }

        val response = client.put("/api/rag/documents/2/content") {
            header(HttpHeaders.Authorization, "Bearer ${token("WAREHOUSE_STAFF", 41)}")
        }

        assertEquals(HttpStatusCode.Forbidden, response.status)
        assertFalse(upstreamCalled)
    }

    @Test
    fun `admin document detail request forwards verified role`() = testApplication {
        val forwardedUrl = AtomicReference("")
        application {
            installTestAuth()
            val controller = createController(onUrl = forwardedUrl::set)
            routing { ragRoutes(controller) }
        }

        val response = client.get("/api/rag/documents/12") {
            header(HttpHeaders.Authorization, "Bearer ${token("ADMIN", 41)}")
        }

        assertEquals(HttpStatusCode.OK, response.status)
        assertTrue(forwardedUrl.get().contains("/api/rag/documents/12"))
        assertTrue(forwardedUrl.get().contains("role=ADMIN"))
    }

    @Test
    fun `chat history identity is derived from the verified token`() = testApplication {
        val forwardedUrl = AtomicReference("")
        application {
            installTestAuth()
            val controller = createController(onUrl = forwardedUrl::set)
            routing { ragRoutes(controller) }
        }

        val response = client.get("/api/rag/sessions?userId=999") {
            header(HttpHeaders.Authorization, "Bearer ${token("WAREHOUSE_STAFF", 41)}")
        }

        assertEquals(HttpStatusCode.OK, response.status)
        assertTrue(forwardedUrl.get().contains("/api/rag/sessions?userId=41"))
        assertFalse(forwardedUrl.get().contains("userId=999"))
    }

    @Test
    fun `chat session creation uses verified user and role instead of request fields`() = testApplication {
        val forwardedUrl = AtomicReference("")
        val forwardedBody = AtomicReference("")
        application {
            installTestAuth()
            val controller = createController(
                onRequest = forwardedBody::set,
                onUrl = forwardedUrl::set
            )
            routing { ragRoutes(controller) }
        }

        val response = client.post("/api/rag/sessions?userId=999") {
            header(HttpHeaders.Authorization, "Bearer ${token("WAREHOUSE_STAFF", 41)}")
            headers.append(HttpHeaders.ContentType, "application/json")
            setBody("""{"title":"Kiểm kê","userId":"999","role":"ADMIN"}""")
        }

        assertEquals(HttpStatusCode.OK, response.status)
        assertTrue(forwardedUrl.get().contains("userId=41"))
        assertTrue(forwardedUrl.get().contains("role=WAREHOUSE_STAFF"))
        assertFalse(forwardedUrl.get().contains("userId=999"))
        assertTrue(forwardedBody.get().contains("\"title\":\"Kiểm kê\""))
        assertFalse(forwardedBody.get().contains("userId"))
        assertFalse(forwardedBody.get().contains("ADMIN"))
    }

    @Test
    fun `renaming a chat session uses verified user identity`() = testApplication {
        val forwardedUrl = AtomicReference("")
        val forwardedBody = AtomicReference("")
        application {
            installTestAuth()
            val controller = createController(
                onRequest = forwardedBody::set,
                onUrl = forwardedUrl::set
            )
            routing { ragRoutes(controller) }
        }

        val response = client.patch("/api/rag/sessions/23?userId=999") {
            header(HttpHeaders.Authorization, "Bearer ${token("ADMIN", 41)}")
            headers.append(HttpHeaders.ContentType, "application/json")
            setBody("""{"title":"Phiên nhập hàng","userId":"999"}""")
        }

        assertEquals(HttpStatusCode.OK, response.status)
        assertTrue(forwardedUrl.get().contains("/api/rag/sessions/23?userId=41"))
        assertFalse(forwardedUrl.get().contains("userId=999"))
        assertTrue(forwardedBody.get().contains("\"title\":\"Phiên nhập hàng\""))
        assertFalse(forwardedBody.get().contains("userId"))
    }

    @Test
    fun `invalid chat history session id does not call RAG`() = testApplication {
        var upstreamCalled = false
        application {
            installTestAuth()
            val controller = createController {
                upstreamCalled = true
            }
            routing { ragRoutes(controller) }
        }

        val response = client.get("/api/rag/sessions/not-a-number") {
            header(HttpHeaders.Authorization, "Bearer ${token("ADMIN", 41)}")
        }

        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertFalse(upstreamCalled)
    }

    private fun io.ktor.server.application.Application.installTestAuth() {
        configureStatusPages()
        configureAuthentication()
        install(ServerContentNegotiation) {
            json(Json { ignoreUnknownKeys = true })
        }
    }

    private fun createController(
        onRequest: (String) -> Unit = {},
        onUrl: (String) -> Unit = {}
    ): RagController {
        val mockEngine = MockEngine { request ->
            onUrl(request.url.toString())
            val requestBody = when (val body = request.body) {
                is OutgoingContent.ByteArrayContent -> body.bytes().decodeToString()
                is OutgoingContent.ReadChannelContent ->
                    body.readFrom().readRemaining().readBytes().decodeToString()
                is OutgoingContent.WriteChannelContent -> {
                    val channel = ByteChannel()
                    body.writeTo(channel)
                    channel.close()
                    channel.readRemaining().readBytes().decodeToString()
                }
                else -> ""
            }
            onRequest(requestBody)
            respond(
                content = """{"sessionId":"34","question":"hello","answer":"ok","sources":[]}""",
                headers = headersOf(HttpHeaders.ContentType, "application/json")
            )
        }
        val httpClient = HttpClient(mockEngine) {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
        }
        return RagController(
            RagProxyService(
                RagProxyRepository(httpClient, "http://rag.test")
            )
        )
    }

    private fun token(role: String, userId: Int): String =
        JWT.create()
            .withIssuer("smart-inventory-system")
            .withSubject(userId.toString())
            .withClaim("email", "test@example.com")
            .withClaim("role", role)
            .withClaim("type", "access")
            .sign(Algorithm.HMAC256(secret))
}
