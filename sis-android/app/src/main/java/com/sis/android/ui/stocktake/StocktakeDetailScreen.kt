package com.sis.android.ui.stocktake

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sis.android.data.model.Stocktake
import com.sis.android.data.model.StocktakeCandidate
import com.sis.android.data.model.StocktakeItem
import com.sis.android.ui.components.display.AppCard
import com.sis.android.ui.components.feedback.ConfirmDialog
import com.sis.android.ui.components.layout.AppHeader
import com.sis.android.ui.theme.Dimens
import com.sis.android.ui.theme.color.CrudColors
import com.sis.android.ui.theme.style.CrudStyles
import com.sis.android.ui.viewmodel.StocktakeDetailUiState
import com.sis.android.ui.viewmodel.StocktakeViewModel

@Composable
fun StocktakeDetailScreen(
    stocktakeId: Long,
    currentUserId: Long,
    userRole: String,
    viewModel: StocktakeViewModel,
    onMenuClick: () -> Unit,
    onScan: () -> Unit,
    onPrint: (Long) -> Unit
) {
    val state by viewModel.detailState.collectAsStateWithLifecycle()
    val loadedStocktake = state.stocktake
    val loadError = state.errorMessage
    var pendingAction by remember { mutableStateOf<StocktakeConfirmAction?>(null) }
    var showCandidatePicker by remember { mutableStateOf(false) }
    var showRejectDialog by remember { mutableStateOf(false) }
    var rejectionReason by remember { mutableStateOf("") }

    LaunchedEffect(stocktakeId) {
        viewModel.loadStocktake(stocktakeId)
    }

    Scaffold(
        containerColor = CrudColors.LightGreenBg,
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            AppHeader(
                title = "Phiếu kiểm kê #$stocktakeId",
                subtitle = "Kiểm đếm và xử lý chênh lệch tồn kho",
                onMenu = onMenuClick,
                actions = {
                    if (state.stocktake != null) {
                        Surface(
                            color = Color.White.copy(alpha = 0.14f),
                            shape = CrudStyles.ItemCardShape
                        ) {
                            IconButton(onClick = { onPrint(stocktakeId) }) {
                                Icon(Icons.Default.Print, contentDescription = "In phiếu", tint = Color.White)
                            }
                        }
                    }
                }
            )

            when {
                state.isLoading -> LoadingDetail()
                loadError != null -> DetailError(
                    message = loadError,
                    onRetry = { viewModel.loadStocktake(stocktakeId) }
                )
                loadedStocktake != null -> StocktakeDetailContent(
                    stocktake = loadedStocktake,
                    state = state,
                    currentUserId = currentUserId,
                    userRole = userRole,
                    onLoadCandidates = {
                        viewModel.loadCandidates(stocktakeId)
                        showCandidatePicker = true
                    },
                    onScan = onScan,
                    onManualScan = { code -> viewModel.scanCode(stocktakeId, code) },
                    onRecordCount = { detailId, quantity ->
                        viewModel.recordCount(stocktakeId, detailId, quantity)
                    },
                    onSubmit = { pendingAction = StocktakeConfirmAction.SUBMIT },
                    onApprove = { pendingAction = StocktakeConfirmAction.APPROVE },
                    onReject = { showRejectDialog = true },
                    onApply = { pendingAction = StocktakeConfirmAction.APPLY }
                )
            }
        }
    }

    if (showCandidatePicker && state.stocktake != null) {
        CandidatePickerDialog(
            candidates = state.candidates,
            isLoading = state.isLoadingCandidates,
            error = state.candidateErrorMessage,
            onRetry = { viewModel.loadCandidates(stocktakeId) },
            onAdd = { candidate ->
                showCandidatePicker = false
                viewModel.addCandidate(stocktakeId, candidate)
            },
            onDismiss = { showCandidatePicker = false }
        )
    }

    state.pendingCandidates.takeIf { it.isNotEmpty() }?.let { candidates ->
        ScannedCandidateDialog(
            candidates = candidates,
            isLoading = state.isRunningAction,
            onSelect = { viewModel.addScannedCandidate(stocktakeId, it) },
            onDismiss = viewModel::dismissPendingCandidates
        )
    }

    pendingAction?.let { action ->
        val (title, message, confirmText) = when (action) {
            StocktakeConfirmAction.SUBMIT -> Triple(
                "Gửi duyệt phiếu",
                "Sau khi gửi, phiếu sẽ chuyển sang trạng thái chờ Admin duyệt.",
                "Gửi duyệt"
            )
            StocktakeConfirmAction.APPROVE -> Triple(
                "Duyệt phiếu kiểm kê",
                "Phiếu sẽ được duyệt trước khi cập nhật tồn kho.",
                "Duyệt"
            )
            StocktakeConfirmAction.APPLY -> Triple(
                "Áp dụng chênh lệch",
                "Tồn kho sẽ được cập nhật theo số lượng thực tế đã kiểm đếm.",
                "Áp dụng"
            )
        }
        ConfirmDialog(
            title = title,
            message = message,
            confirmText = confirmText,
            onConfirm = {
                when (action) {
                    StocktakeConfirmAction.SUBMIT -> viewModel.submit(stocktakeId)
                    StocktakeConfirmAction.APPROVE -> viewModel.approve(stocktakeId)
                    StocktakeConfirmAction.APPLY -> viewModel.apply(stocktakeId)
                }
                pendingAction = null
            },
            onDismiss = { pendingAction = null }
        )
    }

    if (showRejectDialog) {
        AlertDialog(
            onDismissRequest = { showRejectDialog = false },
            title = { Text("Từ chối phiếu kiểm kê") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Nhập lý do để nhân viên biết cần kiểm tra lại.")
                    OutlinedTextField(
                        value = rejectionReason,
                        onValueChange = { rejectionReason = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Lý do từ chối") },
                        minLines = 2,
                        isError = rejectionReason.isBlank()
                    )
                    if (rejectionReason.isBlank()) {
                        Text("Lý do không được để trống.", color = CrudColors.DangerAction, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = rejectionReason.isNotBlank() && !state.isRunningAction,
                    onClick = {
                        viewModel.reject(stocktakeId, rejectionReason.trim())
                        rejectionReason = ""
                        showRejectDialog = false
                    }
                ) { Text("Từ chối", color = CrudColors.DangerAction) }
            },
            dismissButton = {
                TextButton(onClick = { showRejectDialog = false }) { Text("Hủy") }
            }
        )
    }
}

@Composable
private fun StocktakeDetailContent(
    stocktake: Stocktake,
    state: StocktakeDetailUiState,
    currentUserId: Long,
    userRole: String,
    onLoadCandidates: () -> Unit,
    onScan: () -> Unit,
    onManualScan: (String) -> Unit,
    onRecordCount: (Long, Int) -> Unit,
    onSubmit: () -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onApply: () -> Unit
) {
    val canEdit = StocktakeUiRules.canEditDraft(
        stocktake.status,
        userRole,
        stocktake.createdById,
        currentUserId
    )
    val canReview = StocktakeUiRules.canReview(
        stocktake.status,
        userRole,
        stocktake.createdById,
        currentUserId
    )
    val canApply = StocktakeUiRules.canApply(stocktake.status, userRole)
    var scanCode by remember(stocktake.transactionId) { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = Dimens.ScreenPadding),
        contentPadding = PaddingValues(start = 0.dp, top = 12.dp, end = 0.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            AppCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stocktake.warehouseName, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    }
                    StocktakeStatusBadge(stocktake.status)
                }
                HorizontalDivider(color = CrudColors.BorderColor)
                StocktakeInformationRow("Người lập", stocktake.createdByName)
                StocktakeInformationRow("Tạo lúc", formatStocktakeDateTime(stocktake.createdAt))
                stocktake.submittedAt?.let {
                    StocktakeInformationRow("Gửi duyệt", formatStocktakeDateTime(it))
                }
                stocktake.approvedAt?.let {
                    StocktakeInformationRow("Duyệt lúc", formatStocktakeDateTime(it))
                }
                stocktake.approvedByName?.takeIf(String::isNotBlank)?.let {
                    StocktakeInformationRow("Người duyệt", it)
                }
                stocktake.completedAt?.let {
                    StocktakeInformationRow("Hoàn tất", formatStocktakeDateTime(it))
                }
                stocktake.note?.takeIf(String::isNotBlank)?.let {
                    StocktakeMessagePanel("Ghi chú", it)
                }
                stocktake.rejectionReason?.takeIf(String::isNotBlank)?.let {
                    StocktakeMessagePanel("Lý do từ chối", it, isError = true)
                }
            }
        }

        item {
            StocktakeSummaryCard(stocktake)
        }

        if (canEdit) {
            item {
                ScanControls(
                    code = scanCode,
                    onCodeChange = { scanCode = it },
                    isLoading = state.isRunningAction,
                    onScan = onScan,
                    onSubmitCode = {
                        onManualScan(scanCode.trim())
                        scanCode = ""
                    },
                    onOpenCandidates = onLoadCandidates
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Dòng kiểm kê", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text("${stocktake.details.size} dòng", color = CrudColors.TextSecondary, fontSize = 12.sp)
            }
        }

        if (stocktake.details.isEmpty()) {
            item {
                AppCard {
                    Text(
                        if (canEdit) "Chưa có sản phẩm. Quét mã hoặc thêm từ danh sách lô."
                        else "Phiếu chưa có dòng kiểm kê.",
                        color = CrudColors.TextSecondary
                    )
                }
            }
        } else {
            items(stocktake.details, key = { it.detailId }) { item ->
                StocktakeItemCard(
                    item = item,
                    canEdit = canEdit,
                    isSaving = state.isRunningAction,
                    onSaveCount = { quantity -> onRecordCount(item.detailId, quantity) }
                )
            }
        }

        state.actionErrorMessage?.let { message ->
            item { FeedbackCard(message = message, error = true) }
        }
        state.successMessage?.let { message ->
            item { FeedbackCard(message = message, error = false) }
        }

        if (canEdit || canReview || canApply) {
            item {
                WorkflowActions(
                    stocktake = stocktake,
                    canEdit = canEdit,
                    canReview = canReview,
                    canApply = canApply,
                    isLoading = state.isRunningAction,
                    onSubmit = onSubmit,
                    onApprove = onApprove,
                    onReject = onReject,
                    onApply = onApply
                )
            }
        }

        if (stocktake.adjustmentTransactionIds.isNotEmpty()) {
            item {
                AppCard(title = "Phiếu điều chỉnh phát sinh") {
                    stocktake.adjustmentTransactionIds.forEach { id ->
                        Text("Phiếu #$id", color = CrudColors.Primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun StocktakeInformationRow(label: String, value: String) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                label,
                color = CrudColors.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                value,
                color = CrudColors.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        HorizontalDivider(color = CrudColors.BorderColor)
    }
}

@Composable
private fun StocktakeMessagePanel(label: String, message: String, isError: Boolean = false) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = if (isError) CrudColors.DangerAction.copy(alpha = 0.07f) else CrudColors.LightGreenBg,
        shape = CrudStyles.ItemCardShape
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                label,
                color = if (isError) CrudColors.DangerAction else CrudColors.TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                message,
                color = if (isError) CrudColors.DangerAction else CrudColors.TextPrimary,
                fontSize = 13.sp
            )
        }
    }
}

@Composable
private fun StocktakeSummaryCard(stocktake: Stocktake) {
    val counted = stocktake.details.count { it.actualQuantity != null }
    val totalDifference = stocktake.details.sumOf { it.differenceQuantity ?: 0 }
    AppCard(title = "Tóm tắt kiểm kê") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile("Đã đếm", "$counted/${stocktake.details.size}", Modifier.weight(1f))
            MetricTile(
                "Chênh lệch",
                if (totalDifference > 0) "+$totalDifference" else totalDifference.toString(),
                Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = CrudColors.LightGreenBg),
        shape = CrudStyles.ItemCardShape
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, fontWeight = FontWeight.Bold, color = CrudColors.Primary, fontSize = 18.sp)
            Text(label, color = CrudColors.TextSecondary, fontSize = 11.sp)
        }
    }
}

@Composable
private fun ScanControls(
    code: String,
    onCodeChange: (String) -> Unit,
    isLoading: Boolean,
    onScan: () -> Unit,
    onSubmitCode: () -> Unit,
    onOpenCandidates: () -> Unit
) {
    AppCard(title = "Thêm sản phẩm kiểm kê") {
        OutlinedTextField(
            value = code,
            onValueChange = onCodeChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("SKU hoặc mã vạch") },
            singleLine = true,
            enabled = !isLoading
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                modifier = Modifier.weight(1f),
                enabled = code.isNotBlank() && !isLoading,
                onClick = onSubmitCode
            ) {
                if (isLoading) CircularProgressIndicator()
                else Text("Tra mã", color = Color.White)
            }
            OutlinedButton(
                modifier = Modifier.weight(1f),
                enabled = !isLoading,
                onClick = onScan
            ) {
                Icon(Icons.Default.QrCodeScanner, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Quét")
            }
        }
        TextButton(onClick = onOpenCandidates, enabled = !isLoading) {
            Icon(Icons.Default.Add, contentDescription = null)
            Text("Chọn từ danh sách lô")
        }
    }
}

@Composable
private fun StocktakeItemCard(
    item: StocktakeItem,
    canEdit: Boolean,
    isSaving: Boolean,
    onSaveCount: (Int) -> Unit
) {
    var actualQuantity by remember(item.detailId, item.actualQuantity) {
        mutableStateOf(item.actualQuantity?.toString().orEmpty())
    }
    var validationError by remember(item.detailId, item.actualQuantity) {
        mutableStateOf<String?>(null)
    }
    val difference = item.differenceQuantity
    val differenceColor = when {
        difference == null -> CrudColors.TextSecondary
        difference > 0 -> CrudColors.OkText
        difference < 0 -> CrudColors.DangerAction
        else -> CrudColors.Primary
    }
    val differenceBackground = when {
        difference == null -> CrudColors.SurfaceBackground
        difference > 0 -> CrudColors.OkBg
        difference < 0 -> CrudColors.DangerAction.copy(alpha = 0.1f)
        else -> CrudColors.Primary.copy(alpha = 0.1f)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, CrudColors.BorderColor),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                item.productName,
                fontWeight = FontWeight.Bold,
                color = CrudColors.TextPrimary,
                fontSize = 16.sp
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StocktakeMetadataChip("SKU", item.sku, Modifier.weight(1f))
                StocktakeMetadataChip("Lô", item.displayBatch, Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StocktakeMetric(
                    label = "Tồn hệ thống",
                    value = "${item.systemQuantity} ${item.unit}",
                    modifier = Modifier.weight(1f)
                )
                StocktakeMetric(
                    label = "Giữ chỗ",
                    value = "${item.reservedQuantity} ${item.unit}",
                    modifier = Modifier.weight(1f)
                )
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = differenceBackground,
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Chênh lệch", color = differenceColor, fontSize = 13.sp)
                    Text(
                        difference?.let { if (it > 0) "+$it ${item.unit}" else "$it ${item.unit}" }
                            ?: "Chưa đếm",
                        color = differenceColor,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            if (canEdit) {
                OutlinedTextField(
                    value = actualQuantity,
                    onValueChange = {
                        actualQuantity = it
                        validationError = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Số thực tế (${item.unit})") },
                    singleLine = true,
                    enabled = !isSaving,
                    isError = validationError != null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                validationError?.let {
                    Text(it, color = CrudColors.DangerAction, fontSize = 12.sp)
                }
                Button(
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    enabled = !isSaving,
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = CrudColors.Primary,
                        contentColor = Color.White
                    ),
                    onClick = {
                        val parsed = StocktakeUiRules.parseActualQuantity(actualQuantity)
                        if (parsed == null) {
                            validationError = "Nhập số nguyên không âm."
                        } else {
                            onSaveCount(parsed)
                            validationError = null
                        }
                    }
                ) {
                    Text("Lưu số đếm", color = Color.White)
                }
            } else {
                StocktakeMetric(
                    label = "Số thực tế",
                    value = item.actualQuantity?.let { "$it ${item.unit}" } ?: "Chưa nhập",
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item.expiryDate?.let {
                Text("Hạn dùng: ${formatStocktakeDate(it)}", color = CrudColors.TextSecondary, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun StocktakeMetadataChip(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = CrudColors.SurfaceBackground,
        shape = RoundedCornerShape(10.dp)
    ) {
        Text(
            "$label: $value",
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            color = CrudColors.TextSecondary,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StocktakeMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = CrudColors.SurfaceBackground,
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(label, color = CrudColors.TextSecondary, fontSize = 11.sp)
            Text(value, color = CrudColors.TextPrimary, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun WorkflowActions(
    stocktake: Stocktake,
    canEdit: Boolean,
    canReview: Boolean,
    canApply: Boolean,
    isLoading: Boolean,
    onSubmit: () -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onApply: () -> Unit
) {
    val primaryButtonColors = androidx.compose.material3.ButtonDefaults.buttonColors(
        containerColor = CrudColors.Primary,
        contentColor = Color.White,
        disabledContainerColor = CrudColors.Primary.copy(alpha = 0.6f),
        disabledContentColor = Color.White
    )

    AppCard(title = "Thao tác") {
        if (canEdit) {
            val allCounted = StocktakeUiRules.canSubmitCounts(stocktake.details)
            Button(
                modifier = Modifier.fillMaxWidth(),
                enabled = allCounted && !isLoading,
                shape = CrudStyles.ButtonShape,
                colors = primaryButtonColors,
                onClick = onSubmit
            ) {
                Text(
                    if (allCounted) "Gửi duyệt phiếu" else "Nhập số thực tế cho tất cả dòng",
                    color = Color.White
                )
            }
        }
        if (canReview) {
            Button(
                modifier = Modifier.fillMaxWidth(),
                enabled = !isLoading,
                shape = CrudStyles.ButtonShape,
                colors = primaryButtonColors,
                onClick = onApprove
            ) {
                Text("Duyệt phiếu", color = Color.White)
            }
            OutlinedButton(modifier = Modifier.fillMaxWidth(), enabled = !isLoading, onClick = onReject) {
                Text("Từ chối phiếu", color = CrudColors.DangerAction)
            }
        }
        if (canApply) {
            Button(
                modifier = Modifier.fillMaxWidth(),
                enabled = !isLoading,
                shape = CrudStyles.ButtonShape,
                colors = primaryButtonColors,
                onClick = onApply
            ) {
                Text("Áp dụng chênh lệch vào tồn kho", color = Color.White)
            }
        }
        if (isLoading) {
            CircularProgressIndicator(color = CrudColors.Primary)
        }
    }
}

@Composable
private fun CandidatePickerDialog(
    candidates: List<StocktakeCandidate>,
    isLoading: Boolean,
    error: String?,
    onRetry: () -> Unit,
    onAdd: (StocktakeCandidate) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Chọn sản phẩm và lô") },
        text = {
            when {
                isLoading -> CircularProgressIndicator(color = CrudColors.Primary)
                error != null -> Column {
                    Text(error, color = CrudColors.DangerAction)
                    TextButton(onClick = onRetry) { Text("Thử lại") }
                }
                candidates.isEmpty() -> Text("Không có lô tồn kho phù hợp.")
                else -> LazyColumn(
                    modifier = Modifier.height(360.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(candidates, key = { it.inventoryId }) { candidate ->
                        CandidateRow(candidate, onClick = { onAdd(candidate) })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Đóng") }
        }
    )
}

@Composable
private fun ScannedCandidateDialog(
    candidates: List<StocktakeCandidate>,
    isLoading: Boolean,
    onSelect: (StocktakeCandidate) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Chọn lô cần kiểm kê") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Mã này khớp nhiều lô. Hãy chọn đúng lô hàng.")
                candidates.forEach { candidate ->
                    CandidateRow(candidate, enabled = !isLoading) { onSelect(candidate) }
                }
                if (isLoading) CircularProgressIndicator(color = CrudColors.Primary)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, enabled = !isLoading) { Text("Hủy") }
        }
    )
}

@Composable
private fun CandidateRow(
    candidate: StocktakeCandidate,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = CrudColors.SurfaceBackground),
        shape = CrudStyles.ItemCardShape
    ) {
        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(candidate.productName, fontWeight = FontWeight.SemiBold)
            Text(
                "${candidate.sku} • ${candidate.displayBatch} • Tồn ${candidate.systemQuantity} ${candidate.unit}",
                color = CrudColors.TextSecondary,
                fontSize = 11.sp
            )
            candidate.expiryDate?.let {
                Text("Hạn dùng: ${formatStocktakeDate(it)}", color = CrudColors.TextSecondary, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun FeedbackCard(message: String, error: Boolean) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (error) CrudColors.DangerAction.copy(alpha = 0.08f) else CrudColors.OkBg
        ),
        shape = CrudStyles.ItemCardShape
    ) {
        Text(
            message,
            modifier = Modifier.padding(12.dp),
            color = if (error) CrudColors.DangerAction else CrudColors.OkText
        )
    }
}

@Composable
private fun LoadingDetail() {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator(color = CrudColors.Primary)
        Spacer(Modifier.height(10.dp))
        Text("Đang tải chi tiết phiếu...", color = CrudColors.TextSecondary)
    }
}

@Composable
private fun DetailError(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(message, color = CrudColors.DangerAction)
        TextButton(onClick = onRetry) { Text("Thử lại", color = CrudColors.Primary) }
    }
}

private enum class StocktakeConfirmAction {
    SUBMIT,
    APPROVE,
    APPLY
}

private fun formatStocktakeDate(value: String): String {
    return runCatching {
        java.time.LocalDate.parse(value.take(10))
            .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))
    }.getOrDefault(value)
}
