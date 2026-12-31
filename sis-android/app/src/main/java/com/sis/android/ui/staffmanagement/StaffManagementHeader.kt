package com.sis.android.ui.staffmanagement

import androidx.compose.runtime.Composable
import com.sis.android.ui.components.layout.AppHeader
import com.sis.android.ui.theme.color.CrudColors

object StaffManagementColors {
    val Background = CrudColors.LightGreenBg
    val OliveDark = CrudColors.HeaderStart
    val OliveLight = CrudColors.HeaderEnd
    val Button = CrudColors.Primary
    val Border = CrudColors.BorderColor
    val MainText = CrudColors.TextPrimary
    val SecondaryText = CrudColors.TextSecondary
}

@Composable
fun StaffManagementHeader(
    title: String,
    subtitle: String,
    onMenuClick: () -> Unit
) {
    AppHeader(
        title = title,
        subtitle = subtitle,
        onMenu = onMenuClick
    )
}
