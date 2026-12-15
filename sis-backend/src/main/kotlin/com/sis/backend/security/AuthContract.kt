package com.sis.backend.security

/**
 * Contract xác thực JWT - gom config một chỗ.
 * 
 * Người làm JWT cần cài đặt provider với ĐÚNG các giá trị này:
 * - Provider name: AuthContract.PROVIDER
 * - Claim role: AuthContract.ROLE_CLAIM
 * - User ID: JWT subject (`sub`), with USER_ID_CLAIM as a legacy fallback
 * 
 * Provider và claim names phải khớp với AuthenticationPlugin và JwtService.
 */
object AuthContract {
    /**
     * Tên provider JWT trong install(Authentication).
     * 
     * Ví dụ cài đặt (người làm JWT làm):
     * ```
     * install(Authentication) {
     *     jwt(AuthContract.PROVIDER) {
     *         realm = "Smart Inventory System"
     *         verifier(JWTVerifier)
     *         validate { credential ->
     *             val userId = credential.payload.subject?.toLongOrNull()
     *             val role = credential.payload.getClaim(AuthContract.ROLE_CLAIM).asString()
     *             
     *             if (userId != null && role != null) {
     *                 JWTPrincipal(credential.payload)
     *             } else {
     *                 null
     *             }
     *         }
     *     }
     * }
     * ```
     */
    const val PROVIDER = "auth-jwt"
    
    /**
     * Tên claim chứa role trong JWT payload.
     * 
     * Giá trị: "ADMIN" hoặc "WAREHOUSE_STAFF" (string, không phải enum).
     */
    const val ROLE_CLAIM = "role"
    
    /**
     * Tên claim chứa user ID trong JWT payload.
     * 
     * Claim tương thích ngược; JwtService hiện ghi user ID vào `sub`.
     */
    const val USER_ID_CLAIM = "userId"
}
