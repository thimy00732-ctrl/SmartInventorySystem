package com.sis.android.ui.transactions

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextAlign
import com.sis.android.data.model.TransactionDetail
import com.sis.android.data.model.TransactionDetailItem
import com.sis.android.ui.components.layout.AppHeader
import com.sis.android.ui.inventory.InventoryFormatters
import com.sis.android.ui.inventory.InventoryUserRole
import com.sis.android.ui.theme.Dimens
import com.sis.android.ui.theme.color.CrudColors
import com.sis.android.ui.theme.style.CrudStyles
import com.sis.android.ui.viewmodel.InventoryViewModel
import com.sis.android.ui.viewmodel.TransactionDetailUiState
import java.math.BigDecimal

@Composable
fun TransactionDetailScreen(
    transactionId: Long,
    viewModel: InventoryViewModel,
    userRole: InventoryUserRole,
    onBack: () -> Unit,
    onEditDraft: () -> Unit,
    onMenuClick: () -> Unit,
    onPrint: (Long) -> Unit
) {
    val state by viewModel.transactionDetailUiState.collectAsState()
    var showCancelDialog by remember(transactionId) { mutableStateOf(false) }
    var cancelReason by remember(transactionId) { mutableStateOf("") }
    var isActionLoading by remember(transactionId) { mutableStateOf(false) }
    var actionError by remember(transactionId) { mutableStateOf<String?>(null) }
    val canPrint = (state as? TransactionDetailUiState.Success)
        ?.detail
        ?.transactionType
        ?.let { it in setOf("IMPORT", "EXPORT", "STOCKTAKE") } == true
    LaunchedEffect(transactionId) {
        viewModel.loadTransactionDetail(transactionId)
    }

    Scaffold(
        containerColor = CrudColors.LightGreenBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            AppHeader(
                title = "Truy vết phiếu #$transactionId",
                subtitle = "Thông tin phiếu và chi tiết sản phẩm",
                onMenu = onMenuClick,
                actions = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Quay lại",
                            tint = Color.White
                        )
                    }
                    if (canPrint) {
                        IconButton(onClick = { onPrint(transactionId) }) {
                            Icon(Icons.Default.Print, contentDescription = "In phiếu", tint = Color.White)
                        }
                    }
                }
            )
            when (val current = state) {
                TransactionDetailUiState.Loading -> Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = CrudColors.Primary)
                        Spacer(Modifier.height(10.dp))
                        Text("Đang tải chi tiết phiếu...", color = CrudColors.TextSecondary)
                    }
                }
                is TransactionDetailUiState.Error -> Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Card(
                        modifier = Modifier.padding(horizontal = 24.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, CrudColors.BorderColor),
                        shape = CrudStyles.CardShape
                    ) {
                        Column(
                            Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "Không tải được chi tiết phiếu",
                                color = CrudColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            Text(current.message, color = CrudColors.DangerAction)
                            TextButton(onClick = { viewModel.loadTransactionDetail(transactionId) }) {
                                Text("Thử lại", color = CrudColors.Primary)
                            }
                        }
                    }
                }
                is TransactionDetailUiState.Success -> Column(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(1f)) {
                        TransactionDetailContent(current.detail)
                    }
                    TransactionActionButtons(
                        detail = current.detail,
                        viewModel = viewModel,
                        userRole = userRole,
                        onActionCompleted = { viewModel.loadTransactionDetail(transactionId) },
                        onEditDraft = onEditDraft
                    )
                    if (current.detail.transactionType == "EXPORT" &&
                        current.detail.status in setOf("DRAFT", "PENDING")
                    ) {
                        OutlinedButton(
                            onClick = {
                                actionError = null
                                showCancelDialog = true
                            },
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text("Hủy phiếu xuất")
                        }
                    }
                    actionError?.let { error ->
                        Text(
                            text = error,
                            color = CrudColors.DangerAction,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                    }
                    if (showCancelDialog) {
                        AlertDialog(
                            onDismissRequest = {
                                if (!isActionLoading) showCancelDialog = false
                            },
                            title = { Text("Hủy phiếu xuất kho") },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = cancelReason,
                                        onValueChange = { cancelReason = it },
                                        label = { Text("Lý do hủy *") },
                                        modifier = Modifier.fillMaxWidth(),
                                        enabled = !isActionLoading
                                    )
                                    actionError?.let { Text(it, color = CrudColors.DangerAction) }
                                }
                            },
                            confirmButton = {
                                TextButton(
                                    enabled = cancelReason.isNotBlank() && !isActionLoading,
                                    onClick = {
                                        isActionLoading = true
                                        actionError = null
                                        viewModel.cancelExportTransaction(
                                            current.detail.transactionId,
                                            cancelReason,
                                            onSuccess = {
                                                isActionLoading = false
                                                showCancelDialog = false
                                                cancelReason = ""
                                                viewModel.loadTransactionDetail(transactionId)
                                            },
                                            onError = {
                                                isActionLoading = false
                                                actionError = it
                                            }
                                        )
                                    }
                                ) {
                                    Text("Xác nhận hủy", color = CrudColors.DangerAction)
                                }
                            },
                            dismissButton = {
                                TextButton(
                                    enabled = !isActionLoading,
                                    onClick = { showCancelDialog = false }
                                ) { Text("Đóng") }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TransactionDetailContent(detail: TransactionDetail) {
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = Dimens.ScreenPadding, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            TransactionHeaderCard(detail)
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "Chi tiết sản phẩm",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = CrudColors.TextPrimary
                )
                Surface(
                    color = CrudColors.OkBg,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        "${detail.details.size} dòng",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        color = CrudColors.OkText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        if (detail.details.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, CrudColors.BorderColor),
                    shape = CrudStyles.CardShape
                ) {
                    Text(
                        "Phiếu chưa có dòng sản phẩm.",
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        color = CrudColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        items(detail.details, key = { it.detailId }) { item ->
            TransactionDetailItemCard(
                item = item,
                transactionType = detail.transactionType,
                status = detail.status,
                completedAt = detail.completedAt
            )
        }
    }
}

@Composable
private fun TransactionHeaderCard(detail: TransactionDetail) {
    val headerFields = buildList {
        add("Kho" to detail.warehouseName)
        detail.targetWarehouseName?.let { add("Kho đích" to it) }
        detail.supplierName?.let { add("Nhà cung cấp" to it) }
        detail.createdByName?.let { add("Người lập" to it) }
        detail.approvedByName?.let { add("Người duyệt" to it) }
    }
    val timestampFields = buildList {
        add("Tạo lúc" to InventoryFormatters.formatDateTime(detail.createdAt))
        detail.submittedAt?.let { add("Gửi duyệt" to InventoryFormatters.formatDateTime(it)) }
        detail.approvedAt?.let { add("Duyệt lúc" to InventoryFormatters.formatDateTime(it)) }
        detail.completedAt?.let { add("Hoàn tất" to InventoryFormatters.formatDateTime(it)) }
        detail.cancelledAt?.let { add("Đã hủy" to InventoryFormatters.formatDateTime(it)) }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = CrudColors.CardBg),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.dp, CrudColors.BorderColor),
        shape = CrudStyles.CardShape
    ) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "${detail.transactionType.toVietnameseType()} " +
                            (detail.transactionSubtype?.toVietnameseSubtype()?.let { "· $it" } ?: ""),
                        fontWeight = FontWeight.Bold,
                        color = CrudColors.Primary,
                        fontSize = 19.sp
                    )
                    Text(
                        "Phiếu #${detail.transactionId}",
                        color = CrudColors.TextSecondary,
                        fontSize = 13.sp
                    )
                }
                TransactionStatusBadge(detail.status)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TransactionMetric(
                    label = "Số dòng",
                    value = detail.summary.totalLines.toString(),
                    modifier = Modifier.weight(1f)
                )
                TransactionMetric(
                    label = "Tổng số lượng",
                    value = formatTransactionQuantity(detail.summary.totalQuantity),
                    modifier = Modifier.weight(1f)
                )
                TransactionMetric(
                    label = "Tổng giá trị",
                    value = detail.summary.totalValue?.let(InventoryFormatters::formatCurrency) ?: "—",
                    modifier = Modifier.weight(1.2f)
                )
            }

            HorizontalDivider(color = CrudColors.BorderColor)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                timestampFields.chunked(2).forEach { rowFields ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowFields.forEach { (label, value) ->
                            TransactionInfoTile(label, value, Modifier.weight(1f))
                        }
                        if (rowFields.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                headerFields.chunked(2).forEach { rowFields ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowFields.forEach { (label, value) ->
                            TransactionInfoTile(label, value, Modifier.weight(1f))
                        }
                        if (rowFields.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }

            detail.note?.takeIf(String::isNotBlank)?.let {
                TransactionNote(label = "Ghi chú", value = it, color = CrudColors.SurfaceBackground)
            }
            detail.rejectionReason?.takeIf(String::isNotBlank)?.let {
                TransactionNote(label = "Lý do từ chối", value = it, color = CrudColors.WarnBg)
            }
        }
    }
}

@Composable
private fun TransactionDetailItemCard(
    item: TransactionDetailItem,
    transactionType: String,
    status: String,
    completedAt: String?
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CrudColors.CardBg),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.dp, CrudColors.BorderColor),
        shape = CrudStyles.CardShape
    ) {
        Column(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        item.productName,
                        fontWeight = FontWeight.Bold,
                        color = CrudColors.TextPrimary,
                        fontSize = 16.sp
                    )
                    Text(
                        "${item.sku} · ${item.unit}",
                        color = CrudColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
                item.quantity?.let {
                    Surface(color = CrudColors.OkBg, shape = RoundedCornerShape(10.dp)) {
                        Text(
                            "${formatTransactionQuantity(it)} ${item.unit}",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            color = CrudColors.OkText,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }

            HorizontalDivider(color = CrudColors.BorderColor)

            val itemFields = buildList {
                item.batchCode?.takeIf(String::isNotBlank)?.let { add("Mã lô" to it) }
                item.manufactureDate?.let {
                    add("Ngày sản xuất" to InventoryFormatters.formatDate(it))
                }
                item.expiryDate?.let { add("Hạn sử dụng" to InventoryFormatters.formatDate(it)) }
                if (transactionType == "EXPORT" && status == "COMPLETED") {
                    completedAt?.let {
                        add("Ngày xuất lô" to InventoryFormatters.formatDateTime(it))
                    }
                }
                item.unitPrice?.let { add("Đơn giá" to InventoryFormatters.formatCurrency(it)) }
                item.lineValue?.let { add("Thành tiền" to InventoryFormatters.formatCurrency(it)) }
                item.systemQuantity?.let {
                    add("Tồn hệ thống" to "${formatTransactionQuantity(it)} ${item.unit}")
                }
                item.actualQuantity?.let {
                    add("Tồn thực tế" to "${formatTransactionQuantity(it)} ${item.unit}")
                }
                item.differenceQuantity?.let {
                    add("Chênh lệch" to "${formatTransactionQuantity(it)} ${item.unit}")
                }
            }
            itemFields.chunked(2).forEach { rowFields ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowFields.forEach { (label, value) ->
                        TransactionInfoTile(label, value, Modifier.weight(1f))
                    }
                    if (rowFields.size == 1) Spacer(Modifier.weight(1f))
                }
            }

            item.note?.takeIf(String::isNotBlank)?.let {
                TransactionNote(label = "Ghi chú", value = it, color = CrudColors.SurfaceBackground)
            }
        }
    }
}

@Composable
private fun TransactionMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = CrudColors.LightGreenBg,
        shape = CrudStyles.ItemCardShape
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                value,
                color = CrudColors.Primary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
            Text(
                label,
                color = CrudColors.TextSecondary,
                fontSize = 10.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun TransactionInfoTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = CrudColors.SurfaceBackground,
        shape = CrudStyles.ItemCardShape
    ) {
        Column(
            Modifier.fillMaxWidth().padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(label, color = CrudColors.TextSecondary, fontSize = 11.sp)
            Text(
                value,
                color = CrudColors.TextPrimary,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun TransactionNote(label: String, value: String, color: Color) {
    Surface(color = color, shape = CrudStyles.ItemCardShape) {
        Column(
            Modifier.fillMaxWidth().padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(label, color = CrudColors.TextSecondary, fontSize = 11.sp)
            Text(value, color = CrudColors.TextPrimary, fontSize = 13.sp)
        }
    }
}

@Composable
private fun TransactionStatusBadge(status: String) {
    val (foreground, background) = when (status) {
        "COMPLETED" -> CrudColors.OkText to CrudColors.OkBg
        "REJECTED", "CANCELLED" ->
            CrudColors.DangerAction to CrudColors.DangerAction.copy(alpha = 0.1f)
        "PENDING" -> CrudColors.WarnText to CrudColors.WarnBg
        "APPROVED" -> CrudColors.Primary to CrudColors.Primary.copy(alpha = 0.1f)
        else -> CrudColors.TextSecondary to CrudColors.SurfaceBackground
    }
    Surface(color = background, shape = RoundedCornerShape(50)) {
        Text(
            status.toVietnameseStatus(),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            color = foreground,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}


private fun formatTransactionQuantity(value: BigDecimal): String =
    value.stripTrailingZeros().toPlainString()

private fun String.toVietnameseType(): String = when (this) {
    "IMPORT" -> "Nhập kho"
    "EXPORT" -> "Xuất kho"
    "TRANSFER" -> "Chuyển kho"
    "STOCKTAKE" -> "Kiểm kê"
    "ADJUSTMENT" -> "Điều chỉnh"
    else -> this
}

private fun String.toVietnameseSubtype(): String = when (this) {
    "PURCHASE" -> "Mua hàng"
    "SALE" -> "Bán hàng"
    "DISPOSAL" -> "Thanh lý"
    "INTERNAL" -> "Nội bộ"
    "COUNT" -> "Kiểm đếm"
    "SURPLUS" -> "Thừa"
    "SHORTAGE" -> "Thiếu"
    "DAMAGE" -> "Hư hỏng"
    "OTHER" -> "Khác"
    else -> this
}

private fun String.toVietnameseStatus(): String = when (this) {
    "DRAFT" -> "Nháp"
    "PENDING" -> "Chờ duyệt"
    "APPROVED" -> "Đã duyệt"
    "COMPLETED" -> "Hoàn tất"
    "REJECTED" -> "Từ chối"
    "CANCELLED" -> "Đã hủy"
    else -> this
}

@Composable
private fun TransactionActionButtons(
    detail: TransactionDetail,
    viewModel: InventoryViewModel,
    userRole: InventoryUserRole,
    onActionCompleted: () -> Unit,
    onEditDraft: () -> Unit
) {
    var showRejectDialog by remember { mutableStateOf(false) }
    var rejectReason by remember { mutableStateOf("") }
    var showCancelDialog by remember { mutableStateOf(false) }
    var cancelReason by remember { mutableStateOf("") }
    var actionError by remember { mutableStateOf<String?>(null) }
    var isActionLoading by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        actionError?.let {
            Surface(color = Color(0xFFFFEBEE), shape = RoundedCornerShape(8.dp)) {
                Text(it, color = CrudColors.DangerAction, modifier = Modifier.padding(8.dp), fontSize = 12.sp)
            }
        }

        if (detail.status == "DRAFT" && detail.transactionType in setOf("IMPORT", "EXPORT")) {
            OutlinedButton(onClick = onEditDraft, modifier = Modifier.fillMaxWidth()) {
                Text("Sửa phiếu nháp")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (detail.status) {
                "DRAFT" -> {
                    Button(
                        onClick = {
                            isActionLoading = true
                            if (detail.transactionType == "EXPORT") {
                                viewModel.submitExportTransaction(
                                    detail.transactionId,
                                    onSuccess = {
                                        isActionLoading = false
                                        onActionCompleted()
                                    },
                                    onError = {
                                        isActionLoading = false
                                        actionError = it
                                    }
                                )
                            } else {
                                viewModel.submitTransaction(
                                    transactionId = detail.transactionId,
                                    onSuccess = {
                                        isActionLoading = false
                                        onActionCompleted()
                                    },
                                    onError = {
                                        isActionLoading = false
                                        actionError = it
                                    }
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CrudColors.Primary),
                        enabled = !isActionLoading
                    ) {
                        Text("Gửi duyệt")
                    }
                }
                "PENDING" -> if (userRole == InventoryUserRole.ADMIN) {
                    Button(
                        onClick = {
                            isActionLoading = true
                            if (detail.transactionType == "EXPORT") {
                                viewModel.approveExportTransaction(
                                    detail.transactionId,
                                    onSuccess = {
                                        isActionLoading = false
                                        onActionCompleted()
                                    },
                                    onError = {
                                        isActionLoading = false
                                        actionError = it
                                    }
                                )
                            } else {
                                viewModel.approveTransaction(
                                    transactionId = detail.transactionId,
                                    onSuccess = {
                                        isActionLoading = false
                                        onActionCompleted()
                                    },
                                    onError = {
                                        isActionLoading = false
                                        actionError = it
                                    }
                                )
                            }
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CrudColors.OkText),
                        enabled = !isActionLoading
                    ) {
                        Text("Phê duyệt")
                    }
                    Button(
                        onClick = { showRejectDialog = true },
                        modifier = Modifier.weight(1f).height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CrudColors.DangerAction),
                        enabled = !isActionLoading
                    ) {
                        Text("Từ chối")
                    }
                } else {
                    Text(
                        "Phiếu đang chờ ADMIN phê duyệt.",
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        color = CrudColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
                "APPROVED" -> {
                    Button(
                        onClick = {
                            isActionLoading = true
                            if (detail.transactionType == "EXPORT") {
                                viewModel.completeExportTransaction(
                                    detail.transactionId,
                                    onSuccess = {
                                        isActionLoading = false
                                        onActionCompleted()
                                    },
                                    onError = {
                                        isActionLoading = false
                                        actionError = it
                                    }
                                )
                            } else {
                                viewModel.confirmTransaction(
                                    transactionId = detail.transactionId,
                                    onSuccess = {
                                        isActionLoading = false
                                        onActionCompleted()
                                    },
                                    onError = {
                                        isActionLoading = false
                                        actionError = it
                                    }
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CrudColors.Primary),
                        enabled = !isActionLoading
                    ) {
                        Text(if (detail.transactionType == "EXPORT") "Hoàn tất xuất kho" else "Xác nhận nhập kho")
                    }
                }
                else -> {
                    // Completed, Rejected, Cancelled -> no actions needed
                }
            }
        }
    }

    if (showRejectDialog) {
        AlertDialog(
            onDismissRequest = { showRejectDialog = false },
            title = { Text("Từ chối phiếu nhập") },
            text = {
                OutlinedTextField(
                    value = rejectReason,
                    onValueChange = { rejectReason = it },
                    label = { Text("Lý do từ chối *") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (rejectReason.isBlank()) return@TextButton
                        isActionLoading = true
                        showRejectDialog = false
                        if (detail.transactionType == "EXPORT") {
                            viewModel.rejectExportTransaction(
                                detail.transactionId,
                                rejectReason,
                                onSuccess = {
                                    isActionLoading = false
                                    onActionCompleted()
                                },
                                onError = {
                                    isActionLoading = false
                                    actionError = it
                                }
                            )
                        } else {
                            viewModel.rejectTransaction(
                                transactionId = detail.transactionId,
                                reason = rejectReason,
                                onSuccess = {
                                    isActionLoading = false
                                    onActionCompleted()
                                },
                                onError = {
                                    isActionLoading = false
                                    actionError = it
                                }
                            )
                        }
                    }
                ) {
                    Text("Xác nhận từ chối", color = CrudColors.DangerAction)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRejectDialog = false }) {
                    Text("Hủy")
                }
            }
        )
    }
}