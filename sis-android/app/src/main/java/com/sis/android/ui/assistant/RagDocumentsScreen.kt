package com.sis.android.ui.assistant

import android.content.ContentResolver
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sis.android.data.model.RagDocument
import com.sis.android.data.model.RagDocumentDetail
import com.sis.android.data.remote.ApiService
import com.sis.android.ui.components.layout.AppHeader
import com.sis.android.ui.theme.color.CrudColors

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun RagDocumentsScreen(
    apiService: ApiService,
    contentResolver: ContentResolver,
    onBack: () -> Unit,
    refreshKey: Int = 0
) {
    val documentsViewModel: RagDocumentsViewModel = viewModel(
        factory = remember(apiService, contentResolver) {
            RagDocumentsViewModel.Factory(apiService, contentResolver)
        }
    )
    val uiState by documentsViewModel.uiState.collectAsStateWithLifecycle()
    var showUploadDialog by remember { mutableStateOf(false) }
    var uploadMetadata by remember { mutableStateOf<DocumentMetadata?>(null) }
    var pendingReplacement by remember { mutableStateOf<RagDocumentDetail?>(null) }
    var pendingDeletion by remember { mutableStateOf<RagDocument?>(null) }
    var pendingMetadataEdit by remember { mutableStateOf<RagDocument?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFilter by rememberSaveable { mutableStateOf("Tất cả") }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val replacement = pendingReplacement
            if (replacement != null) {
                documentsViewModel.replaceDocumentContent(uri, replacement)
            } else {
                uploadMetadata?.let {
                    documentsViewModel.uploadDocument(uri, it.title, it.category, it.allowedRoles)
                }
            }
        }
        pendingReplacement = null
        uploadMetadata = null
    }

    LaunchedEffect(Unit) {
        documentsViewModel.loadDocuments()
    }
    LaunchedEffect(refreshKey) {
        if (refreshKey > 0) documentsViewModel.loadDocuments()
    }

    val visibleDocuments = uiState.documents.filter { document ->
        val searchMatches = searchQuery.isBlank() ||
            document.title.contains(searchQuery, ignoreCase = true) ||
            document.fileName.contains(searchQuery, ignoreCase = true)
        val filterMatches = when (selectedFilter) {
            "Đang dùng" -> document.isActive == 1
            "Cần xử lý" -> document.processingStatus != "COMPLETED" ||
                !document.errorMessage.isNullOrBlank()
            else -> true
        }
        searchMatches && filterMatches
    }

    val activeCount = uiState.documents.count { it.isActive == 1 }
    val attentionCount = uiState.documents.count {
        it.processingStatus != "COMPLETED" || !it.errorMessage.isNullOrBlank()
    }

    Scaffold(
        containerColor = CrudColors.LightGreenBg,
        topBar = {
            AppHeader(
                title = "Kho tài liệu",
                subtitle = "Quản lý nguồn tri thức cho trợ lý AI",
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = documentsViewModel::loadDocuments,
                        enabled = !uiState.isLoading && !uiState.isBusy
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Tải lại danh sách", tint = Color.White)
                    }
                }
            )
        },
        floatingActionButton = {
            androidx.compose.material3.ExtendedFloatingActionButton(
                onClick = { if (!uiState.isBusy) showUploadDialog = true },
                expanded = true,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Tải tài liệu", color = Color.White) },
                containerColor = CrudColors.Primary,
                contentColor = Color.White,
                shape = RoundedCornerShape(18.dp)
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DocumentStatCard("Tổng tài liệu", uiState.documents.size, Icons.Default.FolderOpen, Modifier.weight(1f))
                DocumentStatCard("Đang sử dụng", activeCount, Icons.Default.CheckCircle, Modifier.weight(1f))
                DocumentStatCard("Cần xử lý", attentionCount, Icons.Default.ErrorOutline, Modifier.weight(1f))
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "Tài liệu đã tải lên (${visibleDocuments.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = CrudColors.TextPrimary
                    )
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text("Tìm theo tên tài liệu hoặc file") },
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = null)
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                            unfocusedContainerColor = Color.White,
                            focusedContainerColor = Color.White,
                            unfocusedBorderColor = CrudColors.BorderColor,
                            focusedBorderColor = CrudColors.Primary
                        )
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("Tất cả", "Đang dùng", "Cần xử lý").forEach { filter ->
                            FilterChip(
                                selected = selectedFilter == filter,
                                onClick = { selectedFilter = filter },
                                label = { Text(filter) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CrudColors.Primary,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                }
            }

            uiState.error?.let { InlineStatusMessage(it, isError = true) }
            uiState.message?.let { InlineStatusMessage(it, isError = false) }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    uiState.isLoading && uiState.documents.isEmpty() ->
                        CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.Center),
                            color = CrudColors.Primary
                        )
                    uiState.documents.isEmpty() ->
                        DocumentEmptyState(onUpload = { showUploadDialog = true })
                    visibleDocuments.isEmpty() ->
                        Text(
                            "Không tìm thấy tài liệu phù hợp với bộ lọc.",
                            modifier = Modifier.align(Alignment.Center),
                            color = CrudColors.TextSecondary
                        )
                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 88.dp)
                    ) {
                        items(visibleDocuments, key = { it.id }) { document ->
                            RagDocumentCard(
                                document = document,
                                enabled = !uiState.isBusy,
                                onDetails = { documentsViewModel.showDocument(document.id) },
                                onEdit = { pendingMetadataEdit = document },
                                onToggleActive = {
                                    documentsViewModel.setDocumentActive(document.id, document.isActive != 1)
                                },
                                onDelete = { pendingDeletion = document }
                            )
                        }
                    }
                }
                if (uiState.isBusy) {
                    Surface(
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp),
                        shape = CircleShape,
                        color = CrudColors.Primary,
                        contentColor = Color.White,
                        shadowElevation = 4.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Đang xử lý tài liệu...", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }

    if (showUploadDialog) {
        DocumentMetadataDialog(
            title = "",
            category = "GUIDE",
            allowedRoles = "ADMIN,WAREHOUSE_STAFF",
            dialogTitle = "Tải tài liệu PDF",
            confirmLabel = "Chọn PDF",
            onDismiss = { showUploadDialog = false },
            onSave = { title, category, roles ->
                uploadMetadata = DocumentMetadata(title, category, roles)
                showUploadDialog = false
                pdfPicker.launch(arrayOf("application/pdf"))
            }
        )
    }

    pendingMetadataEdit?.let { document ->
        DocumentMetadataDialog(
            title = document.title,
            category = document.category,
            allowedRoles = document.allowedRoles,
            dialogTitle = "Cập nhật metadata",
            confirmLabel = "Lưu thay đổi",
            onDismiss = { pendingMetadataEdit = null },
            onSave = { title, category, roles ->
                documentsViewModel.updateMetadata(document.id, title, category, roles)
                pendingMetadataEdit = null
            }
        )
    }

    uiState.selectedDocument?.let { document ->
        RagDocumentDetailDialog(
            document = document,
            enabled = !uiState.isBusy,
            onDismiss = documentsViewModel::closeDocumentDetails,
            onReplace = {
                pendingReplacement = document
                pdfPicker.launch(arrayOf("application/pdf"))
            }
        )
    }

    if (pendingDeletion != null) {
        AlertDialog(
            onDismissRequest = { pendingDeletion = null },
            title = { Text("Xóa vĩnh viễn tài liệu?") },
            text = {
                Text(
                    "Tài liệu “${pendingDeletion?.title}” và PDF gốc sẽ bị xóa. " +
                        "Thao tác này không thể hoàn tác."
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !uiState.isBusy,
                    onClick = {
                        pendingDeletion?.let {
                            documentsViewModel.deleteDocumentPermanently(it.id)
                        }
                        pendingDeletion = null
                    }
                ) {
                    Text("Xóa vĩnh viễn", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeletion = null }) {
                    Text("Hủy")
                }
            }
        )
    }
}

@Composable
private fun DocumentStatCard(
    label: String,
    count: Int,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = CrudColors.Primary, modifier = Modifier.size(20.dp))
            Text(
                count.toString(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = CrudColors.TextPrimary
            )
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = CrudColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun InlineStatusMessage(message: String, isError: Boolean) {
    val foreground = if (isError) CrudColors.DangerAction else CrudColors.OkText
    val background = if (isError) CrudColors.WarnBg else CrudColors.OkBg
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = background,
        contentColor = foreground
    ) {
        Text(message, modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp))
    }
}

@Composable
private fun DocumentEmptyState(onUpload: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(shape = CircleShape, color = CrudColors.PrimaryContainer) {
            Icon(
                Icons.Default.FolderOpen,
                contentDescription = null,
                modifier = Modifier.padding(18.dp).size(34.dp),
                tint = CrudColors.Primary
            )
        }
        Text(
            "Chưa có tài liệu",
            modifier = Modifier.padding(top = 14.dp),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            "Tải PDF lên để trợ lý có thể tra cứu nội dung.",
            modifier = Modifier.padding(top = 4.dp),
            color = CrudColors.TextSecondary
        )
        Button(
            onClick = onUpload,
            modifier = Modifier.padding(top = 14.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Text("  Chọn tài liệu", color = Color.White)
        }
    }
}

@Composable
private fun RagDocumentCard(
    document: RagDocument,
    enabled: Boolean,
    onDetails: () -> Unit,
    onEdit: () -> Unit,
    onToggleActive: () -> Unit,
    onDelete: () -> Unit
) {
    val processingLabel = when (document.processingStatus.uppercase()) {
        "COMPLETED" -> "Đã lập chỉ mục"
        "FAILED" -> "Lỗi xử lý"
        "PROCESSING" -> "Đang xử lý"
        else -> "Đang chờ"
    }
    val processingColor = when (document.processingStatus.uppercase()) {
        "COMPLETED" -> CrudColors.OkText
        "FAILED" -> CrudColors.DangerAction
        else -> CrudColors.WarnText
    }
    val processingBackground = when (document.processingStatus.uppercase()) {
        "COMPLETED" -> CrudColors.OkBg
        "FAILED" -> Color(0xFFFFE6E6)
        else -> CrudColors.WarnBg
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Surface(
                    modifier = Modifier.size(42.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = CrudColors.PrimaryContainer
                ) {
                    Icon(
                        Icons.Default.Description,
                        contentDescription = null,
                        modifier = Modifier.padding(10.dp),
                        tint = CrudColors.Primary
                    )
                }
                Column(
                    modifier = Modifier.weight(1f).padding(start = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        document.title.ifBlank { document.fileName },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        document.fileName,
                        style = MaterialTheme.typography.bodySmall,
                        color = CrudColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(processingLabel, processingColor, processingBackground)
                StatusPill(
                    if (document.isActive == 1) "Đang sử dụng" else "Đã ngừng",
                    if (document.isActive == 1) CrudColors.Primary else CrudColors.TextSecondary,
                    if (document.isActive == 1) CrudColors.PrimaryContainer else Color(0xFFF0F1F4)
                )
                Text(
                    document.category,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    color = CrudColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                "Quyền truy cập: " + if (
                    document.allowedRoles?.contains("WAREHOUSE_STAFF", ignoreCase = true) == true
                ) {
                    "Quản trị và nhân viên kho"
                } else {
                    "Chỉ quản trị"
                },
                style = MaterialTheme.typography.labelSmall,
                color = CrudColors.TextSecondary
            )
            document.errorMessage?.takeIf(String::isNotBlank)?.let {
                Text(it, color = CrudColors.DangerAction, style = MaterialTheme.typography.bodySmall)
            }
            HorizontalDivider(color = CrudColors.BorderColor)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDetails, enabled = enabled) {
                    Text("Chi tiết")
                }
                TextButton(onClick = onEdit, enabled = enabled) {
                    Text("Sửa")
                }
                IconButton(onClick = onToggleActive, enabled = enabled) {
                    Icon(
                        if (document.isActive == 1) Icons.Default.PauseCircle else Icons.Default.PlayCircle,
                        contentDescription = if (document.isActive == 1) "Ngừng sử dụng" else "Kích hoạt",
                        tint = CrudColors.Primary
                    )
                }
                IconButton(onClick = onDelete, enabled = enabled) {
                    Icon(
                        Icons.Default.DeleteOutline,
                        contentDescription = "Xóa tài liệu",
                        tint = CrudColors.DangerAction
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusPill(label: String, foreground: Color, background: Color) {
    Surface(shape = CircleShape, color = background, contentColor = foreground) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun RagDocumentDetailDialog(
    document: RagDocumentDetail,
    enabled: Boolean,
    onDismiss: () -> Unit,
    onReplace: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(document.title) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("PDF: ${document.fileName}")
                Text("Kích thước: ${document.fileSize} byte")
                Text("Loại: ${document.category}")
                Text("Vai trò: ${document.allowedRoles ?: "Chưa cấu hình"}")
                Text("Người tải: ${document.uploadedBy}")
                Text("Trạng thái xử lý: ${document.processingStatus}")
                Text("Số đoạn: ${document.chunkCount}")
                Text("SHA-256: ${document.fileHash ?: "—"}")
                document.errorMessage?.takeIf(String::isNotBlank)?.let {
                    Text(it, color = MaterialTheme.colorScheme.error)
                }
                HorizontalDivider()
                document.chunks.forEach { chunk ->
                    Text(
                        "Đoạn ${chunk.chunkIndex + 1} · Trang ${chunk.pageNumber}",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Text(chunk.content, style = MaterialTheme.typography.bodySmall)
                    HorizontalDivider()
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onReplace, enabled = enabled) {
                Text("Thay PDF")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Đóng") }
        }
    )
}

private data class DocumentMetadata(
    val title: String,
    val category: String,
    val allowedRoles: String
)

@Composable
private fun DocumentMetadataDialog(
    title: String,
    category: String,
    allowedRoles: String?,
    dialogTitle: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onSave: (title: String, category: String, allowedRoles: String) -> Unit
) {
    var editedTitle by remember(title) { mutableStateOf(title) }
    var editedCategory by remember(category) { mutableStateOf(category) }
    var selectedAdmin by remember(allowedRoles) {
        mutableStateOf(allowedRoles?.contains("ADMIN", ignoreCase = true) == true)
    }
    var selectedStaff by remember(allowedRoles) {
        mutableStateOf(allowedRoles?.contains("WAREHOUSE_STAFF", ignoreCase = true) == true)
    }
    var categoryMenuExpanded by remember { mutableStateOf(false) }
    val categories = listOf("POLICY", "GUIDE", "FAQ", "OTHER")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CrudColors.PrimaryContainer
                ) {
                    Icon(
                        Icons.Default.Description,
                        contentDescription = null,
                        modifier = Modifier.padding(9.dp).size(22.dp),
                        tint = CrudColors.Primary
                    )
                }
                Text(
                    dialogTitle,
                    modifier = Modifier.padding(start = 10.dp),
                    style = MaterialTheme.typography.titleLarge
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CrudColors.LightGreenBg
                ) {
                    Text(
                        "Nhập thông tin tài liệu, sau đó chọn PDF. Nội dung sẽ được lập chỉ mục để trợ lý tra cứu.",
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = CrudColors.TextSecondary
                    )
                }
                OutlinedTextField(
                    value = editedTitle,
                    onValueChange = { editedTitle = it },
                    label = { Text("Tiêu đề") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    supportingText = {
                        Text("Để trống để dùng tên file PDF.")
                    },
                    shape = RoundedCornerShape(14.dp)
                )
                Box {
                    OutlinedButton(
                        onClick = { categoryMenuExpanded = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null)
                        Text("  $editedCategory")
                    }
                    DropdownMenu(
                        expanded = categoryMenuExpanded,
                        onDismissRequest = { categoryMenuExpanded = false }
                    ) {
                        categories.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option) },
                                onClick = {
                                    editedCategory = option
                                    categoryMenuExpanded = false
                                }
                            )
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        "Quyền truy cập",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Tài liệu chỉ xuất hiện với các vai trò được chọn.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CrudColors.TextSecondary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedAdmin,
                        onClick = { selectedAdmin = !selectedAdmin },
                        label = { Text("Quản trị") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CrudColors.Primary,
                            selectedLabelColor = Color.White
                        )
                    )
                    FilterChip(
                        selected = selectedStaff,
                        onClick = { selectedStaff = !selectedStaff },
                        label = { Text("Nhân viên kho") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CrudColors.Primary,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedAdmin || selectedStaff,
                onClick = {
                    val roles = buildList {
                        if (selectedAdmin) add("ADMIN")
                        if (selectedStaff) add("WAREHOUSE_STAFF")
                    }.joinToString(",")
                    onSave(editedTitle, editedCategory, roles)
                },
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(confirmLabel, color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Hủy") }
        }
    )
}
