package com.sis.backend.security

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class JwtServiceTest {
    @Test
    fun `creates a verifiable admin access token`() {
        val jwtService = JwtService()
        val token = jwtService.generateAccessToken(1, "admin@example.com", "ADMIN")
        val claims = jwtService.verifyAccessToken(token)

        assertNotNull(claims)
        assertEquals(1, claims.userId)
        assertEquals("admin@example.com", claims.email)
        assertEquals("ADMIN", claims.role)
    }
}
