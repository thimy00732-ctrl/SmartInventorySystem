package com.sis.backend.config

import com.sis.backend.security.JwtService
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.jwt.jwt

fun Application.configureSecurity() {
    install(Authentication) {
        jwt("jwt") {
            realm = "Smart Inventory API"
            verifier(JwtService.verifier())
            validate { credential ->
                val status = credential.payload.getClaim("status").asString()
                val role = credential.payload.getClaim("role").asString()
                if (status == "ACTIVE" && role in setOf("ADMIN", "WAREHOUSE_STAFF")) {
                    JWTPrincipal(credential.payload)
                } else {
                    null
                }
            }
        }
    }
}