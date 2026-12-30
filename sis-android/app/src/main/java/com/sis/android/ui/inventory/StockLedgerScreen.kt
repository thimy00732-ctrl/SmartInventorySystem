package com.sis.android.ui.inventory

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sis.android.data.model.StockLedgerEntry
import com.sis.android.ui.components.display.Pagination
import com.sis.android.ui.components.layout.AppHeader
import com.sis.android.ui.theme.Dimens
import com.sis.android.ui.theme.color.CrudColors
import com.sis.android.ui.theme.style.CrudStyles
import com.sis.android.ui.viewmodel.InventoryViewModel
import com.sis.android.ui.viewmodel.StockLedgerUiState

/**
 * UC36: Màn hình Sổ Ghi nhận Tồn kho
 * Hiển thị tổng hợp nhập/xuất/chuyển/điều chỉnh theo sản phẩm và kho
 */
@Composable
fun StockLedgerScreen(
    viewModel: InventoryViewModel,
    onMenuClick: () -> Unit,
    refreshKey: Int = 0
) {
    val stockLedgerUiState by viewModel.stockLedgerUiState.collectAsState()
    val filterOptions by viewModel.filterOptions.collectAsState()

    val defaultFromDate = remember { java.time.LocalDate.now().minusDays(30).toString() }
    val defaultToDate = remember { java.time.LocalDate.now().toString() }
    var fromDate by remember { mutableStateOf(defaultFromDate) }
    var toDate by remember { mutableStateOf(defaultToDate) }
    var keyword by remember { mutableStateOf("") }
    var warehouseId by remember { mutableStateOf<Long?>(null) }
    var categoryId by remember { mutableStateOf<Long?>(null) }
    var dateError by remember { mutableStateOf<String?>(null) }
    var showFilters by remember { mutableStateOf(false) }

    val hasActiveFilters = fromDate != defaultFromDate ||
        toDate != defaultToDate ||
        warehouseId != null ||
        categoryId != null ||
        keyword.isNotBlank()

    LaunchedEffect(Unit) {
        viewModel.loadStockLedger(
            fromDate = defaultFromDate,
            toDate = defaultToDate
        )
    }

    LaunchedEffect(refreshKey) {
        if (refreshKey > 0) {
            viewModel.loadStockLedger(
                fromDate = fromDate,
                toDate = toDate,
                warehouseId = warehouseId,
                categoryId = categoryId,
                keyword = keyword.trim().takeIf { it.isNotEmpty() }
            )
        }
    }

    Scaffold(
        containerColor = CrudColors.LightGreenBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { paddingValues ->
        Column(
            modifier = Modifier.fillMaxSize().padding(paddingValues)
        ) {
            // Header
            AppHeader(
                title = "Sổ ghi nhận tồn kho",
                subtitle = "Lịch sử nhập xuất và điều chỉnh",
                onMenu = onMenuClick,
                actions = {
                    IconButton(onClick = { showFilters = !showFilters }) {
                        Icon(
                            Icons.Default.Tune,
                            contentDescription = if (showFilters) "Ẩn bộ lọc" else "Mở bộ lọc",
                            tint = Color.White
                        )
                    }
                }
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = Dimens.ScreenPadding, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (showFilters) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        border = BorderStroke(1.dp, CrudColors.BorderColor),
                        shape = CrudStyles.CardShape
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = fromDate,
                                    onValueChange = { fromDate = it; dateError = null },
                                    modifier = Modifier.weight(1f),
                                    label = { Text("Từ ngày") },
                                    placeholder = { Text("yyyy-MM-dd") },
                                    singleLine = true,
                                    isError = dateError != null,
                                    shape = CrudStyles.InputShape
                                )
                                OutlinedTextField(
                                    value = toDate,
                                    onValueChange = { toDate = it; dateError = null },
                                    modifier = Modifier.weight(1f),
                                    label = { Text("Đến ngày") },
                                    placeholder = { Text("yyyy-MM-dd") },
                                    singleLine = true,
                                    isError = dateError != null,
                                    shape = CrudStyles.InputShape
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                LedgerDropdown(
                                    label = "Kho",
                                    selectedId = warehouseId,
                                    allLabel = "Tất cả kho",
                                    options = filterOptions?.warehouses.orEmpty(),
                                    modifier = Modifier.weight(1f),
                                    optionId = { it.warehouseId },
                                    optionLabel = { it.warehouseName },
                                    onSelect = { warehouseId = it }
                                )
                                LedgerDropdown(
                                    label = "Danh mục",
                                    selectedId = categoryId,
                                    allLabel = "Tất cả danh mục",
                                    options = filterOptions?.categories.orEmpty(),
                                    modifier = Modifier.weight(1f),
                                    optionId = { it.categoryId },
                                    optionLabel = { it.categoryName },
                                    onSelect = { categoryId = it }
                                )
                            }
                            OutlinedTextField(
                                value = keyword,
                                onValueChange = { keyword = it },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text("Tìm theo SKU hoặc tên sản phẩm") },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                singleLine = true,
                                shape = CrudStyles.InputShape
                            )
                            dateError?.let {
                                Text(it, color = CrudColors.DangerAction, fontSize = 12.sp)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        val parsedFrom = runCatching {
                                            java.time.LocalDate.parse(fromDate)
                                        }.getOrNull()
                                        val parsedTo = runCatching {
                                            java.time.LocalDate.parse(toDate)
                                        }.getOrNull()
                                        dateError = when {
                                            parsedFrom == null || parsedTo == null ->
                                                "Ngày phải có định dạng yyyy-MM-dd."
                                            parsedFrom.isAfter(parsedTo) ->
                                                "Ngày bắt đầu không được sau ngày kết thúc."
                                            java.time.temporal.ChronoUnit.DAYS.between(
                                                parsedFrom,
                                                parsedTo
                                            ) > 366 ->
                                                "Khoảng ngày không được vượt quá 366 ngày."
                                            else -> null
                                        }
                                        if (dateError == null) {
                                            viewModel.loadStockLedger(
                                                fromDate = fromDate,
                                                toDate = toDate,
                                                warehouseId = warehouseId,
                                                categoryId = categoryId,
                                                keyword = keyword.trim().takeIf { it.isNotEmpty() }
                                            )
                                            showFilters = false
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = CrudColors.Primary
                                    ),
                                    shape = CrudStyles.ButtonShape
                                ) {
                                    Text("Áp dụng", color = Color.White)
                                }
                                OutlinedButton(
                                    onClick = {
                                        fromDate = defaultFromDate
                                        toDate = defaultToDate
                                        warehouseId = null
                                        categoryId = null
                                        keyword = ""
                                        dateError = null
                                        showFilters = false
                                        viewModel.loadStockLedger(
                                            fromDate = defaultFromDate,
                                            toDate = defaultToDate
                                        )
                                    },
                                    modifier = Modifier.weight(1f),
                                    enabled = hasActiveFilters,
                                    shape = CrudStyles.ButtonShape
                                ) {
                                    Text("Bỏ lọc")
                                }
                            }
                        }
                    }
                }

                if (stockLedgerUiState is StockLedgerUiState.Success) {
                    val total = (stockLedgerUiState as StockLedgerUiState.Success).total
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                "Tổng cộng theo bộ lọc",
                                fontWeight = FontWeight.Bold,
                                color = CrudColors.TextPrimary
                            )
                            StockMovementRow("Tồn đầu kỳ", total.openingQty, CrudColors.TextSecondary)
                            StockMovementRow("Nhập kho", total.importQty, CrudColors.OkText)
                            StockMovementRow("Xuất kho", total.exportQty, CrudColors.DangerAction)
                            StockMovementRow("Chuyển đến", total.transferInQty, CrudColors.Primary)
                            StockMovementRow("Chuyển đi", total.transferOutQty, CrudColors.WarnText)
                            StockMovementRow("Điều chỉnh", total.adjustNet, CrudColors.TextPrimary)
                            StockMovementRow("Tồn cuối kỳ", total.closingQty, CrudColors.Primary, true)
                        }
                    }
                }

                // Content
                Card(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, CrudColors.BorderColor),
                    shape = CrudStyles.CardShape
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        when (val state = stockLedgerUiState) {
                            is StockLedgerUiState.Loading -> {
                                CircularProgressIndicator(
                                    modifier = Modifier.align(Alignment.Center),
                                    color = CrudColors.Primary
                                )
                            }
                            is StockLedgerUiState.Error -> {
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        state.message,
                                        color = CrudColors.DangerAction,
                                        fontSize = 14.sp
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Button(
                                        onClick = { 
                                            viewModel.loadStockLedger(
                                                fromDate = fromDate,
                                                toDate = toDate,
                                                warehouseId = warehouseId,
                                                categoryId = categoryId,
                                                keyword = keyword.trim().takeIf { it.isNotEmpty() }
                                            )
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = CrudColors.Primary
                                        )
                                    ) {
                                        Text("Thử lại", color = Color.White)
                                    }
                                }
                            }
                            is StockLedgerUiState.Success -> {
                                if (state.entries.isEmpty()) {
                                    Text(
                                        "Chưa có giao dịch nào!",
                                        modifier = Modifier
                                            .align(Alignment.Center)
                                            .padding(16.dp),
                                        color = CrudColors.TextSecondary
                                    )
                                } else {
                                    LazyColumn(
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        items(state.entries) { entry ->
                                            StockLedgerEntryCard(entry)
                                        }
                                        
                                        // Pagination at bottom of list
                                        item {
                                            val currentPageValue by viewModel.currentStockLedgerPageState.collectAsState()
                                            val totalPagesValue by viewModel.totalStockLedgerPagesState.collectAsState()
                                            
                                            Pagination(
                                                currentPage = currentPageValue,
                                                totalPages = totalPagesValue,
                                                onPageClick = { page ->
                                                    viewModel.goToStockLedgerPage(
                                                        page, fromDate, toDate, warehouseId, categoryId,
                                                        keyword.trim().takeIf { it.isNotEmpty() }
                                                    )
                                                },
                                                onPreviousClick = { 
                                                    viewModel.previousStockLedgerPage(
                                                        fromDate, toDate, warehouseId, categoryId,
                                                        keyword.trim().takeIf { it.isNotEmpty() }
                                                    )
                                                },
                                                onNextClick = { 
                                                    viewModel.nextStockLedgerPage(
                                                        fromDate, toDate, warehouseId, categoryId,
                                                        keyword.trim().takeIf { it.isNotEmpty() }
                                                    )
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
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> LedgerDropdown(
    label: String,
    selectedId: Long?,
    allLabel: String,
    options: List<T>,
    modifier: Modifier = Modifier,
    optionId: (T) -> Long,
    optionLabel: (T) -> String,
    onSelect: (Long?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { optionId(it) == selectedId }
        ?.let(optionLabel) ?: allLabel

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = modifier
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            modifier = Modifier.fillMaxWidth().menuAnchor(),
            shape = CrudStyles.InputShape,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = CrudColors.Primary,
                unfocusedBorderColor = CrudColors.BorderColor,
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White
            )
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            DropdownMenuItem(
                text = { Text(allLabel) },
                onClick = {
                    onSelect(null)
                    expanded = false
                }
            )
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(optionLabel(option)) },
                    onClick = {
                        onSelect(optionId(option))
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun StockLedgerEntryCard(entry: StockLedgerEntry) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.dp, CrudColors.BorderColor),
        shape = CrudStyles.CardShape
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Product info
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        entry.productName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = CrudColors.TextPrimary
                    )
                    Text(
                        "${entry.sku} • ${entry.warehouseName}",
                        fontSize = 12.sp,
                        color = CrudColors.TextSecondary
                    )
                }
            }

            Divider(color = CrudColors.BorderColor)

            // Stock movements summary
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                StockMovementRow("Tồn đầu kỳ", entry.openingQty, CrudColors.TextSecondary)
                if (entry.importQty.toInt() > 0) {
                    StockMovementRow("Nhập kho", entry.importQty, CrudColors.OkText)
                }
                if (entry.exportQty.toInt() > 0) {
                    StockMovementRow("Xuất kho", entry.exportQty, CrudColors.DangerAction)
                }
                if (entry.transferInQty.toInt() > 0) {
                    StockMovementRow("Chuyển đến", entry.transferInQty, CrudColors.Primary)
                }
                if (entry.transferOutQty.toInt() > 0) {
                    StockMovementRow("Chuyển đi", entry.transferOutQty, CrudColors.WarnText)
                }
                if (entry.adjustNet.toInt() != 0) {
                    StockMovementRow(
                        "Điều chỉnh",
                        entry.adjustNet,
                        if (entry.adjustNet.toInt() >= 0) CrudColors.OkText else CrudColors.DangerAction
                    )
                }
                Divider(color = CrudColors.BorderColor.copy(alpha = 0.5f))
                StockMovementRow("Tồn cuối kỳ", entry.closingQty, CrudColors.Primary, isBold = true)
            }
        }
    }
}

@Composable
private fun StockMovementRow(
    label: String,
    quantity: java.math.BigDecimal,
    color: Color,
    isBold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            label,
            fontSize = 13.sp,
            color = CrudColors.TextSecondary,
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal
        )
        Text(
            quantity.stripTrailingZeros().toPlainString(),
            fontSize = 13.sp,
            color = color,
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.SemiBold
        )
    }
}
