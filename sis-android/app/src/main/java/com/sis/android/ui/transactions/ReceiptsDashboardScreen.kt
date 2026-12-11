package com.sis.android.ui.transactions

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sis.android.data.model.TransactionMovement
import com.sis.android.data.model.TransactionImportItem
import com.sis.android.ui.theme.Dimens
import com.sis.android.ui.theme.color.CrudColors
import com.sis.android.ui.theme.style.CrudStyles
import com.sis.android.ui.viewmodel.InventoryViewModel
import com.sis.android.ui.viewmodel.TransactionImportsUiState
import com.sis.android.ui.viewmodel.TransactionMovementsUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptsDashboardScreen(
    viewModel: InventoryViewModel,
    onMenuClick: () -> Unit,
    onOpenDetail: (Long) -> Unit,
    onOpenCreate: () -> Unit,
    initialTab: String = "ALL" // ALL, IMPORT, EXPORT, OTHER
) {
    val state by viewModel.transactionMovementsUiState.collectAsState()
    val importState by viewModel.transactionImportsUiState.collectAsState()
    var selectedTab by remember { mutableStateOf(initialTab) }
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(selectedTab) {
        val typeFilter = when (selectedTab) {
            "IMPORT" -> "IMPORT"
            "EXPORT" -> "EXPORT"
            "OTHER" -> "OTHER"
            else -> null
        }
        viewModel.applyTransactionFilters(
            viewModel.transactionFilters.value.copy(type = typeFilter)
        )
        if (selectedTab == "IMPORT") viewModel.loadImportTransactions()
    }

    val currentDateStr = remember {
        val sdf = SimpleDateFormat("EEEE, dd/MM/yyyy", Locale("vi", "VN"))
        sdf.format(Date()).replaceFirstChar { it.uppercase() }
    }

    Scaffold(
        containerColor = CrudColors.LightGreenBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onOpenCreate,
                containerColor = CrudColors.Primary,
                contentColor = Color.White,
                shape = RoundedCornerShape(50),
                modifier = Modifier.padding(bottom = 16.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Tạo phiếu", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Header Section matching user design
            Surface(
                color = CrudColors.Primary,
                shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                currentDateStr.uppercase(),
                                color = Color.White.copy(alpha = 0.8f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                "Phiếu kho",
                                color = Color.White,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Quản lý tất cả nghiệp vụ",
                                color = Color.White.copy(alpha = 0.9f),
                                fontSize = 13.sp
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onMenuClick,
                                modifier = Modifier
                                    .size(42.dp)
                                    .background(Color.White.copy(alpha = 0.15f), RoundedCornerShape(50))
                            ) {
                                Icon(Icons.Default.Menu, contentDescription = "Menu", tint = Color.White)
                            }
                            IconButton(
                                onClick = { /* Notification action */ },
                                modifier = Modifier
                                    .size(42.dp)
                                    .background(Color.White.copy(alpha = 0.15f), RoundedCornerShape(50))
                            ) {
                                Icon(Icons.Default.Notifications, contentDescription = "Thông báo", tint = Color.White)
                            }
                        }
                    }

                    // Category Tabs (Tất cả, Nhập, Xuất, Khác)
                    Surface(
                        color = Color.White.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val tabs = listOf("ALL" to "Tất cả", "IMPORT" to "Nhập", "EXPORT" to "Xuất", "OTHER" to "Khác")
                            tabs.forEach { (key, label) ->
                                val selected = selectedTab == key
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { selectedTab = key },
                                    color = if (selected) Color.White else Color.Transparent,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        label,
                                        modifier = Modifier
                                            .padding(vertical = 10.dp)
                                            .wrapContentWidth(Alignment.CenterHorizontally),
                                        color = if (selected) CrudColors.Primary else Color.White,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Search Bar & Filters
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = Dimens.ScreenPadding, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Tìm mã phiếu hoặc sản phẩm...", color = CrudColors.TextSecondary) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = CrudColors.TextSecondary) },
                    shape = CrudStyles.InputShape,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = Color.White,
                        focusedContainerColor = Color.White,
                        unfocusedBorderColor = CrudColors.BorderColor,
                        focusedBorderColor = CrudColors.Primary
                    ),
                    singleLine = true
                )

                // Recent Receipts List Card Container
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, CrudColors.BorderColor),
                    shape = CrudStyles.CardShape
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "Phiếu gần đây",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = CrudColors.TextPrimary
                        )

                        if (selectedTab == "IMPORT") {
                            when (val current = importState) {
                                TransactionImportsUiState.Loading -> Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) { CircularProgressIndicator(color = CrudColors.Primary) }
                                is TransactionImportsUiState.Error -> Column(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(current.message, color = CrudColors.DangerAction)
                                    TextButton(onClick = { viewModel.loadImportTransactions() }) { Text("Thử lại") }
                                }
                                is TransactionImportsUiState.Success -> {
                                    val filteredItems = current.items.filter {
                                        searchQuery.isBlank() ||
                                            it.transactionId.toString().contains(searchQuery, ignoreCase = true) ||
                                            it.warehouseName.contains(searchQuery, ignoreCase = true) ||
                                            it.supplierName.orEmpty().contains(searchQuery, ignoreCase = true) ||
                                            it.products.orEmpty().contains(searchQuery, ignoreCase = true) ||
                                            it.createdByName.contains(searchQuery, ignoreCase = true)
                                    }
                                    if (filteredItems.isEmpty()) {
                                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                            Text("Không có phiếu nhập nào.", color = CrudColors.TextSecondary)
                                        }
                                    } else {
                                        LazyColumn(
                                            modifier = Modifier.weight(1f).fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                            contentPadding = PaddingValues(bottom = 8.dp)
                                        ) {
                                            items(filteredItems, key = { it.transactionId }) { item ->
                                                ImportReceiptItemCard(item) { onOpenDetail(item.transactionId) }
                                            }
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("${current.totalItems} phiếu · trang ${current.page}/${current.totalPages.coerceAtLeast(1)}", fontSize = 12.sp, color = CrudColors.TextSecondary)
                                        Row {
                                            TextButton(enabled = current.page > 1, onClick = { viewModel.loadImportTransactions(current.page - 1) }) { Text("Trước") }
                                            TextButton(enabled = current.page < current.totalPages, onClick = { viewModel.loadImportTransactions(current.page + 1) }) { Text("Tiếp") }
                                        }
                                    }
                                }
                            }
                        } else {
                            when (val current = state) {
                                TransactionMovementsUiState.Loading -> Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) { CircularProgressIndicator(color = CrudColors.Primary) }
                                is TransactionMovementsUiState.Error -> Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) { Text(current.message, color = CrudColors.DangerAction) }
                                is TransactionMovementsUiState.Success -> {
                                    val filteredItems = current.items.filter {
                                        searchQuery.isBlank() ||
                                            it.transactionId.toString().contains(searchQuery, ignoreCase = true) ||
                                            it.productName.contains(searchQuery, ignoreCase = true) ||
                                            it.sku.contains(searchQuery, ignoreCase = true)
                                    }
                                    if (filteredItems.isEmpty()) {
                                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Text("Không có phiếu kho nào.", color = CrudColors.TextSecondary)
                                        }
                                    } else {
                                        LazyColumn(
                                            modifier = Modifier.fillMaxSize(),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                            contentPadding = PaddingValues(bottom = 16.dp)
                                        ) {
                                            items(filteredItems, key = { "${it.transactionId}-${it.productId}" }) { movement ->
                                                ReceiptItemCard(movement) { onOpenDetail(movement.transactionId) }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ImportReceiptItemCard(item: TransactionImportItem, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        color = CrudColors.LightGreenBg,
        shape = CrudStyles.ItemCardShape,
        border = BorderStroke(1.dp, CrudColors.BorderColor.copy(alpha = 0.5f))
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Phiếu nhập #${item.transactionId}", fontWeight = FontWeight.Bold, color = CrudColors.TextPrimary)
                Text(item.status, color = when (item.status) {
                    "COMPLETED" -> CrudColors.OkText
                    "REJECTED", "CANCELLED" -> CrudColors.DangerAction
                    "PENDING" -> CrudColors.WarnText
                    else -> CrudColors.Primary
                }, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            }
            Text("${item.warehouseName} · ${item.createdAt.take(10)}", color = CrudColors.TextSecondary, fontSize = 12.sp)
            Text(
                if (item.detailCount == 0) "Phiếu nháp chưa có sản phẩm" else item.products.orEmpty(),
                color = CrudColors.Primary,
                fontSize = 12.sp
            )
            Text("${item.detailCount} dòng · ${item.createdByName}", color = CrudColors.TextSecondary, fontSize = 11.sp)
        }
    }
}

@Composable
private fun ReceiptItemCard(movement: TransactionMovement, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        color = CrudColors.LightGreenBg,
        shape = CrudStyles.ItemCardShape,
        border = BorderStroke(1.dp, CrudColors.BorderColor.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                // Receipt Icon Box
                Surface(
                    color = CrudColors.Primary.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Box(
                        modifier = Modifier.size(42.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "📜",
                            fontSize = 18.sp
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "P#${movement.transactionId} · ${movement.transactionType.toVietnameseType()}",
                        fontWeight = FontWeight.Bold,
                        color = CrudColors.TextPrimary,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "${movement.warehouseName} · ${movement.txTime.take(10)}",
                        color = CrudColors.TextSecondary,
                        fontSize = 11.sp
                    )
                    Text(
                        text = "${movement.movementLabel}: ${movement.delta.stripTrailingZeros().toPlainString()} ${movement.unit}",
                        color = CrudColors.Primary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ReceiptStatusBadge(movement.status)
                Icon(
                    Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = CrudColors.TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun ReceiptStatusBadge(status: String) {
    val (foreground, background) = when (status) {
        "COMPLETED" -> CrudColors.OkText to CrudColors.OkBg
        "REJECTED", "CANCELLED" -> CrudColors.DangerAction to CrudColors.DangerAction.copy(alpha = 0.1f)
        "PENDING" -> CrudColors.WarnText to CrudColors.WarnBg
        "APPROVED" -> CrudColors.Primary to CrudColors.Primary.copy(alpha = 0.1f)
        else -> CrudColors.TextSecondary to CrudColors.SurfaceBackground
    }
    Surface(color = background, shape = RoundedCornerShape(50)) {
        Text(
            text = status.toVietnameseStatus(),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            color = foreground,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

private fun String.toVietnameseType(): String = when (this) {
    "IMPORT" -> "Phiếu nhập"
    "EXPORT" -> "Phiếu xuất"
    "TRANSFER" -> "Chuyển kho"
    "STOCKTAKE" -> "Kiểm kê"
    "ADJUSTMENT" -> "Điều chỉnh"
    else -> this
}

private fun String.toVietnameseStatus(): String = when (this) {
    "DRAFT" -> "Bản nháp"
    "PENDING" -> "Chờ duyệt"
    "APPROVED" -> "Đã duyệt"
    "COMPLETED" -> "Hoàn tất"
    "REJECTED" -> "Từ chối"
    "CANCELLED" -> "Đã hủy"
    else -> this
}
