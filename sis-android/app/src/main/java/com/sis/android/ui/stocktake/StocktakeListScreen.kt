package com.sis.android.ui.stocktake

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sis.android.data.model.Stocktake
import com.sis.android.data.model.WarehouseOption
import com.sis.android.ui.components.display.Pagination
import com.sis.android.ui.components.layout.AppHeader
import com.sis.android.ui.theme.Dimens
import com.sis.android.ui.theme.color.CrudColors
import com.sis.android.ui.theme.style.CrudStyles
import com.sis.android.ui.viewmodel.StocktakeListUiState
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Composable
fun StocktakeListScreen(
    state: StocktakeListUiState,
    onMenuClick: () -> Unit,
    onCreate: (Long, String?) -> Unit,
    onReload: (Long?, String?, Int) -> Unit,
    onLoadWarehouses: () -> Unit,
    onOpenStocktake: (Long) -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var selectedWarehouseId by remember { mutableStateOf<Long?>(null) }
    var selectedStatus by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        onReload(null, null, 1)
        onLoadWarehouses()
    }

    Scaffold(
        containerColor = CrudColors.LightGreenBg,
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            AppHeader(
                title = "Kiểm kê kho",
                subtitle = "Tạo phiếu, kiểm đếm và theo dõi lịch sử",
                onMenu = onMenuClick,
                actions = {
                    androidx.compose.material3.Surface(
                        color = Color.White.copy(alpha = 0.14f),
                        shape = CrudStyles.ItemCardShape
                    ) {
                        IconButton(onClick = { showCreateDialog = true }) {
                            Icon(Icons.Default.Add, contentDescription = "Tạo phiếu kiểm kê", tint = Color.White)
                        }
                    }
                }
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = Dimens.ScreenPadding, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterDropdown(
                        modifier = Modifier.weight(1f),
                        label = "Kho",
                        selectedLabel = state.warehouses.firstOrNull {
                            it.warehouseId == selectedWarehouseId
                        }?.warehouseName ?: "Tất cả kho",
                        options = listOf("Tất cả kho" to null) +
                            state.warehouses.map { it.warehouseName to it.warehouseId },
                        onSelect = { warehouseId ->
                            selectedWarehouseId = warehouseId
                            onReload(warehouseId, selectedStatus, 1)
                        }
                    )
                    FilterDropdown(
                        modifier = Modifier.weight(1f),
                        label = "Trạng thái",
                        selectedLabel = selectedStatus?.let(StocktakeUiRules::statusLabel) ?: "Tất cả",
                        options = listOf("Tất cả" to null) + STOCKTAKE_STATUSES.map {
                            StocktakeUiRules.statusLabel(it) to it
                        },
                        onSelect = { status ->
                            selectedStatus = status
                            onReload(selectedWarehouseId, status, 1)
                        }
                    )
                }

                Text(
                    "Tổng ${state.totalItems} phiếu kiểm kê",
                    color = CrudColors.TextSecondary,
                    fontSize = 13.sp
                )

                when {
                    state.isLoading -> LoadingContent()
                    state.errorMessage != null -> ErrorContent(
                        message = state.errorMessage,
                        onRetry = { onReload(selectedWarehouseId, selectedStatus, state.page) }
                    )
                    state.items.isEmpty() -> EmptyContent()
                    else -> LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(state.items, key = { it.transactionId }) { stocktake ->
                            StocktakeCard(stocktake) {
                                onOpenStocktake(stocktake.transactionId)
                            }
                        }
                        item {
                            Pagination(
                                currentPage = state.page,
                                totalPages = state.totalPages,
                                onPageClick = { page ->
                                    onReload(selectedWarehouseId, selectedStatus, page)
                                },
                                onPreviousClick = {
                                    if (state.page > 1) {
                                        onReload(selectedWarehouseId, selectedStatus, state.page - 1)
                                    }
                                },
                                onNextClick = {
                                    if (state.page < state.totalPages) {
                                        onReload(selectedWarehouseId, selectedStatus, state.page + 1)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateStocktakeDialog(
            warehouses = state.warehouses,
            isLoadingWarehouses = state.isLoadingWarehouses,
            warehouseError = state.warehouseErrorMessage,
            isCreating = state.isCreating,
            createError = state.createErrorMessage,
            onRetryWarehouses = onLoadWarehouses,
            onCreate = onCreate,
            onDismiss = { showCreateDialog = false }
        )
    }
}

@Composable
private fun StocktakeCard(stocktake: Stocktake, onClick: () -> Unit) {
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
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Phiếu kiểm kê #${stocktake.transactionId}",
                    color = CrudColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                StocktakeStatusBadge(stocktake.status)
            }
            Text(stocktake.warehouseName, color = CrudColors.Primary, fontWeight = FontWeight.SemiBold)
            Text(
                "${stocktake.details.size} dòng • ${stocktake.createdByName}",
                color = CrudColors.TextSecondary,
                fontSize = 12.sp
            )
            Text(
                formatStocktakeDateTime(stocktake.createdAt),
                color = CrudColors.TextSecondary,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
internal fun StocktakeStatusBadge(status: String) {
    val (foreground, background) = when (status) {
        "COMPLETED" -> CrudColors.OkText to CrudColors.OkBg
        "PENDING" -> CrudColors.WarnText to CrudColors.WarnBg
        "REJECTED", "CANCELLED" -> CrudColors.DangerAction to CrudColors.DangerAction.copy(alpha = 0.1f)
        "APPROVED" -> CrudColors.Primary to CrudColors.Primary.copy(alpha = 0.1f)
        else -> CrudColors.TextSecondary to CrudColors.SurfaceBackground
    }
    androidx.compose.material3.Surface(color = background, shape = RoundedCornerShape(50)) {
        Text(
            StocktakeUiRules.statusLabel(status),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            color = foreground,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun <T> FilterDropdown(
    modifier: Modifier,
    label: String,
    selectedLabel: String,
    options: List<Pair<String, T>>,
    onSelect: (T) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier) {
        Text(
            label,
            color = CrudColors.Primary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
        OutlinedButton(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, CrudColors.Primary.copy(alpha = 0.3f)),
            colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                containerColor = Color.White,
                contentColor = CrudColors.Primary
            ),
            onClick = { expanded = true }
        ) {
            Text(selectedLabel, maxLines = 1, fontWeight = FontWeight.Medium)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (text, value) ->
                DropdownMenuItem(
                    text = { Text(text) },
                    onClick = {
                        expanded = false
                        onSelect(value)
                    }
                )
            }
        }
    }
}

@Composable
private fun CreateStocktakeDialog(
    warehouses: List<WarehouseOption>,
    isLoadingWarehouses: Boolean,
    warehouseError: String?,
    isCreating: Boolean,
    createError: String?,
    onRetryWarehouses: () -> Unit,
    onCreate: (Long, String?) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedWarehouseId by remember(warehouses) {
        mutableStateOf(warehouses.firstOrNull()?.warehouseId)
    }
    var note by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }
    val selectedWarehouse = warehouses.firstOrNull { it.warehouseId == selectedWarehouseId }

    AlertDialog(
        modifier = Modifier.fillMaxWidth(),
        onDismissRequest = { if (!isCreating) onDismiss() },
        shape = RoundedCornerShape(24.dp),
        containerColor = Color.White,
        titleContentColor = CrudColors.TextPrimary,
        textContentColor = CrudColors.TextSecondary,
        title = {
            Text(
                "Tạo phiếu kiểm kê",
                color = CrudColors.TextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    "Chọn kho và nhập ghi chú nếu cần.",
                    color = CrudColors.TextSecondary,
                    fontSize = 14.sp
                )
                if (isLoadingWarehouses) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(color = CrudColors.Primary)
                    }
                } else if (warehouseError != null) {
                    Text(warehouseError, color = CrudColors.DangerAction)
                    TextButton(
                        onClick = onRetryWarehouses,
                        colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                            contentColor = CrudColors.Primary
                        )
                    ) {
                        Text("Thử tải lại")
                    }
                } else {
                    OutlinedButton(
                        modifier = Modifier.fillMaxWidth(),
                        shape = CrudStyles.InputShape,
                        border = BorderStroke(1.dp, CrudColors.Primary.copy(alpha = 0.35f)),
                        onClick = { expanded = true },
                        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                            containerColor = CrudColors.SurfaceBackground,
                            contentColor = CrudColors.Primary
                        ),
                        enabled = warehouses.isNotEmpty()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                selectedWarehouse?.warehouseName ?: "Chọn kho",
                                modifier = Modifier.weight(1f),
                                color = CrudColors.Primary,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1
                            )
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "Chọn kho",
                                tint = CrudColors.Primary
                            )
                        }
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        warehouses.forEach { warehouse ->
                            DropdownMenuItem(
                                text = { Text(warehouse.warehouseName) },
                                onClick = {
                                    selectedWarehouseId = warehouse.warehouseId
                                    expanded = false
                                }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Ghi chú (không bắt buộc)") },
                        shape = CrudStyles.InputShape,
                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CrudColors.Primary,
                            unfocusedBorderColor = CrudColors.BorderColor,
                            focusedLabelColor = CrudColors.Primary,
                            cursorColor = CrudColors.Primary
                        ),
                        minLines = 2,
                        maxLines = 4
                    )
                }
                createError?.let { Text(it, color = CrudColors.DangerAction) }
            }
        },
        confirmButton = {
            Button(
                modifier = Modifier.height(48.dp),
                onClick = {
                    selectedWarehouseId?.let { id ->
                        onCreate(id, StocktakeUiRules.normalizeNote(note))
                    }
                },
                enabled = StocktakeUiRules.canCreateStocktake(
                    selectedWarehouseId,
                    isCreating,
                    isLoadingWarehouses
                ),
                shape = CrudStyles.ButtonShape,
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = CrudColors.Primary,
                    contentColor = Color.White,
                    disabledContainerColor = CrudColors.Primary.copy(alpha = 0.45f),
                    disabledContentColor = Color.White
                )
            ) {
                if (isCreating) {
                    CircularProgressIndicator(color = Color.White)
                } else {
                    Text("Tạo phiếu", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isCreating,
                colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                    contentColor = CrudColors.Primary
                )
            ) {
                Text("Hủy")
            }
        }
    )
}

@Composable
private fun LoadingContent() {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator(color = CrudColors.Primary)
        Spacer(Modifier.height(10.dp))
        Text("Đang tải phiếu kiểm kê...", color = CrudColors.TextSecondary)
    }
}

@Composable
private fun ErrorContent(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(message, color = CrudColors.DangerAction)
        TextButton(onClick = onRetry) {
            Icon(Icons.Default.Refresh, contentDescription = null)
            Text("Thử lại")
        }
    }
}

@Composable
private fun EmptyContent() {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Chưa có phiếu kiểm kê", color = CrudColors.TextPrimary, fontWeight = FontWeight.Bold)
        Text(
            "Tạo phiếu mới để bắt đầu kiểm đếm hàng tồn.",
            color = CrudColors.TextSecondary,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

internal fun formatStocktakeDateTime(value: String): String {
    val normalized = value.replace(' ', 'T')
    return runCatching {
        LocalDateTime.parse(normalized).format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))
    }.getOrDefault(value.replace('T', ' '))
}

private val STOCKTAKE_STATUSES = listOf(
    "DRAFT",
    "PENDING",
    "APPROVED",
    "REJECTED",
    "COMPLETED",
    "CANCELLED"
)
