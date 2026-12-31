package com.sis.android.ui.profile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sis.android.data.remote.ProfileResponse
import com.sis.android.data.remote.RetrofitClient
import com.sis.android.ui.components.display.AppCard
import com.sis.android.ui.components.form.AppTextField
import com.sis.android.ui.components.layout.AppHeader
import com.sis.android.ui.theme.color.CrudColors
import com.sis.android.ui.theme.style.CrudStyles

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(onProfileUpdated: (ProfileResponse) -> Unit) {
    val profileViewModel: ProfileViewModel = viewModel(
        factory = ProfileViewModel.Factory(RetrofitClient.apiService)
    )
    val uiState by profileViewModel.uiState.collectAsStateWithLifecycle()
    val profile = uiState.profile
    val snackbarHostState = remember { SnackbarHostState() }
    var page by rememberSaveable { mutableStateOf("overview") }
    var fullName by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var oldPassword by rememberSaveable { mutableStateOf("") }
    var newPassword by rememberSaveable { mutableStateOf("") }
    var passwordConfirmation by rememberSaveable { mutableStateOf("") }

    BackHandler(enabled = page != "overview") { page = "overview" }
    LaunchedEffect(Unit) { profileViewModel.loadProfile() }
    LaunchedEffect(uiState.profile) {
        uiState.profile?.let {
            fullName = it.fullName.orEmpty()
            phone = it.phone.orEmpty()
            onProfileUpdated(it)
        }
    }
    LaunchedEffect(uiState.message, uiState.error) {
        val message = uiState.message
        if (message == "Đã cập nhật hồ sơ." || message?.startsWith("Đã đổi mật khẩu") == true) {
            page = "overview"
            if (message?.startsWith("Đã đổi mật khẩu") == true) {
                oldPassword = ""
                newPassword = ""
                passwordConfirmation = ""
            }
        }
        val notice = uiState.error ?: message
        if (!notice.isNullOrBlank()) {
            snackbarHostState.showSnackbar(notice)
            profileViewModel.clearNotices()
        }
    }

    Scaffold(
        containerColor = CrudColors.SurfaceBackground,
        topBar = {
            AppHeader(
                title = when (page) {
                    "edit" -> "Chỉnh sửa thông tin"
                    "password" -> "Đổi mật khẩu"
                    else -> "Hồ sơ cá nhân"
                },
                subtitle = when (page) {
                    "edit" -> "Cập nhật họ tên và số điện thoại"
                    "password" -> "Bảo vệ tài khoản của bạn"
                    else -> "Thông tin tài khoản và cá nhân"
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        if (uiState.isLoading && profile == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = CrudColors.Primary)
            }
        } else if (profile == null) {
            Column(
                Modifier.fillMaxSize().padding(padding).padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(uiState.error ?: "Không thể tải thông tin hồ sơ.", color = MaterialTheme.colorScheme.error)
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = profileViewModel::loadProfile) { Text("Thử lại") }
            }
        } else {
            Column(
                Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (page) {
                    "edit" -> EditProfileContent(
                        fullName, { fullName = it }, phone, { phone = it }, uiState.isSaving
                    ) { profileViewModel.saveProfile(fullName, phone) }
                    "password" -> ChangePasswordContent(
                        oldPassword, { oldPassword = it },
                        newPassword, { newPassword = it },
                        passwordConfirmation, { passwordConfirmation = it },
                        uiState.isSaving
                    ) {
                        profileViewModel.changePassword(oldPassword, newPassword, passwordConfirmation)
                    }
                    else -> ProfileOverview(profile, { page = "edit" }, { page = "password" })
                }
            }
        }
    }
}

@Composable
private fun ProfileOverview(
    profile: ProfileResponse,
    onEdit: () -> Unit,
    onChangePassword: () -> Unit
) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = CrudColors.CardBg),
        border = BorderStroke(1.dp, CrudColors.BorderColor)
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                profile.fullName?.ifBlank { null } ?: "Chưa cập nhật họ tên",
                style = MaterialTheme.typography.headlineSmall,
                color = CrudColors.TextPrimary,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(5.dp))
            Text(profile.email, style = MaterialTheme.typography.bodyMedium, color = CrudColors.TextSecondary)
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ProfileTag(roleLabel(profile.role), CrudColors.PrimaryContainer, CrudColors.Primary)
                val active = profile.status == "ACTIVE"
                ProfileTag(
                    statusLabel(profile.status),
                    if (active) CrudColors.OkBg else CrudColors.WarnBg,
                    if (active) CrudColors.OkText else CrudColors.WarnText
                )
            }
        }
    }

    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CrudColors.CardBg),
        border = BorderStroke(1.dp, CrudColors.BorderColor)
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp)) {
            Text("Thông tin cá nhân", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            ProfileInfoRow(Icons.Default.Person, "Họ và tên", profile.fullName ?: "Chưa cập nhật")
            HorizontalDivider(color = CrudColors.BorderColor)
            ProfileInfoRow(Icons.Default.Phone, "Số điện thoại", profile.phone?.ifBlank { null } ?: "Chưa cập nhật")
            HorizontalDivider(color = CrudColors.BorderColor)
            ProfileInfoRow(Icons.Default.Email, "Email", profile.email)
        }
    }

    Button(
        onClick = onEdit,
        Modifier.fillMaxWidth().height(54.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = CrudColors.Primary,
            contentColor = Color.White,
            disabledContainerColor = CrudColors.Primary.copy(alpha = 0.6f),
            disabledContentColor = Color.White
        )
    ) {
        Icon(Icons.Default.Edit, contentDescription = null, Modifier.size(19.dp))
        Spacer(Modifier.width(9.dp))
        Text("Chỉnh sửa thông tin cá nhân", fontWeight = FontWeight.SemiBold, color = Color.White)
    }
    OutlinedButton(
        onClick = onChangePassword,
        Modifier.fillMaxWidth().height(54.dp),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, CrudColors.BorderColor),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = CrudColors.Primary)
    ) {
        Icon(Icons.Default.Lock, contentDescription = null, Modifier.size(19.dp))
        Spacer(Modifier.width(9.dp))
        Text("Đổi mật khẩu", fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ProfileInfoRow(icon: ImageVector, label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Surface(Modifier.size(40.dp), shape = RoundedCornerShape(13.dp), color = CrudColors.PrimaryContainer) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = CrudColors.Primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = CrudColors.TextSecondary)
            Spacer(Modifier.height(2.dp))
            Text(value, style = MaterialTheme.typography.bodyLarge, color = CrudColors.TextPrimary, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun ProfileTag(text: String, background: Color, foreground: Color) {
    Surface(shape = RoundedCornerShape(50), color = background) {
        Text(text, Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelMedium, color = foreground, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun EditProfileContent(
    fullName: String,
    onFullNameChange: (String) -> Unit,
    phone: String,
    onPhoneChange: (String) -> Unit,
    isSaving: Boolean,
    onSave: () -> Unit
) {
    Text("Cập nhật họ tên và số điện thoại của bạn.",
        style = MaterialTheme.typography.bodyMedium, color = CrudColors.TextSecondary)
    AppCard(title = "Thông tin cá nhân") {
        AppTextField(fullName, onFullNameChange, "Họ và tên *")
        AppTextField(phone, onPhoneChange, "Số điện thoại")
        Text("Email: không thể thay đổi", style = MaterialTheme.typography.bodySmall, color = CrudColors.TextSecondary)
    }
    Button(onSave, Modifier.fillMaxWidth().height(54.dp), enabled = !isSaving,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = CrudColors.Primary,
            contentColor = Color.White,
            disabledContainerColor = CrudColors.Primary.copy(alpha = 0.6f),
            disabledContentColor = Color.White
        )) {
        if (isSaving) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
        else Text("Lưu thay đổi", fontWeight = FontWeight.SemiBold, color = Color.White)
    }
}

@Composable
private fun ChangePasswordContent(
    oldPassword: String,
    onOldPasswordChange: (String) -> Unit,
    newPassword: String,
    onNewPasswordChange: (String) -> Unit,
    confirmation: String,
    onConfirmationChange: (String) -> Unit,
    isSaving: Boolean,
    onSave: () -> Unit
) {
    Text("Để bảo vệ tài khoản, hãy nhập mật khẩu hiện tại trước khi đặt mật khẩu mới.",
        style = MaterialTheme.typography.bodyMedium, color = CrudColors.TextSecondary)
    AppCard(title = "Đổi mật khẩu") {
        ProfilePasswordField(oldPassword, onOldPasswordChange, "Mật khẩu hiện tại", Icons.Default.Lock)
        ProfilePasswordField(newPassword, onNewPasswordChange, "Mật khẩu mới", Icons.Default.Lock)
        ProfilePasswordField(confirmation, onConfirmationChange, "Nhập lại mật khẩu mới", Icons.Default.VerifiedUser)
    }
    Button(onSave, Modifier.fillMaxWidth().height(54.dp), enabled = !isSaving,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = CrudColors.Primary,
            contentColor = Color.White,
            disabledContainerColor = CrudColors.Primary.copy(alpha = 0.6f),
            disabledContentColor = Color.White
        )) {
        if (isSaving) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
        else Text("Cập nhật mật khẩu", fontWeight = FontWeight.SemiBold, color = Color.White)
    }

}

@Composable
private fun ProfilePasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        leadingIcon = { Icon(leadingIcon, contentDescription = null) },
        visualTransformation = PasswordVisualTransformation(),
        singleLine = true,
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
}

private fun roleLabel(role: String): String = when (role) {
    "ADMIN" -> "Quản trị viên"
    "WAREHOUSE_STAFF" -> "Nhân viên kho"
    else -> role
}

private fun statusLabel(status: String): String = when (status) {
    "ACTIVE" -> "Đang hoạt động"
    "INACTIVE" -> "Đã khóa"
    else -> status
}
