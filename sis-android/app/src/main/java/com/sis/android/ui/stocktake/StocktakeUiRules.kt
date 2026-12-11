package com.sis.android.ui.stocktake

internal object StocktakeUiRules {
    fun parseActualQuantity(value: String): Int? =
        value.trim().toIntOrNull()?.takeIf { it >= 0 }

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
