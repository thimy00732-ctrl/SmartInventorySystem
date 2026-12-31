package com.sis.backend.service

import com.sis.backend.dto.ProductThresholdResponse
import com.sis.backend.dto.PageResult
import com.sis.backend.dto.UpdateThresholdRequest
import com.sis.backend.dto.UpdateThresholdResponse
import com.sis.backend.exception.InvalidThresholdException
import com.sis.backend.exception.ResourceNotFoundException
import com.sis.backend.repository.ProductRepository
import com.sis.backend.repository.ThresholdRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Service xử lý nghiệp vụ liên quan đến ngưỡng tồn kho (UC33).
 * 
 * @property productRepository Repository sản phẩm.
 * @property thresholdRepository Repository ngưỡng.
 */
class ThresholdService(
    private val productRepository: ProductRepository,
    private val thresholdRepository: ThresholdRepository
) {
    
    /**
     * Lấy danh sách sản phẩm có thiết lập ngưỡng tồn kho (UC33 GET).
     * 
     * @param warehouseId Lọc theo kho (null = tất cả kho).
     * @return Danh sách sản phẩm kèm alertLevel.
     */
    suspend fun getProductsWithThresholds(
        warehouseId: Long? = null,
        categoryId: Long? = null,
        keyword: String? = null
    ): List<ProductThresholdResponse> {
        return withContext(Dispatchers.IO) {
            thresholdRepository.findProductsWithThresholds(warehouseId, categoryId, keyword)
        }
    }

    suspend fun getProductsWithThresholdsPage(
        warehouseId: Long? = null,
        categoryId: Long? = null,
        keyword: String? = null,
        page: Int = 1,
        size: Int = 10
    ): PageResult<ProductThresholdResponse> = withContext(Dispatchers.IO) {
        require(page >= 1) { "Số trang phải >= 1." }
        require(size in 1..100) { "Kích thước trang phải từ 1 đến 100." }
        val (items, totalItems) = thresholdRepository.findProductsWithThresholdsPage(
            warehouseId, categoryId, keyword, page, size
        )
        val totalPages = if (totalItems == 0L) 0 else ((totalItems - 1) / size + 1).toInt()
        PageResult(items, page, size, totalItems, totalPages)
    }
    
    /**
     * Cập nhật ngưỡng tồn kho cho sản phẩm (UC33 PATCH).
     * 
     * Validation:
     * - minStock >= 0
     * - maxStock >= minStock
     * - Sản phẩm phải tồn tại và đang hoạt động
     * 
     * CHỈ ADMIN được gọi (RolePolicy.PRODUCT_THRESHOLDS_UPDATE).
     * 
     * @param productId Mã sản phẩm.
     * @param request Dữ liệu ngưỡng mới.
     * @return Thông tin ngưỡng sau khi cập nhật.
     * @throws ResourceNotFoundException Nếu sản phẩm không tồn tại.
     * @throws InvalidThresholdException Nếu ngưỡng không hợp lệ.
     */
    suspend fun updateThresholds(
        productId: Long,
        request: UpdateThresholdRequest
    ): UpdateThresholdResponse = withContext(Dispatchers.IO) {
        
        // Validation: minStock >= 0
        if (request.minStock < 0) {
            throw InvalidThresholdException("Ngưỡng tối thiểu không được âm.")
        }
        
        // Validation: maxStock >= minStock
        if (request.maxStock < request.minStock) {
            throw InvalidThresholdException("Ngưỡng tối đa phải lớn hơn hoặc bằng ngưỡng tối thiểu.")
        }
        
        // Kiểm tra sản phẩm tồn tại
        val product = productRepository.findById(productId)
            ?: throw ResourceNotFoundException("Sản phẩm", productId)
        
        if (!product.isActive) {
            throw InvalidThresholdException("Không thể cập nhật ngưỡng cho sản phẩm đã ngừng hoạt động.")
        }

        // Cập nhật ngưỡng
        val success = productRepository.updateThresholds(
            productId = productId,
            minStock = request.minStock,
            maxStock = request.maxStock
        )
        
        if (!success) {
            throw ResourceNotFoundException("Sản phẩm", productId)
        }
        
        val updatedThreshold = thresholdRepository.findProductsWithThresholds(productId = productId)
            .singleOrNull()
            ?: throw ResourceNotFoundException("Sản phẩm", productId)

        UpdateThresholdResponse(
            productId = product.productId,
            minStock = request.minStock,
            maxStock = request.maxStock,
            totalStock = updatedThreshold.totalStock,
            alertLevel = updatedThreshold.alertLevel
        )
    }
}
