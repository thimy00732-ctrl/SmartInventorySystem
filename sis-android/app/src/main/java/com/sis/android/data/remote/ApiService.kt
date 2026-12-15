package com.sis.android.data.remote

import com.google.gson.annotations.SerializedName
import com.sis.android.data.model.ApiResponse
import com.sis.android.data.model.Category
import com.sis.android.data.model.Product
import com.sis.android.data.model.ProductPageResponse
import com.sis.android.data.model.CreateProductRequest
import com.sis.android.data.model.UpdateProductRequest
import com.sis.android.data.model.ProductResponse
import com.sis.android.data.model.ProductFilterOptions
import com.sis.android.data.model.Supplier
import com.sis.android.data.model.InventoryPageResponse
import com.sis.android.data.model.InventoryItem
import com.sis.android.data.model.LowStockAlert
import com.sis.android.data.model.OverStockAlert
import com.sis.android.data.model.AlertSummary
import com.sis.android.data.model.ThresholdProduct
import com.sis.android.data.model.UpdateThresholdRequest
import com.sis.android.data.model.StockLedgerResponse
import com.sis.android.data.model.ValuationResponse
import com.sis.android.data.model.DashboardResponse
import com.sis.android.data.model.RagDocument
import com.sis.android.data.model.RagDocumentDetail
import com.sis.android.data.model.RagQueryRequest
import com.sis.android.data.model.RagQueryResponse
import com.sis.android.data.model.RagChatSession
import com.sis.android.data.model.RagChatSessionHistory
import com.sis.android.data.model.CreateRagChatSessionRequest
import com.sis.android.data.model.RenameRagChatSessionRequest
import com.sis.android.data.model.UpdateRagDocumentRequest
import retrofit2.http.*
import retrofit2.Response
import okhttp3.MultipartBody
import okhttp3.RequestBody

// ─── Auth DTOs ─────────────────────────────────────────────────────────────────

data class LoginRequest(
    @SerializedName("email") val email: String,
    @SerializedName("password") val password: String
)

data class LoginResponse(
    @SerializedName("user_id") val userId: Int,
    @SerializedName("email") val email: String,
    @SerializedName("full_name") val fullName: String?,
    @SerializedName("role") val role: String,
    @SerializedName("access_token") val accessToken: String,
    @SerializedName("refresh_token") val refreshToken: String,
    @SerializedName("expires_in") val expiresIn: Long
)

data class LogoutRequest(
    @SerializedName("refresh_token") val refreshToken: String
)

data class CreateUserRequest(
    @SerializedName("email") val email: String,
    @SerializedName("password") val password: String,
    @SerializedName("full_name") val fullName: String,
    @SerializedName("phone") val phone: String,
    @SerializedName("role") val role: String
)

data class UpdateUserRequest(
    @SerializedName("email") val email: String? = null,
    @SerializedName("full_name") val fullName: String? = null,
    @SerializedName("phone") val phone: String? = null,
    @SerializedName("role") val role: String? = null,
    @SerializedName("status") val status: String? = null
)

data class UserResponse(
    @SerializedName("user_id") val userId: Int,
    @SerializedName("email") val email: String,
    @SerializedName("full_name") val fullName: String?,
    @SerializedName("phone") val phone: String?,
    @SerializedName("role") val role: String,
    @SerializedName("status") val status: String,
    @SerializedName("last_login_at") val lastLoginAt: String?,
    @SerializedName("created_at") val createdAt: String?
)

data class StaffListResponse(
    @SerializedName("total") val total: Int,
    @SerializedName("staff") val staff: List<UserResponse>
)

data class RefreshTokenRequest(
    @SerializedName("refresh_token") val refreshToken: String
)

data class RefreshTokenResponse(
    @SerializedName("access_token") val accessToken: String,
    @SerializedName("refresh_token") val refreshToken: String,
    @SerializedName("expires_in") val expiresIn: Long
)

data class ChangePasswordRequest(
    @SerializedName("old_password") val oldPassword: String,
    @SerializedName("new_password") val newPassword: String
)

// ─── API Interface ─────────────────────────────────────────────────────────────

interface ApiService {

    // ========== DASHBOARD (US-89-97) ==========

    @GET("api/dashboard")
    suspend fun getDashboard(
        @Query("warehouseId") warehouseId: Long? = null,
        @Query("categoryId") categoryId: Long? = null,
        @Query("fromDate") fromDate: String? = null,
        @Query("toDate") toDate: String? = null
    ): DashboardResponse

    // ========== AUTH & USER MANAGEMENT ==========
    
    @POST("api/auth/login")
    suspend fun login(@Body request: LoginRequest): Response<LoginResponse>

    @POST("api/auth/logout")
    suspend fun logout(@Body request: LogoutRequest): Response<Map<String, String>>

    @POST("api/auth/users")
    suspend fun createUser(
        @Header("Authorization") token: String,
        @Body request: CreateUserRequest
    ): Response<UserResponse>

    @PUT("api/auth/users/{id}")
    suspend fun updateUser(
        @Header("Authorization") token: String,
        @Path("id") userId: Int,
        @Body request: UpdateUserRequest
    ): Response<UserResponse>

    @GET("api/auth/users/{id}")
    suspend fun getUserById(
        @Header("Authorization") token: String,
        @Path("id") userId: Int
    ): Response<UserResponse>

    @GET("api/auth/users")
    suspend fun getUsers(
        @Header("Authorization") token: String,
        @Query("limit") limit: Int = 50,
        @Query("offset") offset: Int = 0
    ): Response<StaffListResponse>

    @POST("api/auth/refresh-token")
    suspend fun refreshToken(@Body request: RefreshTokenRequest): Response<RefreshTokenResponse>

    @POST("api/auth/change-password")
    suspend fun changePassword(
        @Header("Authorization") token: String,
        @Body request: ChangePasswordRequest
    ): Response<Map<String, Any>>

    // ========== PRODUCTS ==========
    
    @GET("api/products")
    suspend fun getProducts(
        @Query("keyword") keyword: String? = null,
        @Query("warehouseId") warehouseId: Long? = null,
        @Query("categoryId") categoryId: Long? = null,
        @Query("supplierId") supplierId: Long? = null,
        @Query("isActive") isActive: Boolean? = null,
        @Query("sortBy") sortBy: String? = "created_at",
        @Query("sortDirection") sortDirection: String? = "DESC",
        @Query("page") page: Int = 1,
        @Query("size") size: Int = 10
    ): ProductPageResponse

    @GET("api/products/filter-options")
    suspend fun getFilterOptions(): Response<ProductFilterOptions>

    @GET("api/inventory/filter-options")
    suspend fun getInventoryFilterOptions(): Response<ProductFilterOptions>

    @GET("api/products/{id}")
    suspend fun getProductById(
        @Path("id") id: Long
    ): ApiResponse<Product>

    @GET("api/products/barcode/{barcode}")
    suspend fun getProductByBarcode(
        @Path("barcode") barcode: String
    ): ApiResponse<Product>

    @POST("api/products")
    suspend fun createProduct(
        @Body request: CreateProductRequest
    ): Product

    @PUT("api/products/{id}")
    suspend fun updateProduct(
        @Path("id") productId: Long,
        @Body request: UpdateProductRequest
    ): ProductResponse

    @PATCH("api/products/{id}/deactivate")
    suspend fun deactivateProduct(@Path("id") productId: Long): ProductResponse

    @PATCH("api/products/{id}/reactivate")
    suspend fun reactivateProduct(
        @Path("id") id: Long
    )

    @DELETE("api/products/{id}")
    suspend fun deleteProduct(@Path("id") productId: Long)

    // ========== CATEGORIES ==========
    
    @GET("api/categories")
    suspend fun getCategories(): List<Category>

    @POST("api/categories")
    suspend fun createCategory(
        @Body category: Category
    ): Category

    @PUT("api/categories/{id}")
    suspend fun updateCategory(
        @Path("id") id: Long,
        @Body category: Category
    ): Category

    @PATCH("api/categories/{id}/deactivate")
    suspend fun deactivateCategory(
        @Path("id") id: Long
    ): Unit

    @PATCH("api/categories/{id}/reactivate")
    suspend fun reactivateCategory(
        @Path("id") id: Long
    )

    @DELETE("api/categories/{id}")
    suspend fun deleteCategory(
        @Path("id") id: Long
    )

    // ========== SUPPLIERS ==========
    
    @GET("api/suppliers")
    suspend fun getSuppliers(
        @Query("keyword") keyword: String? = null,
        @Query("activeOnly") activeOnly: Boolean? = true
    ): List<com.sis.android.data.model.Supplier>

    @GET("api/suppliers/{id}")
    suspend fun getSupplierById(
        @Path("id") id: Long
    ): com.sis.android.data.model.Supplier

    @POST("api/suppliers")
    suspend fun createSupplier(
        @Body supplier: com.sis.android.data.model.Supplier
    ): com.sis.android.data.model.Supplier

    @PUT("api/suppliers/{id}")
    suspend fun updateSupplier(
        @Path("id") id: Long,
        @Body supplier: com.sis.android.data.model.Supplier
    ): com.sis.android.data.model.Supplier

    @PATCH("api/suppliers/{id}/deactivate")
    suspend fun deactivateSupplier(
        @Path("id") id: Long
    )

    @PATCH("api/suppliers/{id}/reactivate")
    suspend fun reactivateSupplier(
        @Path("id") id: Long
    )

    @DELETE("api/suppliers/{id}")
    suspend fun deleteSupplier(
        @Path("id") id: Long
    )

    // ========== INVENTORY (UC29-UC32) ==========
    
    @GET("api/inventory")
    suspend fun getInventory(
        @Query("keyword") keyword: String? = null,
        @Query("warehouseId") warehouseId: Long? = null,
        @Query("categoryId") categoryId: Long? = null,
        @Query("supplierId") supplierId: Long? = null,
        @Query("stockStatus") stockStatus: String? = null,
        @Query("sortBy") sortBy: String? = "product_name",
        @Query("sortDirection") sortDirection: String? = "ASC",
        @Query("page") page: Int = 1,
        @Query("size") size: Int = 10
    ): InventoryPageResponse

    @GET("api/inventory/{id}")
    suspend fun getInventoryDetail(
        @Path("id") inventoryId: Long
    ): InventoryItem

    @GET("api/inventory/by-product/{productId}")
    suspend fun getInventoryByProduct(
        @Path("productId") productId: Long
    ): List<InventoryItem>

    @PATCH("api/inventory/{id}/reserved")
    suspend fun updateReservedQuantity(
        @Path("id") inventoryId: Long,
        @Body request: Map<String, Int>
    ): InventoryItem

    // ========== ALERTS (UC34-UC35) ==========
    
    @GET("api/alerts/low-stock")
    suspend fun getLowStockAlerts(): List<LowStockAlert>

    @GET("api/alerts/over-stock")
    suspend fun getOverStockAlerts(): List<OverStockAlert>

    @GET("api/alerts/summary")
    suspend fun getAlertSummary(): AlertSummary

    // ========== THRESHOLDS (UC33) ==========
    
    @GET("api/products/thresholds")
    suspend fun getProductThresholds(
        @Query("warehouseId") warehouseId: Long? = null
    ): List<ThresholdProduct>

    @PATCH("api/products/{id}/thresholds")
    suspend fun updateProductThresholds(
        @Path("id") productId: Long,
        @Body request: UpdateThresholdRequest
    ): ThresholdProduct

    // ========== STOCK LEDGER (UC36) ==========
    
    @GET("api/stock-ledger")
    suspend fun getStockLedger(
        @Query("fromDate") fromDate: String,
        @Query("toDate") toDate: String,
        @Query("warehouseId") warehouseId: Long? = null,
        @Query("categoryId") categoryId: Long? = null,
        @Query("keyword") keyword: String? = null,
        @Query("page") page: Int = 1,
        @Query("size") size: Int = 10
    ): StockLedgerResponse

    // ========== VALUATION (UC39) ==========
    
    @GET("api/inventory/valuation")
    suspend fun getValuation(
        @Query("warehouseId") warehouseId: Long? = null,
        @Query("categoryId") categoryId: Long? = null,
        @Query("keyword") keyword: String? = null,
        @Query("page") page: Int = 1,
        @Query("size") size: Int = 10
    ): ValuationResponse

    // ========== RAG ASSISTANT ==========

    @GET("api/rag/documents")
    suspend fun getRagDocuments(): Response<List<RagDocument>>

    @GET("api/rag/documents/{id}")
    suspend fun getRagDocument(
        @Path("id") documentId: Long
    ): Response<RagDocumentDetail>

    @POST("api/rag/query")
    suspend fun queryRag(@Body request: RagQueryRequest): Response<RagQueryResponse>

    @GET("api/rag/sessions")
    suspend fun getRagChatSessions(): Response<List<RagChatSession>>

    @POST("api/rag/sessions")
    suspend fun createRagChatSession(
        @Body request: CreateRagChatSessionRequest
    ): Response<RagChatSession>

    @GET("api/rag/sessions/{id}")
    suspend fun getRagChatSession(
        @Path("id") sessionId: String
    ): Response<RagChatSessionHistory>

    @PATCH("api/rag/sessions/{id}")
    suspend fun renameRagChatSession(
        @Path("id") sessionId: String,
        @Body request: RenameRagChatSessionRequest
    ): Response<RagChatSession>

    @DELETE("api/rag/sessions/{id}")
    suspend fun deleteRagChatSession(
        @Path("id") sessionId: String
    ): Response<Map<String, Boolean>>

    @DELETE("api/rag/sessions")
    suspend fun deleteAllRagChatSessions(): Response<Map<String, Int>>

    @Multipart
    @POST("api/rag/documents/upload")
    suspend fun uploadRagDocument(
        @Part file: MultipartBody.Part,
        @Part("allowedRoles") allowedRoles: RequestBody,
        @Part("category") category: RequestBody,
        @Part("title") title: RequestBody
    ): Response<Map<String, Any>>

    @Multipart
    @PUT("api/rag/documents/{id}/content")
    suspend fun replaceRagDocumentContent(
        @Path("id") documentId: Long,
        @Part file: MultipartBody.Part,
        @Part("allowedRoles") allowedRoles: RequestBody,
        @Part("category") category: RequestBody,
        @Part("title") title: RequestBody
    ): Response<Map<String, Any>>

    @PATCH("api/rag/documents/{id}")
    suspend fun updateRagDocument(
        @Path("id") documentId: Long,
        @Body request: UpdateRagDocumentRequest
    ): Response<Map<String, Any>>

    @DELETE("api/rag/documents/{id}")
    suspend fun deleteRagDocument(
        @Path("id") documentId: Long,
        @Query("hard") hardDelete: Boolean = false
    ): Response<Map<String, String>>
}
