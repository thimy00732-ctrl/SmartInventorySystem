package com.sis.backend.config

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class TestDatabaseConfigTest {
    @Test
    fun `derives test database on the configured application server`() {
        val result = TestDatabaseConfig.resolveTestDatabaseUrl(
            applicationJdbcUrl = "jdbc:mysql://dbhost:3307/warehouse_db?useUnicode=true",
            configuredTestJdbcUrl = null
        )

        assertEquals("jdbc:mysql://dbhost:3307/warehouse_test?useUnicode=true", result)
    }

    @Test
    fun `accepts explicit test url only when it selects warehouse_test`() {
        val result = TestDatabaseConfig.resolveTestDatabaseUrl(
            applicationJdbcUrl = "jdbc:mysql://dbhost:3307/warehouse_db",
            configuredTestJdbcUrl = "jdbc:mariadb://dbhost:3307/warehouse_test"
        )

        assertEquals("jdbc:mariadb://dbhost:3307/warehouse_test", result)
    }

    @Test
    fun `rejects application database as test database`() {
        assertThrows(IllegalArgumentException::class.java) {
            TestDatabaseConfig.resolveTestDatabaseUrl(
                applicationJdbcUrl = "jdbc:mysql://dbhost:3307/warehouse_db",
                configuredTestJdbcUrl = "jdbc:mysql://dbhost:3307/warehouse_db"
            )
        }
    }

    @Test
    fun `rejects unsupported JDBC URL`() {
        assertThrows(IllegalArgumentException::class.java) {
            TestDatabaseConfig.resolveTestDatabaseUrl(
                applicationJdbcUrl = "jdbc:postgresql://dbhost:5432/warehouse_db",
                configuredTestJdbcUrl = null
            )
        }
    }
}
