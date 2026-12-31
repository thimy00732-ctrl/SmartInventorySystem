package com.sis.android.ui.staffmanagement

import com.sis.android.data.model.ManagedStaff
import org.junit.Assert.assertEquals
import org.junit.Test

class StaffManagementUiRulesTest {
    @Test
    fun `page size is ten and final page contains remainder`() {
        val staff = (1..12).map { ManagedStaff(id = it, fullName = "Staff $it", email = "$it@example.com") }

        assertEquals(2, StaffManagementUiRules.pageCount(staff.size))
        assertEquals(staff.take(10), StaffManagementUiRules.itemsForPage(staff, 1))
        assertEquals(staff.drop(10), StaffManagementUiRules.itemsForPage(staff, 2))
    }

    @Test
    fun `invalid page values are safely bounded`() {
        val staff = (1..10).map { ManagedStaff(id = it, fullName = "Staff $it", email = "$it@example.com") }

        assertEquals(staff.take(10), StaffManagementUiRules.itemsForPage(staff, 0))
        assertEquals(emptyList<ManagedStaff>(), StaffManagementUiRules.itemsForPage(staff, Int.MAX_VALUE))
        assertEquals(0, StaffManagementUiRules.pageCount(-1))
    }
}
