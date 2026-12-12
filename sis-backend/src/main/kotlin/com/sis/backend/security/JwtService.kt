package com.sis.backend.security

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.auth0.jwt.interfaces.DecodedJWT
import java.util.Date

object JwtService {
    private val secret: String =
        System.getenv("JWT_SECRET") ?: "smart-inventory-development-secret-change-in-production"
    private val issuer: String = System.getenv("JWT_ISSUER") ?: "smart-inventory-system"
    private val algorithm: Algorithm = Algorithm.HMAC256(secret)

    fun verifier() =
        JWT.require(algorithm).withIssuer(issuer).build()

    fun createAccessToken(userId: Long, role: String, status: String): String =
        JWT.create()
            .withIssuer(issuer)
            .withSubject(userId.toString())
            .withClaim("role", role)
            .withClaim("status", status)
            .withIssuedAt(Date())
            .withExpiresAt(Date(System.currentTimeMillis() + 60 * 60 * 1000))
            .sign(algorithm)

    fun role(token: DecodedJWT): String? =
        token.getClaim("role").takeUnless { it.isNull }?.asString()

    fun status(token: DecodedJWT): String? =
        token.getClaim("status").takeUnless { it.isNull }?.asString()
}