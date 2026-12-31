package com.smartinventory.rag.repository

import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

internal object RagAccessPolicy {
    private val allowedRoles = setOf("ADMIN", "WAREHOUSE_STAFF")

    val roleSqlPredicate = """
        (
            ? = 'ADMIN'
            OR (
                json_type(
                    CASE WHEN json_valid(d.allowed_roles) THEN d.allowed_roles ELSE '[]' END
                ) = 'array'
                AND NOT EXISTS (
                    SELECT 1
                    FROM json_each(
                        CASE WHEN json_valid(d.allowed_roles) THEN d.allowed_roles ELSE '[]' END
                    ) AS access_role
                    WHERE upper(CAST(access_role.value AS TEXT))
                        NOT IN ('ADMIN', 'WAREHOUSE_STAFF')
                )
                AND EXISTS (
                    SELECT 1
                    FROM json_each(
                        CASE WHEN json_valid(d.allowed_roles) THEN d.allowed_roles ELSE '[]' END
                    ) AS access_role
                    WHERE upper(CAST(access_role.value AS TEXT)) = ?
                )
            )
        )
    """.trimIndent()

    fun normalizeRole(rawRole: String?): String {
        val upper = rawRole?.trim()?.uppercase().orEmpty()
        return if (upper in allowedRoles) upper else "WAREHOUSE_STAFF"
    }

    fun isRoleAllowed(role: String, allowedRolesRaw: String?): Boolean {
        if (role.equals("ADMIN", ignoreCase = true)) return true
        if (allowedRolesRaw.isNullOrBlank()) return false
        val roles = try {
            Json.decodeFromString<List<String>>(allowedRolesRaw)
                .map { it.uppercase() }
        } catch (_: SerializationException) {
            return false
        }
        return roles.isNotEmpty() &&
            roles.all { it in allowedRoles } &&
            role.uppercase() in roles
    }
}
