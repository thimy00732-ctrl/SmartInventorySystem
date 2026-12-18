package com.sis.backend.service

import com.sis.backend.dto.*
import com.sis.backend.exception.ResourceNotFoundException
import com.sis.backend.exception.InvalidReservedQuantityException
import com.sis.backend.mapper.toDetailResponse
import com.sis.backend.mapper.toItemResponse
import com.sis.backend.mapper.toUpdateReservedResponse
import com.sis.backend.repository.InventoryRepository
import com.sis.backend.repository.ProductRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Service xử lý nghiệp vụ tồn kho (UC29-32).
 * 
 * Chịu trách nhiệm validation, tính toán tổng, gọi repository.
 */
class InventoryService(
    private val inventoryRepository: InventoryRepository,
    private val productRepository: ProductRepository
) {
    // Ngưỡng cận hạn (từ config, hardcode tạm)
    // TODO: Đọc từ application.conf bằng environment.config
    private val nearExpiryDays = 30
    
    /**
     * UC29: Lấy danh sách tồn kho có lọc và phân trang.
     * 
     * @param filter Điều kiện lọc
     * @param page Trang hiện tại (bắt đầu từ 1)
     * @param size Số item tối đa/trang
     * @return PageResult<InventoryItemResponse>
     */
    suspend fun getInventoryPage(
        filter: InventorySearchFilter = InventorySearchFilter(),
        page: Int = 1,
        size: Int = 10
    ): PageResult<InventoryItemResponse> = withContext(Dispatchers.IO) {
        val result = inventoryRepository.findPage(filter, page, size)
        
        PageResult(
            items = result.items.map { it.toItemResponse(nearExpiryDays) },
            page = result.page,
            size = result.size,
            totalItems = result.totalItems,
            totalPages = result.totalPages
        )
    }
    
    /**
     * UC30: Lấy chi tiết tồn kho theo ID.
     * 
     * @param inventoryId ID dòng tồn kho
     * @return InventoryDetailResponse
     * @throws ResourceNotFoundException nếu không tồn tại
     */
    suspend fun getInventoryDetail(inventoryId: Long): InventoryDetailResponse = withContext(Dispatchers.IO) {
        val inventory = inventoryRepository.findById(inventoryId)
            ?: throw ResourceNotFoundException("Dòng tồn kho", inventoryId)
        
        // Lấy thông tin sản phẩm (min_stock, max_stock, is_active)
        val product = productRepository.findById(inventory.productId)
            ?: throw ResourceNotFoundException("Sản phẩm", inventory.productId)
        
        inventory.toDetailResponse(
            nearExpiryDays = nearExpiryDays,
            minStock = product.minStock,
            maxStock = product.maxStock,
            isActive = product.isActive
        )
    }
    
    /**
     * UC30: Lấy danh sách tồn kho theo sản phẩm.
     * 
     * Chỉ lấy kho đang hoạt động, tính tổng ở service.
     * 
     * @param productId ID sản phẩm
     * @return InventoryByProductResponse với items và dòng tổng
     * @throws ResourceNotFoundException nếu sản phẩm không tồn tại
     */
    suspend fun getInventoryByProduct(productId: Long): InventoryByProductResponse = withContext(Dispatchers.IO) {
        // Kiểm tra sản phẩm có tồn tại không
        val product = productRepository.findById(productId)
            ?: throw ResourceNotFoundException("Sản phẩm", productId)
        
        // Lấy các dòng inventory
        val inventoryList = inventoryRepository.findByProductId(productId)
        
        // Tính tổng (không dùng sum trên trang, tính trên toàn bộ kết quả)
        val totalStock = inventoryList.sumOf { it.stockQuantity }
        val totalReserved = inventoryList.sumOf { it.reservedQuantity }
        val totalAvailable = inventoryList.sumOf { it.availableQuantity }
        
        InventoryByProductResponse(
            items = inventoryList.map { it.toItemResponse(nearExpiryDays) },
            totalStock = totalStock,
            totalReserved = totalReserved,
            totalAvailable = totalAvailable
        )
    }
    
    /**
     * UC31: Cập nhật reserved_quantity.
     * 
     * Validation:
     * - 0 <= n <= stock_quantity
     * - Trong transaction với FOR UPDATE lock
     * 
     * @param inventoryId ID dòng tồn kho
     * @param newReservedQuantity Số lượng giữ chỗ mới
     * @return UpdateReservedResponse
     * @throws ResourceNotFoundException nếu không tồn tại
     * @throws InvalidReservedQuantityException nếu vi phạm ràng buộc
     */
    suspend fun updateReservedQuantity(
        inventoryId: Long,
        newReservedQuantity: Int
    ): UpdateReservedResponse = withContext(Dispatchers.IO) {
        try {
            // Repository đã xử lý transaction và validation
            val updatedInventory = inventoryRepository.updateReserved(inventoryId, newReservedQuantity)
                ?: throw ResourceNotFoundException("Dòng tồn kho", inventoryId)
            
            updatedInventory.toUpdateReservedResponse()
            
        } catch (e: IllegalArgumentException) {
            // Ném lại với InvalidReservedQuantityException
            throw InvalidReservedQuantityException(e.message ?: "Số lượng giữ chỗ không hợp lệ.")
        }
    }

    /**
     * US-77 / UC77: Lấy danh sách cảnh báo hàng cận hạn sử dụng.
     */
    suspend fun getExpiryAlerts(
        warehouseId: Long? = null,
        daysThreshold: Int = 30,
        categoryId: Long? = null,
        supplierId: Long? = null,
        keyword: String? = null,
        page: Int = 1,
        size: Int = 10
    ): InventoryExpiryAlertPageResponse = withContext(Dispatchers.IO) {
        val (items, totalItems) = inventoryRepository.getExpiryAlerts(
            warehouseId = warehouseId,
            daysThreshold = daysThreshold,
            categoryId = categoryId,
            supplierId = supplierId,
            keyword = keyword,
            page = page,
            size = size
        )

        val totalPages = if (totalItems == 0L) 0 else ((totalItems - 1) / size + 1).toInt()
        val criticalCount = items.count { it.alertLevel == "CRITICAL" }
        val warningCount = items.count { it.alertLevel == "WARNING" }
        val infoCount = items.count { it.alertLevel == "INFO" }

        InventoryExpiryAlertPageResponse(
            items = items,
            page = page,
            size = size,
            totalItems = totalItems,
            totalPages = totalPages,
            criticalCount = criticalCount,
            warningCount = warningCount,
            infoCount = infoCount
        )
    }

    /**
     * US-80 / UC80: Thuật toán đề xuất phân bổ lô xuất kho theo quy tắc FEFO (First Expired, First Out).
     */
    suspend fun recommendFefoBatches(
        warehouseId: Long,
        productId: Long,
        requestedQuantity: java.math.BigDecimal
    ): com.sis.backend.dto.FefoRecommendationResponse = withContext(Dispatchers.IO) {
        if (warehouseId <= 0) {
            throw com.sis.backend.exception.ValidationException("warehouseId phải lớn hơn 0")
        }
        if (productId <= 0) {
            throw com.sis.backend.exception.ValidationException("productId phải lớn hơn 0")
        }
        if (requestedQuantity <= java.math.BigDecimal.ZERO) {
            throw com.sis.backend.exception.ValidationException("requestedQuantity phải lớn hơn 0")
        }

        val batches = inventoryRepository.getFefoBatchesForProduct(warehouseId, productId)

        var remainingToAllocate = requestedQuantity
        val allocations = mutableListOf<com.sis.backend.dto.FefoRecommendationItem>()

        for (batch in batches) {
            if (remainingToAllocate <= java.math.BigDecimal.ZERO) break

            val allocateAmount = batch.availableQuantity.min(remainingToAllocate)
            if (allocateAmount > java.math.BigDecimal.ZERO) {
                allocations.add(batch.copy(allocatedQuantity = allocateAmount))
                remainingToAllocate = remainingToAllocate.subtract(allocateAmount)
            }
        }

        val totalAllocated = requestedQuantity.subtract(remainingToAllocate)
        val isFullyAllocated = (remainingToAllocate <= java.math.BigDecimal.ZERO)

        val message = if (isFullyAllocated) {
            "Phân bổ thành công ${requestedQuantity.toPlainString()} sản phẩm qua ${allocations.size} lô theo quy tắc FEFO."
        } else {
            "Chỉ phân bổ được ${totalAllocated.toPlainString()}/${requestedQuantity.toPlainString()} sản phẩm. Còn thiếu ${remainingToAllocate.toPlainString()} sản phẩm."
        }

        com.sis.backend.dto.FefoRecommendationResponse(
            warehouseId = warehouseId,
            productId = productId,
            requestedQuantity = requestedQuantity,
            totalAllocatedQuantity = totalAllocated,
            shortageQuantity = remainingToAllocate,
            isFullyAllocated = isFullyAllocated,
            allocations = allocations,
            message = message
        )
    }
}
