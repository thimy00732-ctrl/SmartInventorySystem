package com.sis.android.data.model

import com.google.gson.annotations.SerializedName
import java.math.BigDecimal
import java.math.RoundingMode

/*
 * File này định nghĩa model dữ liệu cho module quản lý tồn kho.
 * Mục tiêu: chuẩn hóa trạng thái tồn kho, trạng thái hết hạn và thông tin lô hàng
 * để màn hình Tồn kho trong giai đoạn đầu có thể render dữ liệu nhất quán.
 */
enum class StockStatusFilter {
    ALL,
    IN_STOCK,
    OUT,
    RESERVED
}

enum class ExpiryStatus {
    NONE,
    EXPIRED,
    NEAR_EXPIRY,
    OK
}

data class InventoryItem(
    @SerializedName("inventoryId", alternate = ["inventory_id"]) val inventoryId: Long = 0L,
    @SerializedName("productId", alternate = ["product_id"]) val productId: Long = 0L,
    @SerializedName("imageUrl", alternate = ["image_url"]) val imageUrl: String? = null,
    @SerializedName("sku") val sku: String = "",
    @SerializedName("productName", alternate = ["product_name"]) val productName: String = "",
    @SerializedName("barcode") val barcode: String? = null,
    @SerializedName("categoryName", alternate = ["category_name"]) val categoryName: String? = null,
    @SerializedName("unit") val unit: String = "Cái",
    @SerializedName("warehouseId", alternate = ["warehouse_id"]) val warehouseId: Long = 0L,
    @SerializedName("warehouseName", alternate = ["warehouse_name"]) val warehouseName: String = "",
    @SerializedName("batchCode", alternate = ["batch_code"]) val batchCode: String? = null,
    @SerializedName("noBatch", alternate = ["no_batch"]) val noBatch: Boolean = false,
    @SerializedName("expiryDate", alternate = ["expiry_date"]) val expiryDate: String? = null,
    @SerializedName("manufactureDate", alternate = ["manufacture_date"]) val manufactureDate: String? = null,
    @SerializedName("updatedAt", alternate = ["updated_at"]) val updatedAt: String? = null,
    @SerializedName("expiryStatus", alternate = ["expiry_status"]) val expiryStatus: ExpiryStatus = ExpiryStatus.OK,
    @SerializedName("stockQuantity", alternate = ["stock_quantity"]) val stockQuantity: Int = 0,
    @SerializedName("reservedQuantity", alternate = ["reserved_quantity"]) val reservedQuantity: Int = 0,
    @SerializedName("availableQuantity", alternate = ["available_quantity"]) val availableQuantity: Int = stockQuantity - reservedQuantity
) {
    val displayBatch: String
        get() = if (batchCode.isNullOrBlank()) "Không theo lô" else batchCode
}

/*
 * Thông tin thuộc sản phẩm, được hiển thị cùng dòng tồn trong màn hình chi tiết.
 * Dữ liệu có thể null khi API không cung cấp barcode, danh mục hoặc nhà cung cấp.
 */
data class InventoryProductDetails(
    val barcode: String? = null,
    val categoryName: String? = null,
    val supplierName: String? = null,
    val isActive: Boolean = true,
    val minStock: Int = 0,
    val maxStock: Int = 0,
    val costPrice: BigDecimal = BigDecimal.ZERO
)

data class InventoryDetailResponse(
    @SerializedName("inventoryId", alternate = ["inventory_id"]) val inventoryId: Long,
    @SerializedName("batchCode", alternate = ["batch_code"]) val batchCode: String?,
    @SerializedName("noBatch", alternate = ["no_batch"]) val noBatch: Boolean,
    @SerializedName("manufactureDate", alternate = ["manufacture_date"]) val manufactureDate: String?,
    @SerializedName("expiryDate", alternate = ["expiry_date"]) val expiryDate: String?,
    @SerializedName("expiryStatus", alternate = ["expiry_status"]) val expiryStatus: String,
    @SerializedName("stockQuantity", alternate = ["stock_quantity"]) val stockQuantity: Int,
    @SerializedName("reservedQuantity", alternate = ["reserved_quantity"]) val reservedQuantity: Int,
    @SerializedName("availableQuantity", alternate = ["available_quantity"]) val availableQuantity: Int,
    @SerializedName("updatedAt", alternate = ["updated_at"]) val updatedAt: String,
    @SerializedName("warehouseId", alternate = ["warehouse_id"]) val warehouseId: Long,
    @SerializedName("warehouseName", alternate = ["warehouse_name"]) val warehouseName: String,
    @SerializedName("productId", alternate = ["product_id"]) val productId: Long,
    @SerializedName("sku") val sku: String,
    @SerializedName("barcode") val barcode: String?,
    @SerializedName("productName", alternate = ["product_name"]) val productName: String,
    @SerializedName("imageUrl", alternate = ["image_url"]) val imageUrl: String?,
    @SerializedName("unit") val unit: String,
    @SerializedName("minStock", alternate = ["min_stock"]) val minStock: Int,
    @SerializedName("maxStock", alternate = ["max_stock"]) val maxStock: Int,
    @SerializedName("isActive", alternate = ["is_active"]) val isActive: Boolean,
    @SerializedName("categoryId", alternate = ["category_id"]) val categoryId: Long?,
    @SerializedName("categoryName", alternate = ["category_name"]) val categoryName: String?,
    @SerializedName("supplierId", alternate = ["supplier_id"]) val supplierId: Long?,
    @SerializedName("supplierName", alternate = ["supplier_name"]) val supplierName: String?
)

data class InventoryByProductResponse(
    @SerializedName("items") val items: List<InventoryItem>,
    @SerializedName("totalStock", alternate = ["total_stock"]) val totalStock: Int,
    @SerializedName("totalReserved", alternate = ["total_reserved"]) val totalReserved: Int,
    @SerializedName("totalAvailable", alternate = ["total_available"]) val totalAvailable: Int
)

data class ReservedQuantityResponse(
    @SerializedName("inventoryId", alternate = ["inventory_id"]) val inventoryId: Long,
    @SerializedName("stockQuantity", alternate = ["stock_quantity"]) val stockQuantity: Int,
    @SerializedName("reservedQuantity", alternate = ["reserved_quantity"]) val reservedQuantity: Int,
    @SerializedName("availableQuantity", alternate = ["available_quantity"]) val availableQuantity: Int,
    @SerializedName("updatedAt", alternate = ["updated_at"]) val updatedAt: String
)

/*
 * Dòng tổng hợp theo sản phẩm dùng cho thiết lập ngưỡng và cảnh báo tồn kho.
 */
data class InventoryThresholdProduct(
    val productId: Long,
    val sku: String,
    val productName: String,
    val unit: String,
    val categoryName: String,
    val supplierName: String,
    val totalStock: Int,
    val minStock: Int,
    val maxStock: Int,
    val isActive: Boolean = true
)

/*
 * Dòng giá trị tồn kho tổng hợp theo từng kho và sản phẩm.
 */
data class InventoryValuationRow(
    val warehouseId: Long,
    val warehouseName: String,
    val productId: Long,
    val sku: String,
    val productName: String,
    val categoryName: String,
    val totalQuantity: Int,
    val currentCostPrice: BigDecimal
) {
    val stockValue: BigDecimal
        get() = currentCostPrice
            .multiply(BigDecimal.valueOf(totalQuantity.toLong()))
            .setScale(2, RoundingMode.HALF_UP)
}

enum class InventorySortBy {
    PRODUCT_NAME,
    STOCK_QUANTITY,
    EXPIRY_DATE
}

/*
 * Alert models for UC34-UC35
 */
data class LowStockAlert(
    @SerializedName("productId", alternate = ["product_id"]) val productId: Long,
    @SerializedName("sku") val sku: String,
    @SerializedName("productName", alternate = ["product_name"]) val productName: String,
    @SerializedName("unit") val unit: String,
    @SerializedName("supplierId", alternate = ["supplier_id"]) val supplierId: Long?,
    @SerializedName("supplierName", alternate = ["supplier_name"]) val supplierName: String?,
    @SerializedName("totalStock", alternate = ["total_stock"]) val totalStock: Int,
    @SerializedName("minStock", alternate = ["min_stock"]) val minStock: Int,
    @SerializedName("missingQuantity", alternate = ["missing_quantity"]) val missingQuantity: Int,
    @SerializedName("level") val level: String // "OUT_OF_STOCK" | "LOW"
)

data class OverStockAlert(
    @SerializedName("productId", alternate = ["product_id"]) val productId: Long,
    @SerializedName("sku") val sku: String,
    @SerializedName("productName", alternate = ["product_name"]) val productName: String,
    @SerializedName("unit") val unit: String,
    @SerializedName("totalStock", alternate = ["total_stock"]) val totalStock: Int,
    @SerializedName("maxStock", alternate = ["max_stock"]) val maxStock: Int,
    @SerializedName("excessQuantity", alternate = ["excess_quantity"]) val excessQuantity: Int,
    @SerializedName("excessPercent", alternate = ["excess_percent"]) val excessPercent: String?
)

data class AlertSummary(
    @SerializedName("lowStockCount", alternate = ["low_stock_count"]) val lowStockCount: Int,
    @SerializedName("outOfStockCount", alternate = ["out_of_stock_count"]) val outOfStockCount: Int,
    @SerializedName("overStockCount", alternate = ["over_stock_count"]) val overStockCount: Int
)

/*
 * Threshold models for UC33
 */
data class ThresholdProduct(
    @SerializedName("productId", alternate = ["product_id"]) val productId: Long,
    @SerializedName("sku") val sku: String,
    @SerializedName("productName", alternate = ["product_name"]) val productName: String,
    @SerializedName("unit") val unit: String,
    @SerializedName("totalStock", alternate = ["total_stock"]) val totalStock: Int,
    @SerializedName("totalReserved", alternate = ["total_reserved"]) val totalReserved: Int,
    @SerializedName("totalAvailable", alternate = ["total_available"]) val totalAvailable: Int,
    @SerializedName("minStock", alternate = ["min_stock"]) val minStock: Int,
    @SerializedName("maxStock", alternate = ["max_stock"]) val maxStock: Int,
    @SerializedName("alertLevel", alternate = ["alert_level"]) val alertLevel: String // OUT_OF_STOCK, LOW, OVER, NORMAL
)

data class ThresholdPageResponse(
    @SerializedName("items") val items: List<ThresholdProduct>,
    @SerializedName("page") val page: Int,
    @SerializedName("size") val size: Int,
    @SerializedName("totalItems", alternate = ["total_items"]) val totalItems: Long,
    @SerializedName("totalPages", alternate = ["total_pages"]) val totalPages: Int
)

data class UpdateThresholdRequest(
    @SerializedName("minStock") val minStock: Int,
    @SerializedName("maxStock") val maxStock: Int
)

data class UpdateThresholdResponse(
    @SerializedName("productId") val productId: Long,
    @SerializedName("minStock") val minStock: Int,
    @SerializedName("maxStock") val maxStock: Int,
    @SerializedName("totalStock") val totalStock: Int,
    @SerializedName("alertLevel") val alertLevel: String
)

/*
 * Stock Ledger models for UC36
 */
data class StockLedgerEntry(
    @SerializedName("warehouseId", alternate = ["warehouse_id"]) val warehouseId: Long,
    @SerializedName("warehouseName", alternate = ["warehouse_name"]) val warehouseName: String,
    @SerializedName("productId", alternate = ["product_id"]) val productId: Long,
    @SerializedName("sku") val sku: String,
    @SerializedName("productName", alternate = ["product_name"]) val productName: String,
    @SerializedName("unit") val unit: String,
    @SerializedName("openingQty", alternate = ["opening_qty"]) val openingQty: BigDecimal,
    @SerializedName("importQty", alternate = ["import_qty"]) val importQty: BigDecimal,
    @SerializedName("exportQty", alternate = ["export_qty"]) val exportQty: BigDecimal,
    @SerializedName("transferInQty", alternate = ["transfer_in_qty"]) val transferInQty: BigDecimal,
    @SerializedName("transferOutQty", alternate = ["transfer_out_qty"]) val transferOutQty: BigDecimal,
    @SerializedName("adjustNet", alternate = ["adjust_net"]) val adjustNet: BigDecimal,
    @SerializedName("closingQty", alternate = ["closing_qty"]) val closingQty: BigDecimal
)

data class StockLedgerTotal(
    @SerializedName("openingQty", alternate = ["opening_qty"]) val openingQty: BigDecimal,
    @SerializedName("importQty", alternate = ["import_qty"]) val importQty: BigDecimal,
    @SerializedName("exportQty", alternate = ["export_qty"]) val exportQty: BigDecimal,
    @SerializedName("transferInQty", alternate = ["transfer_in_qty"]) val transferInQty: BigDecimal,
    @SerializedName("transferOutQty", alternate = ["transfer_out_qty"]) val transferOutQty: BigDecimal,
    @SerializedName("adjustNet", alternate = ["adjust_net"]) val adjustNet: BigDecimal,
    @SerializedName("closingQty", alternate = ["closing_qty"]) val closingQty: BigDecimal
)

data class StockLedgerResponse(
    @SerializedName("items") val items: List<StockLedgerEntry>,
    @SerializedName("total") val total: StockLedgerTotal,
    @SerializedName("note") val note: String? = null,
    @SerializedName("page") val page: Int,
    @SerializedName("size") val size: Int,
    @SerializedName("totalItems", alternate = ["total_items"]) val totalItems: Long,
    @SerializedName("totalPages", alternate = ["total_pages"]) val totalPages: Int
)

/*
 * Valuation models for UC39
 */
data class ValuationDetail(
    @SerializedName("warehouseId", alternate = ["warehouse_id"]) val warehouseId: Long,
    @SerializedName("warehouseName", alternate = ["warehouse_name"]) val warehouseName: String,
    @SerializedName("productId", alternate = ["product_id"]) val productId: Long,
    @SerializedName("sku") val sku: String,
    @SerializedName("productName", alternate = ["product_name"]) val productName: String,
    @SerializedName("totalQuantity", alternate = ["total_quantity"]) val totalQuantity: Int,
    @SerializedName("currentCostPrice", alternate = ["current_cost_price"]) val currentCostPrice: BigDecimal,
    @SerializedName("stockValue", alternate = ["stock_value"]) val stockValue: BigDecimal
)

data class ValuationSummary(
    @SerializedName("totalValue", alternate = ["total_value"]) val totalValue: BigDecimal,
    @SerializedName("totalQuantity", alternate = ["total_quantity"]) val totalQuantity: Int,
    @SerializedName("productCount", alternate = ["product_count"]) val productCount: Int,
    @SerializedName("warehouses") val warehouses: List<WarehouseValuation> = emptyList()
)

data class WarehouseValuation(
    @SerializedName("warehouseId", alternate = ["warehouse_id"]) val warehouseId: Long,
    @SerializedName("warehouseName", alternate = ["warehouse_name"]) val warehouseName: String,
    @SerializedName("totalValue", alternate = ["total_value"]) val totalValue: BigDecimal,
    @SerializedName("totalQuantity", alternate = ["total_quantity"]) val totalQuantity: Int
)

data class ValuationResponse(
    @SerializedName("items") val items: List<ValuationDetail>,
    @SerializedName("total") val total: BigDecimal,
    @SerializedName("summary") val summary: ValuationSummary?,
    @SerializedName("page") val page: Int,
    @SerializedName("size") val size: Int,
    @SerializedName("totalItems", alternate = ["total_items"]) val totalItems: Long,
    @SerializedName("totalPages", alternate = ["total_pages"]) val totalPages: Int
)

/*
 * Inventory page response for UC29
 */
data class InventoryPageResponse(
    @SerializedName("items") val items: List<InventoryItem>,
    @SerializedName("page") val page: Int,
    @SerializedName("size") val size: Int,
    @SerializedName("totalItems", alternate = ["total_items"]) val totalItems: Long,
    @SerializedName("totalPages", alternate = ["total_pages"]) val totalPages: Int
)
