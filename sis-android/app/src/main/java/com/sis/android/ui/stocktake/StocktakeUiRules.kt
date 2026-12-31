package com.sis.android.ui.stocktake

import com.sis.android.data.model.StocktakeItem

internal object StocktakeUiRules {
    fun parseActualQuantity(value: String): Int? =
        value.trim().toIntOrNull()?.takeIf { it >= 0 }

    fun canCreateStocktake(
        warehouseId: Long?,
        isCreating: Boolean,
        isLoadingWarehouses: Boolean
    ): Boolean = warehouseId != null && !isCreating && !isLoadingWarehouses

    fun normalizeNote(value: String): String? =
        value.trim().takeIf(String::isNotEmpty)

    fun canSubmitCounts(items: List<StocktakeItem>): Boolean =
        items.isNotEmpty() && items.all { it.actualQuantity != null }

    fun canEditDraft(
        status: String,
        role: String,
        createdById: Long,
        currentUserId: Long
    ): Boolean = status == "DRAFT" &&
        (role == "ADMIN" || createdById == currentUserId)

    fun canReview(
        status: String,
        role: String,
        createdById: Long,
        currentUserId: Long
    ): Boolean = status == "PENDING" &&
        role == "ADMIN" &&
        createdById != currentUserId

    fun canApply(status: String, role: String): Boolean =
        status == "APPROVED" && role == "ADMIN"

    fun statusLabel(status: String): String = when (status) {
        "DRAFT" -> "Nháp"
        "PENDING" -> "Chờ duyệt"
        "APPROVED" -> "Đã duyệt"
        "REJECTED" -> "Từ chối"
        "COMPLETED" -> "Hoàn tất"
        "CANCELLED" -> "Đã hủy"
        else -> status
    }
}
