package com.sis.backend.security

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.install
import io.ktor.server.auth.authenticate
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class AuthenticationInactiveAccountTest {
    private fun token(userId: Int): String {
        val secret = System.getenv("JWT_SECRET_KEY")
            ?: "smart-inventory-secret-key-do-not-use-in-production"
        return JWT.create()
            .withIssuer("smart-inventory-system")
            .withSubject(userId.toString())
            .withClaim("email", "test@example.test")
            .withClaim("role", "ADMIN")
            .withClaim("type", "access")
            .sign(Algorithm.HMAC256(secret))
    }

    @Test
    fun `inactive account token is rejected on protected request`() = testApplication {
        application {
            configureAuthentication { userId -> userId != 7 }
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
            routing {
                authenticate(AuthContract.PROVIDER) {
                    get("/protected") {
                        call.respondText("OK")
                    }
                }
            }
        }

        val response = client.get("/protected") {
            header(HttpHeaders.Authorization, "Bearer ${token(7)}")
        }

        assertEquals(HttpStatusCode.Unauthorized, response.status)
    }

    @Test
    fun `active account token remains accepted on protected request`() = testApplication {
        application {
            configureAuthentication { userId -> userId != 7 }
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
            routing {
                authenticate(AuthContract.PROVIDER) {
                    get("/protected") {
                        call.respondText("OK")
                    }
                }
            }
        }

        val response = client.get("/protected") {
            header(HttpHeaders.Authorization, "Bearer ${token(8)}")
        }

        assertEquals(HttpStatusCode.OK, response.status)
    }
}
