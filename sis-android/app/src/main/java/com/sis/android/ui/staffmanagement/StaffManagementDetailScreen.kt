
package com.sis.android.ui.staffmanagement

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sis.android.data.model.ManagedStaff
import com.sis.android.ui.components.display.AppCard
import com.sis.android.ui.components.display.StatusBadge
import com.sis.android.ui.theme.color.CrudColors
import com.sis.android.ui.theme.style.CrudStyles

@Composable
fun StaffManagementDetailScreen(
    staff: ManagedStaff,
    isAdmin: Boolean,
    onMenuClick: () -> Unit,
    onEdit: () -> Unit,
    onToggleActive: () -> Unit
) {
    Scaffold(
        containerColor = StaffManagementColors.Background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(StaffManagementColors.Background)
        ) {

            StaffManagementHeader(
                title = "Chi tiết nhân viên",
                subtitle = "Thông tin và trạng thái tài khoản",
                onMenuClick = onMenuClick
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp)
                    .padding(top = 22.dp, bottom = 18.dp)
            ) {

                AppCard(title = "Thông tin chung") {
                    Column(
                        modifier = Modifier.fillMaxWidth()
                    ) {

                        // Avatar và tên nhân viên
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(58.dp)
                                    .background(CrudColors.AvatarBg, CrudStyles.ItemCardShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = staff.fullName
                                        .split(" ")
                                        .takeLast(2)
                                        .mapNotNull {
                                            it.firstOrNull()?.uppercase()
                                        }
                                        .joinToString(""),
                                    color = CrudColors.AvatarText,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Spacer(Modifier.width(14.dp))

                            Column {
                                Text(
                                    text = staff.fullName,
                                    color = CrudColors.TextPrimary,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold
                                )

                                Spacer(Modifier.height(4.dp))

                                Text(
                                    text = staff.email,
                                    color = CrudColors.TextSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1
                                )
                            }
                        }

                        Spacer(Modifier.height(20.dp))

                        HorizontalDivider(
                            color = CrudColors.BorderColor
                        )

                        Spacer(Modifier.height(10.dp))

                        DetailInformationRow(
                            label = "Họ và tên",
                            value = staff.fullName
                        )

                        DetailInformationRow(
                            label = "Email",
                            value = staff.email
                        )

                        DetailInformationRow(
                            label = "Số điện thoại",
                            value = staff.phone.ifBlank { "—" }
                        )

                        DetailInformationRow(
                            label = "Vai trò",
                            value = when (staff.role) {
                                "ADMIN" -> "Quản trị viên"
                                "WAREHOUSE_STAFF" -> "Nhân viên kho"
                                else -> staff.role
                            }
                        )

                        staff.createdAt?.let {
                            DetailInformationRow(
                                label = "Ngày tạo",
                                value = it.take(10)  // chỉ lấy phần ngày yyyy-MM-dd
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Trạng thái", color = CrudColors.TextSecondary, fontSize = 13.sp)
                            StatusBadge(
                                text = if (staff.isActive) "Đang hoạt động" else "Đã khóa",
                                ok = staff.isActive
                            )
                        }
                    }
                }

                if (isAdmin) {
                    Spacer(Modifier.weight(1f))

                    Button(
                        onClick = onEdit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                        shape = CrudStyles.ButtonShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CrudColors.Primary,
                            contentColor = Color.White
                        )
                    ) {
                        Text(
                            text = "Chỉnh sửa thông tin",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = onToggleActive,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                        shape = CrudStyles.ButtonShape,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = CrudColors.Primary
                        ),
                        border = BorderStroke(
                            1.dp,
                            CrudColors.Primary
                        )
                    ) {
                        Text(
                            text = if (staff.isActive) {
                                "Khóa tài khoản"
                            } else {
                                "Mở khóa tài khoản"
                            },
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailInformationRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            color = CrudColors.TextSecondary,
            fontSize = 13.sp
        )

        Text(
            text = value,
            modifier = Modifier.weight(1.5f),
            color = CrudColors.TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
            maxLines = 2,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
        )
    }

    HorizontalDivider(
        color = CrudColors.BorderColor
    )
}
