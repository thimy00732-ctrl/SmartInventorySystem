package com.sis.android.ui.transactions

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sis.android.data.model.TransactionMovement
import com.sis.android.data.model.WarehouseOption
import com.sis.android.ui.components.display.Pagination
import com.sis.android.ui.components.layout.AppHeader
import com.sis.android.ui.theme.Dimens
import com.sis.android.ui.theme.color.CrudColors
import com.sis.android.ui.theme.style.CrudStyles
import com.sis.android.ui.viewmodel.InventoryViewModel
import com.sis.android.ui.viewmodel.TransactionFilters
import com.sis.android.ui.viewmodel.TransactionMovementsUiState
import java.time.LocalDate
import java.time.format.DateTimeParseException

@Composable
fun TransactionListScreen(
    viewModel: InventoryViewModel,
    onBack: () -> Unit,
    onOpenDetail: (Long) -> Unit,
    onOpenCreate: () -> Unit
) {
    val state by viewModel.transactionMovementsUiState.collectAsState()
    val filters by viewModel.transactionFilters.collectAsState()
    val filterOptions by viewModel.filterOptions.collectAsState()
    var showFilters by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.loadTransactionMovements()
    }

    Scaffold(
        containerColor = CrudColors.LightGreenBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            AppHeader(
                title = "Phiếu nhập/xuất kho",
                subtitle = "Quản lý phiếu nhập kho & Lịch sử biến động",
                actions = {
                    IconButton(onClick = onOpenCreate) {
                        Icon(Icons.Default.Add, contentDescription = "Tạo phiếu", tint = Color.White)
                    }
                    IconButton(onClick = { showFilters = true }) {
                        Icon(Icons.Default.Tune, contentDescription = "Lọc", tint = Color.White)
                    }
                    TextButton(onClick = onBack) {
                        Text("Quay lại", color = Color.White, fontSize = 13.sp)
                    }
                }
            )
            Column(
                Modifier.fillMaxSize().padding(horizontal = Dimens.ScreenPadding, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (val current = state) {
                    TransactionMovementsUiState.Loading -> Box(
                        Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = CrudColors.Primary)
                    }
                    is TransactionMovementsUiState.Error -> Column(
                        Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(current.message, color = CrudColors.DangerAction)
                        TextButton(onClick = { viewModel.loadTransactionMovements() }) {
                            Text("Thử lại", color = CrudColors.Primary)
                        }
                    }
                    is TransactionMovementsUiState.Success -> {
                        Text(
                            "Tổng ${current.totalItems} dòng biến động",
                            color = CrudColors.TextSecondary,
                            fontSize = 13.sp
                        )
                        if (current.items.isEmpty()) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("Không có biến động phù hợp.", color = CrudColors.TextSecondary)
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(current.items, key = { "${it.transactionId}-${it.productId}-${it.warehouseId}" }) {
                                    TransactionMovementCard(it) { onOpenDetail(it.transactionId) }
                                }
                                if (current.totalPages > 0) {
                                    item {
                                        Pagination(
                                            currentPage = current.page,
                                            totalPages = current.totalPages,
                                            onPageClick = viewModel::loadTransactionMovements,
                                            onPreviousClick = {
                                                if (current.page > 1) viewModel.loadTransactionMovements(current.page - 1)
                                            },
                                            onNextClick = {
                                                if (current.page < current.totalPages) viewModel.loadTransactionMovements(current.page + 1)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFilters) {
        TransactionFilterSheet(
            initial = filters,
            warehouses = filterOptions?.warehouses.orEmpty(),
            onApply = {
                viewModel.applyTransactionFilters(it)
                showFilters = false
            },
            onDismiss = { showFilters = false }
        )
    }
}

@Composable
private fun TransactionMovementCard(movement: TransactionMovement, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.dp, CrudColors.BorderColor),
        shape = CrudStyles.CardShape
    ) {
        Column(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        movement.productName,
                        fontWeight = FontWeight.Bold,
                        color = CrudColors.TextPrimary,
                        fontSize = 15.sp
                    )
                    Text(
                        "${movement.sku} · Phiếu #${movement.transactionId} · ${movement.transactionType.toVietnameseType()}",
                        color = CrudColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
                Surface(
                    color = if (movement.affectsStock) CrudColors.OkBg else CrudColors.WarnBg,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        movement.status.toVietnameseStatus(),
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        color = if (movement.affectsStock) CrudColors.OkText else CrudColors.WarnText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            val movementColor = if (movement.delta.signum() < 0) {
                CrudColors.DangerAction
            } else {
                CrudColors.OkText
            }
            Surface(
                color = movementColor.copy(alpha = 0.1f),
                shape = CrudStyles.ItemCardShape
            ) {
                Text(
                    "${movement.movementLabel}: ${movement.delta.stripTrailingZeros().toPlainString()} ${movement.unit}",
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                    fontWeight = FontWeight.Bold,
                    color = movementColor,
                    fontSize = 14.sp
                )
            }
            Text(
                if (movement.targetWarehouseName == null) movement.warehouseName
                else "${movement.warehouseName} → ${movement.targetWarehouseName}",
                color = CrudColors.TextSecondary,
                fontSize = 12.sp
            )
            Text("${movement.txTime.replace('T', ' ')}${movement.batchCode?.let { " · Lô $it" } ?: ""}",
                color = CrudColors.TextSecondary, fontSize = 11.sp)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TransactionFilterSheet(
    initial: TransactionFilters,
    warehouses: List<WarehouseOption>,
    onApply: (TransactionFilters) -> Unit,
    onDismiss: () -> Unit
) {
    var productId by remember { mutableStateOf(initial.productId?.toString().orEmpty()) }
    var warehouseId by remember { mutableStateOf(initial.warehouseId) }
    var type by remember { mutableStateOf(initial.type) }
    var status by remember { mutableStateOf(initial.status) }
    var userId by remember { mutableStateOf(initial.userId?.toString().orEmpty()) }
    var fromDate by remember { mutableStateOf(initial.fromDate.orEmpty()) }
    var toDate by remember { mutableStateOf(initial.toDate.orEmpty()) }
    var sortBy by remember { mutableStateOf(initial.sortBy) }
    var sortDir by remember { mutableStateOf(initial.sortDir) }
    var error by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color.White) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Lọc lịch sử biến động", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(productId, { productId = it }, Modifier.weight(1f), label = { Text("Mã sản phẩm") }, singleLine = true)
                OutlinedTextField(userId, { userId = it }, Modifier.weight(1f), label = { Text("Mã người dùng") }, singleLine = true)
            }
            FilterDropdown(
                label = "Kho",
                selected = warehouseId,
                options = warehouses,
                optionId = { it.warehouseId },
                optionLabel = { it.warehouseName },
                onSelect = { warehouseId = it }
            )
            FilterDropdown(
                label = "Loại phiếu",
                selected = type,
                options = listOf("IMPORT", "EXPORT", "TRANSFER", "STOCKTAKE", "ADJUSTMENT"),
                optionId = { it },
                optionLabel = { it.toVietnameseType() },
                onSelect = { type = it }
            )
            FilterDropdown(
                label = "Trạng thái",
                selected = status,
                options = listOf("DRAFT", "PENDING", "APPROVED", "COMPLETED", "REJECTED", "CANCELLED"),
                optionId = { it },
                optionLabel = { it.toVietnameseStatus() },
                onSelect = { status = it }
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(fromDate, { fromDate = it }, Modifier.weight(1f), label = { Text("Từ ngày (yyyy-MM-dd)") }, singleLine = true)
                OutlinedTextField(toDate, { toDate = it }, Modifier.weight(1f), label = { Text("Đến ngày (yyyy-MM-dd)") }, singleLine = true)
            }
            FilterDropdown(
                label = "Sắp xếp theo",
                selected = sortBy,
                options = listOf("txTime", "productName", "quantity", "transactionType"),
                optionId = { it },
                optionLabel = {
                    when (it) {
                        "txTime" -> "Thời gian"
                        "productName" -> "Tên sản phẩm"
                        "quantity" -> "Số lượng"
                        else -> "Loại phiếu"
                    }
                },
                onSelect = { sortBy = it ?: "txTime" }
            )
            FilterDropdown(
                label = "Thứ tự",
                selected = sortDir,
                options = listOf("DESC", "ASC"),
                optionId = { it },
                optionLabel = { if (it == "DESC") "Mới nhất trước" else "Cũ nhất trước" },
                onSelect = { sortDir = it ?: "DESC" }
            )
            error?.let { Text(it, color = CrudColors.DangerAction, fontSize = 12.sp) }
            Button(
                onClick = {
                    val parsedProductId = productId.toLongOrNull()
                    val parsedUserId = userId.toLongOrNull()
                    if (productId.isNotBlank() && parsedProductId == null ||
                        userId.isNotBlank() && parsedUserId == null
                    ) {
                        error = "Mã sản phẩm và người dùng phải là số nguyên dương."
                        return@Button
                    }
                    try {
                        val parsedFrom = fromDate.takeIf { it.isNotBlank() }?.let(LocalDate::parse)
                        val parsedTo = toDate.takeIf { it.isNotBlank() }?.let(LocalDate::parse)
                        if (parsedFrom != null && parsedTo != null && parsedFrom.isAfter(parsedTo)) {
                            error = "Từ ngày không được lớn hơn đến ngày."
                            return@Button
                        }
                    } catch (_: DateTimeParseException) {
                        error = "Ngày phải đúng định dạng yyyy-MM-dd."
                        return@Button
                    }
                    error = null
                    onApply(
                        TransactionFilters(
                            productId = parsedProductId,
                            warehouseId = warehouseId,
                            type = type,
                            status = status,
                            userId = parsedUserId,
                            fromDate = fromDate.takeIf { it.isNotBlank() },
                            toDate = toDate.takeIf { it.isNotBlank() },
                            sortBy = sortBy,
                            sortDir = sortDir
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                shape = CrudStyles.ButtonShape,
                colors = ButtonDefaults.buttonColors(containerColor = CrudColors.Primary)
            ) {
                Text("Áp dụng", color = Color.White)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T, ID> FilterDropdown(
    label: String,
    selected: ID?,
    options: List<T>,
    optionId: (T) -> ID,
    optionLabel: (T) -> String,
    onSelect: (ID?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { optionId(it) == selected }?.let(optionLabel) ?: "Tất cả"
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            modifier = Modifier.fillMaxWidth().menuAnchor()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text("Tất cả") }, onClick = { onSelect(null); expanded = false })
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(optionLabel(option)) },
                    onClick = { onSelect(optionId(option)); expanded = false }
                )
            }
        }
    }
}

private fun String.toVietnameseType(): String = when (this) {
    "IMPORT" -> "Nhập kho"
    "EXPORT" -> "Xuất kho"
    "TRANSFER" -> "Chuyển kho"
    "STOCKTAKE" -> "Kiểm kê"
    "ADJUSTMENT" -> "Điều chỉnh"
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
