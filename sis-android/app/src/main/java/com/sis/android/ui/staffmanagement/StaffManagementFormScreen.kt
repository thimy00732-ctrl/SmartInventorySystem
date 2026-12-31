package com.sis.android.ui.staffmanagement

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sis.android.data.model.ManagedStaff
import com.sis.android.ui.components.display.AppCard
import com.sis.android.ui.components.form.AppDropdown
import com.sis.android.ui.components.form.AppTextField
import com.sis.android.ui.theme.color.CrudColors
import com.sis.android.ui.theme.style.CrudStyles

@Composable
fun StaffManagementFormScreen(
    staff: ManagedStaff? = null,
    isLoading: Boolean = false,
    onMenuClick: () -> Unit,
    onSave: (fullName: String, email: String, phone: String, password: String, role: String) -> Unit
) {
    val isEditMode = staff != null

    var fullName by remember(staff?.id) { mutableStateOf(staff?.fullName ?: "") }
    var email by remember(staff?.id) { mutableStateOf(staff?.email ?: "") }
    var phone by remember(staff?.id) { mutableStateOf(staff?.phone ?: "") }
    var password by remember(staff?.id) { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var role by remember(staff?.id) { mutableStateOf(staff?.role ?: "WAREHOUSE_STAFF") }
    var errorMessage by remember { mutableStateOf("") }

    val roleOptions = listOf(
        "WAREHOUSE_STAFF" to "Nhân viên kho",
        "ADMIN" to "Quản trị viên"
    )

    Scaffold(
        containerColor = CrudColors.LightGreenBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            StaffManagementHeader(
                title = if (isEditMode) "Chỉnh sửa nhân viên" else "Thêm nhân viên",
                subtitle = "Nhập đầy đủ thông tin tài khoản nhân viên",
                onMenuClick = onMenuClick
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (errorMessage.isNotEmpty()) {
                    Surface(
                        color = CrudColors.StatusInactiveBg,
                        shape = CrudStyles.ItemCardShape,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMessage,
                            color = CrudColors.DangerAction,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                AppCard(title = "Thông tin cá nhân") {
                    AppTextField(
                        value = fullName,
                        onValueChange = { fullName = it; errorMessage = "" },
                        label = "Họ và tên *"
                    )
                    AppTextField(
                        value = email,
                        onValueChange = { email = it; errorMessage = "" },
                        label = "Email *",
                        keyboardType = KeyboardType.Email
                    )
                    AppTextField(
                        value = phone,
                        onValueChange = { phone = it; errorMessage = "" },
                        label = "Số điện thoại *",
                        keyboardType = KeyboardType.Phone
                    )
                }

                AppCard(title = "Tài khoản và phân quyền") {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; errorMessage = "" },
                        modifier = Modifier.fillMaxWidth(),
                        label = {
                            Text(
                                if (isEditMode) "Mật khẩu mới (để trống nếu không đổi)"
                                else "Mật khẩu *"
                            )
                        },
                        placeholder = {
                            Text("Tối thiểu 8 ký tự, gồm chữ hoa, số", fontSize = 12.sp)
                        },
                        singleLine = true,
                        trailingIcon = {
                            Text(
                                text = if (showPassword) "Ẩn" else "Hiện",
                                color = CrudColors.Primary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clickable { showPassword = !showPassword }
                                    .padding(horizontal = 12.dp)
                            )
                        },
                        visualTransformation = if (showPassword) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = KeyboardType.Password
                        ),
                        shape = CrudStyles.InputShape,
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedContainerColor = CrudColors.SurfaceBackground,
                            focusedContainerColor = Color.White,
                            unfocusedBorderColor = CrudColors.BorderColor,
                            focusedBorderColor = CrudColors.Primary,
                            focusedLabelColor = CrudColors.Primary,
                            cursorColor = CrudColors.Primary,
                            unfocusedLabelColor = CrudColors.TextSecondary
                        )
                    )

                    AppDropdown(
                        label = "Vai trò *",
                        options = roleOptions,
                        selected = roleOptions.firstOrNull { it.first == role },
                        optionLabel = { it.second },
                        onSelected = { role = it.first }
                    )
                }

                Button(
                    onClick = {
                        when {
                            fullName.isBlank() -> errorMessage = "Vui lòng nhập họ và tên."
                            email.isBlank() -> errorMessage = "Vui lòng nhập email."
                            !android.util.Patterns.EMAIL_ADDRESS
                                .matcher(email.trim()).matches() ->
                                errorMessage = "Địa chỉ email không hợp lệ."
                            phone.isBlank() -> errorMessage = "Vui lòng nhập số điện thoại."
                            !isEditMode && password.isBlank() ->
                                errorMessage = "Vui lòng nhập mật khẩu."
                            else -> onSave(
                                fullName.trim(),
                                email.trim(),
                                phone.trim(),
                                password,
                                role
                            )
                        }
                    },
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = CrudStyles.ButtonShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CrudColors.Primary,
                        contentColor = Color.White,
                        disabledContainerColor = CrudColors.Primary.copy(alpha = 0.6f),
                        disabledContentColor = Color.White
                    )
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            text = if (isEditMode) "Lưu thay đổi" else "Tạo tài khoản nhân viên",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
