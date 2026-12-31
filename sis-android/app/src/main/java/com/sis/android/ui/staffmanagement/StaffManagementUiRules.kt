package com.sis.android.ui.staffmanagement

import com.sis.android.data.model.ManagedStaff

internal object StaffManagementUiRules {
    const val PageSize = 10

    fun pageCount(itemCount: Int): Int =
        ((itemCount.coerceAtLeast(0).toLong() + PageSize - 1) / PageSize).toInt()

    fun itemsForPage(items: List<ManagedStaff>, page: Int): List<ManagedStaff> {
        val start = ((page.coerceAtLeast(1) - 1).toLong() * PageSize)
            .coerceAtMost(items.size.toLong())
            .toInt()
        return items.drop(start).take(PageSize)
    }
}
