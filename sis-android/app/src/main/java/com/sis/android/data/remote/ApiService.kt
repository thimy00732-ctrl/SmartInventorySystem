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
import com.sis.android.data.model.InventoryDetailResponse
import com.sis.android.data.model.InventoryByProductResponse
import com.sis.android.data.model.ReservedQuantityResponse
import com.sis.android.data.model.LowStockAlert
import com.sis.android.data.model.OverStockAlert
import com.sis.android.data.model.AlertSummary
import com.sis.android.data.model.ThresholdProduct
import com.sis.android.data.model.ThresholdPageResponse
import com.sis.android.data.model.UpdateThresholdResponse
import com.sis.android.data.model.UpdateThresholdRequest
import com.sis.android.data.model.StockLedgerResponse
import com.sis.android.data.model.ValuationResponse
import com.sis.android.data.model.TransactionDetail
import com.sis.android.data.model.TransactionImportPage
import com.sis.android.data.model.TransactionMovementsPage
import com.sis.android.data.model.CreateTransactionRequest
import com.sis.android.data.model.UpdateTransactionRequest
import com.sis.android.data.model.RejectionRequest
import com.sis.android.data.model.ValuationSummary
import com.sis.android.data.model.AddStocktakeItemRequest
import com.sis.android.data.model.CreateStocktakeRequest
import com.sis.android.data.model.RecordStocktakeCountRequest
import com.sis.android.data.model.RejectStocktakeRequest
import com.sis.android.data.model.ScanStocktakeRequest
import com.sis.android.data.model.Stocktake
import com.sis.android.data.model.StocktakeActionResponse
import com.sis.android.data.model.StocktakeCandidate
import com.sis.android.data.model.StocktakePageResponse
import com.sis.android.data.model.StocktakeScanResponse
import com.sis.android.data.model.StocktakeItem
import com.sis.android.data.model.TransactionPrintData
import com.sis.android.data.model.report.*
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
import okhttp3.ResponseBody
import okhttp3.MultipartBody
import okhttp3.RequestBody

// ─── Auth DTOs ─────────────────────────────────────────────────────────────────

data class LoginRequest(
    @SerializedName("email") val email: String,
    @SerializedName("password") val password: String
)

data class DeactivateProductRequest(
    @SerializedName("confirm_deactivate") val confirmDeactivate: Boolean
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

data class ProfileResponse(
    @SerializedName("user_id") val userId: Int,
    @SerializedName("email") val email: String,
    @SerializedName("full_name") val fullName: String?,
    @SerializedName("phone") val phone: String?,
    @SerializedName("role") val role: String,
    @SerializedName("status") val status: String,
    @SerializedName("last_login_at") val lastLoginAt: String?,
    @SerializedName("created_at") val createdAt: String?
)

data class UpdateProfileRequest(
    @SerializedName("full_name") val fullName: String,
    @SerializedName("phone") val phone: String?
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
        @Body request: ChangePasswordRequest
    ): Response<Map<String, Any>>

    @GET("api/auth/profile")
    suspend fun getProfile(): Response<ProfileResponse>

    @PUT("api/auth/profile")
    suspend fun updateProfile(@Body request: UpdateProfileRequest): Response<ProfileResponse>

    // ========== REPORTS ==========

    @GET("api/reports/inventory-summary")
    suspend fun getInventorySummaryReport(
        @QueryMap filters: Map<String, @JvmSuppressWildcards Any?>,
        @Query("page") page: Int,
        @Query("size") size: Int
    ): ReportPage<InventorySummaryRow>

    @GET("api/reports/imports")
    suspend fun getImportReport(
        @QueryMap filters: Map<String, @JvmSuppressWildcards Any?>,
        @Query("page") page: Int,
        @Query("size") size: Int
    ): ReportPage<ImportReportRow>

    @GET("api/reports/exports")
    suspend fun getExportReport(
        @QueryMap filters: Map<String, @JvmSuppressWildcards Any?>,
        @Query("page") page: Int,
        @Query("size") size: Int
    ): ReportPage<ExportReportRow>

    @GET("api/reports/inventory-movements")
    suspend fun getInventoryMovementReport(
        @QueryMap filters: Map<String, @JvmSuppressWildcards Any?>,
        @Query("page") page: Int,
        @Query("size") size: Int
    ): ReportPage<InventoryMovementRow>

    @GET("api/reports/expiring-inventory")
    suspend fun getExpiringInventoryReport(
        @QueryMap filters: Map<String, @JvmSuppressWildcards Any?>,
        @Query("page") page: Int,
        @Query("size") size: Int
    ): ReportPage<ExpiringInventoryRow>

    @GET("api/reports/stocktake-discrepancies")
    suspend fun getStocktakeReport(
        @QueryMap filters: Map<String, @JvmSuppressWildcards Any?>,
        @Query("page") page: Int,
        @Query("size") size: Int
    ): ReportPage<StocktakeDiscrepancyRow>

    @Streaming
    @GET("api/reports/{reportType}/export/excel")
    suspend fun exportReportExcel(
        @Path("reportType") reportType: String,
        @QueryMap filters: Map<String, @JvmSuppressWildcards Any?>
    ): Response<ResponseBody>

    @Streaming
    @GET("api/reports/{reportType}/export/pdf")
    suspend fun exportReportPdf(
        @Path("reportType") reportType: String,
        @QueryMap filters: Map<String, @JvmSuppressWildcards Any?>
    ): Response<ResponseBody>

    @GET("api/reports/filter-options")
    suspend fun getReportFilterOptions(): Response<List<String>>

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
    suspend fun deactivateProduct(
        @Path("id") productId: Long,
        @Body request: DeactivateProductRequest
    ): ProductResponse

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
        @Query("batchCode") batchCode: String? = null,
        @Query("manufactureDateFrom") manufactureDateFrom: String? = null,
        @Query("manufactureDateTo") manufactureDateTo: String? = null,
        @Query("expiryDateFrom") expiryDateFrom: String? = null,
        @Query("expiryDateTo") expiryDateTo: String? = null,
        @Query("stockStatus") stockStatus: String? = null,
        @Query("sortBy") sortBy: String? = "product_name",
        @Query("sortDirection") sortDirection: String? = "ASC",
        @Query("page") page: Int = 1,
        @Query("size") size: Int = 10
    ): InventoryPageResponse

    @GET("api/inventory/{id}")
    suspend fun getInventoryDetail(
        @Path("id") inventoryId: Long
    ): InventoryDetailResponse

    @GET("api/inventory/by-product/{productId}")
    suspend fun getInventoryByProduct(
        @Path("productId") productId: Long
    ): InventoryByProductResponse

    @PATCH("api/inventory/{id}/reserved")
    suspend fun updateReservedQuantity(
        @Path("id") inventoryId: Long,
        @Body request: Map<String, Int>
    ): ReservedQuantityResponse

    // ========== ALERTS (UC34-UC35) ==========
    
    @GET("api/inventory/alerts/low-stock")
    suspend fun getLowStockAlerts(
        @Query("categoryId") categoryId: Long? = null,
        @Query("supplierId") supplierId: Long? = null,
        @Query("keyword") keyword: String? = null
    ): List<LowStockAlert>

    @GET("api/inventory/alerts/over-stock")
    suspend fun getOverStockAlerts(
        @Query("categoryId") categoryId: Long? = null,
        @Query("keyword") keyword: String? = null
    ): List<OverStockAlert>

    @GET("api/inventory/alerts/summary")
    suspend fun getAlertSummary(
        @Query("categoryId") categoryId: Long? = null,
        @Query("supplierId") supplierId: Long? = null,
        @Query("keyword") keyword: String? = null
    ): AlertSummary

    // ========== THRESHOLDS (UC33) ==========
    
    @GET("api/products/thresholds")
    suspend fun getProductThresholds(
        @Query("warehouseId") warehouseId: Long? = null,
        @Query("categoryId") categoryId: Long? = null,
        @Query("keyword") keyword: String? = null,
        @Query("page") page: Int = 1,
        @Query("size") size: Int = 10
    ): ThresholdPageResponse

    @PATCH("api/products/{id}/thresholds")
    suspend fun updateProductThresholds(
        @Path("id") productId: Long,
        @Body request: UpdateThresholdRequest
    ): UpdateThresholdResponse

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

    @GET("api/inventory/valuation/summary")
    suspend fun getValuationSummary(
        @Query("warehouseId") warehouseId: Long? = null,
        @Query("categoryId") categoryId: Long? = null
    ): ValuationSummary

    // ========== TRANSACTIONS (US40-US58, US73-US79) ==========

    @GET("api/transactions/imports")
    suspend fun getImportTransactions(
        @Query("warehouseId") warehouseId: Long? = null,
        @Query("supplierId") supplierId: Long? = null,
        @Query("productId") productId: Long? = null,
        @Query("status") status: String? = null,
        @Query("userId") userId: Long? = null,
        @Query("fromDate") fromDate: String? = null,
        @Query("toDate") toDate: String? = null,
        @Query("page") page: Int = 1,
        @Query("size") size: Int = 10
    ): TransactionImportPage

    @GET("api/transactions/movements")
    suspend fun getTransactionMovements(
        @Query("productId") productId: Long? = null,
        @Query("warehouseId") warehouseId: Long? = null,
        @Query("type") type: String? = null,
        @Query("status") status: String? = null,
        @Query("userId") userId: Long? = null,
        @Query("fromDate") fromDate: String? = null,
        @Query("toDate") toDate: String? = null,
        @Query("sortBy") sortBy: String = "txTime",
        @Query("sortDir") sortDir: String = "DESC",
        @Query("page") page: Int = 1,
        @Query("size") size: Int = 10
    ): TransactionMovementsPage

    @GET("api/transactions/{id}")
    suspend fun getTransactionDetail(
        @Path("id") transactionId: Long
    ): TransactionDetail

    @GET("api/stocktakes")
    suspend fun getStocktakes(
        @Query("warehouseId") warehouseId: Long? = null,
        @Query("status") status: String? = null,
        @Query("page") page: Int = 1,
        @Query("size") size: Int = 10
    ): StocktakePageResponse

    @POST("api/stocktakes")
    suspend fun createStocktake(
        @Body request: CreateStocktakeRequest
    ): Stocktake

    @GET("api/stocktakes/{id}")
    suspend fun getStocktake(
        @Path("id") stocktakeId: Long
    ): Stocktake

    @GET("api/stocktakes/{id}/candidates")
    suspend fun getStocktakeCandidates(
        @Path("id") stocktakeId: Long
    ): List<StocktakeCandidate>

    @POST("api/stocktakes/{id}/items")
    suspend fun addStocktakeItem(
        @Path("id") stocktakeId: Long,
        @Body request: AddStocktakeItemRequest
    ): StocktakeItem

    @POST("api/stocktakes/{id}/scan")
    suspend fun scanStocktake(
        @Path("id") stocktakeId: Long,
        @Body request: ScanStocktakeRequest
    ): StocktakeScanResponse

    @PATCH("api/stocktakes/{id}/items/{detailId}/count")
    suspend fun recordStocktakeCount(
        @Path("id") stocktakeId: Long,
        @Path("detailId") detailId: Long,
        @Body request: RecordStocktakeCountRequest
    ): StocktakeItem

    @POST("api/stocktakes/{id}/submit")
    suspend fun submitStocktake(
        @Path("id") stocktakeId: Long
    ): StocktakeActionResponse

    @POST("api/stocktakes/{id}/approve")
    suspend fun approveStocktake(
        @Path("id") stocktakeId: Long
    ): StocktakeActionResponse

    @POST("api/stocktakes/{id}/reject")
    suspend fun rejectStocktake(
        @Path("id") stocktakeId: Long,
        @Body request: RejectStocktakeRequest
    ): StocktakeActionResponse

    @POST("api/stocktakes/{id}/apply")
    suspend fun applyStocktake(
        @Path("id") stocktakeId: Long
    ): StocktakeActionResponse

    @GET("api/transactions/{id}/print")
    suspend fun getTransactionPrintData(
        @Path("id") transactionId: Long
    ): TransactionPrintData

    @POST("api/transactions")
    suspend fun createTransaction(
        @Body request: CreateTransactionRequest
    ): TransactionDetail

    @PUT("api/transactions/{id}")
    suspend fun updateTransaction(
        @Path("id") transactionId: Long,
        @Body request: UpdateTransactionRequest
    ): TransactionDetail

    @DELETE("api/transactions/{id}")
    suspend fun deleteTransaction(
        @Path("id") transactionId: Long
    ): Response<Unit>

    @POST("api/transactions/{id}/submit")
    suspend fun submitTransaction(
        @Path("id") transactionId: Long
    ): TransactionDetail

    @POST("api/transactions/{id}/approve")
    suspend fun approveTransaction(
        @Path("id") transactionId: Long
    ): TransactionDetail

    @POST("api/transactions/{id}/reject")
    suspend fun rejectTransaction(
        @Path("id") transactionId: Long,
        @Body request: RejectionRequest
    ): TransactionDetail

    @POST("api/transactions/{id}/confirm")
    suspend fun confirmTransaction(
        @Path("id") transactionId: Long
    ): TransactionDetail

    @POST("api/transactions/{id}/cancel")
    suspend fun cancelTransaction(
        @Path("id") transactionId: Long
    ): TransactionDetail

    @POST("api/transactions/export")
    suspend fun createExportTransaction(
        @Body request: com.sis.android.data.model.CreateExportTransactionRequest
    ): com.sis.android.data.model.CreateExportTransactionResponse

    @PUT("api/transactions/export/{id}")
    suspend fun updateExportTransaction(
        @Path("id") transactionId: Long,
        @Body request: com.sis.android.data.model.CreateExportTransactionRequest
    ): com.sis.android.data.model.CreateExportTransactionResponse

    @POST("api/transactions/export/{id}/submit")
    suspend fun submitExportTransaction(
        @Path("id") transactionId: Long
    ): com.sis.android.data.model.SubmitExportTransactionResponse

    @POST("api/transactions/export/{id}/approve")
    suspend fun approveExportTransaction(
        @Path("id") transactionId: Long
    ): com.sis.android.data.model.ApproveExportTransactionResponse

    @POST("api/transactions/export/{id}/reject")
    suspend fun rejectExportTransaction(
        @Path("id") transactionId: Long,
        @Body request: com.sis.android.data.model.RejectExportTransactionRequest
    ): com.sis.android.data.model.RejectExportTransactionResponse

    @POST("api/transactions/export/{id}/complete")
    suspend fun completeExportTransaction(
        @Path("id") transactionId: Long
    ): com.sis.android.data.model.CompleteExportTransactionResponse

    @POST("api/transactions/export/{id}/cancel")
    suspend fun cancelExportTransaction(
        @Path("id") transactionId: Long,
        @Body request: com.sis.android.data.model.CancelExportTransactionRequest
    ): com.sis.android.data.model.CancelExportTransactionResponse

    @GET("api/inventory/recommend-fefo")
    suspend fun getFefoRecommendation(
        @Query("warehouseId") warehouseId: Long,
        @Query("productId") productId: Long,
        @Query("requestedQuantity") requestedQuantity: java.math.BigDecimal
    ): com.sis.android.data.model.FefoRecommendationResponse

    @GET("api/inventory/expiry-alerts")
    suspend fun getExpiryAlerts(
        @Query("warehouseId") warehouseId: Long? = null,
        @Query("daysThreshold") daysThreshold: Int = 30,
        @Query("categoryId") categoryId: Long? = null,
        @Query("supplierId") supplierId: Long? = null,
        @Query("keyword") keyword: String? = null,
        @Query("page") page: Int = 1,
        @Query("size") size: Int = 10
    ): com.sis.android.data.model.InventoryExpiryAlertPageResponse

    @GET("api/warehouses")
    suspend fun getWarehouses(): List<com.sis.android.data.model.WarehouseOption>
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
