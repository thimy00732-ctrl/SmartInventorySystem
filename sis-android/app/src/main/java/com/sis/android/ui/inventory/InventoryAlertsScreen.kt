package com.sis.android.ui.inventory

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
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
import com.sis.android.data.model.LowStockAlert
import com.sis.android.data.model.OverStockAlert
import com.sis.android.data.model.CategoryOption
import com.sis.android.data.model.SupplierOption
import com.sis.android.ui.components.display.AppCard
import com.sis.android.ui.components.display.Pagination
import com.sis.android.ui.components.layout.AppHeader
import com.sis.android.ui.theme.Dimens
import com.sis.android.ui.theme.color.CrudColors
import com.sis.android.ui.theme.style.CrudStyles
import com.sis.android.ui.viewmodel.AlertUiState
import com.sis.android.ui.viewmodel.InventoryViewModel

/**
 * UC34-35: Màn hình Cảnh báo Tồn kho
 * Tabs: Tồn thấp / Vượt mức
 */
@Composable
fun InventoryAlertsScreen(
    viewModel: InventoryViewModel,
    canManageThresholds: Boolean,
    onMenuClick: () -> Unit,
    onGoToThresholds: () -> Unit,
    initialTab: Int = 0
) {
    val alertUiState by viewModel.alertUiState.collectAsState()
    val expiryAlertsState by viewModel.expiryAlertsUiState.collectAsState()
    val alertFilters by viewModel.alertFilters.collectAsState()
    val filterOptions by viewModel.filterOptions.collectAsState()
    
    var selectedTab by remember(initialTab) { mutableStateOf(initialTab.coerceIn(0, 2)) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var keyword by remember { mutableStateOf(alertFilters.keyword.orEmpty()) }
    var categoryId by remember { mutableStateOf(alertFilters.categoryId) }
    var supplierId by remember { mutableStateOf(alertFilters.supplierId) }
    
    // Client-side pagination state
    var currentLowStockPage by remember { mutableStateOf(1) }
    var currentOverStockPage by remember { mutableStateOf(1) }
    val pageSize = 10
    LaunchedEffect(alertFilters) {
        keyword = alertFilters.keyword.orEmpty()
        categoryId = alertFilters.categoryId
        supplierId = alertFilters.supplierId
        currentLowStockPage = 1
        currentOverStockPage = 1
    }

    // Load alerts on first composition
    LaunchedEffect(Unit) {
        viewModel.loadAlerts()
    }

    LaunchedEffect(initialTab) {
        if (initialTab == 2) viewModel.loadExpiryAlerts()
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
                title = "Cảnh báo tồn kho",
                subtitle = "Theo dõi sản phẩm tồn thấp và vượt mức",
                onMenu = onMenuClick,
                actions = {
                    IconButton(onClick = { showFilterSheet = true }) {
                        Icon(Icons.Default.Tune, contentDescription = "Lọc cảnh báo", tint = Color.White)
                    }
                    if (canManageThresholds) {
                        TextButton(onClick = onGoToThresholds) {
                            Text("Ngưỡng", color = Color.White, fontSize = 13.sp)
                        }
                    }
                }
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = Dimens.ScreenPadding, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Summary card
                when (val state = alertUiState) {
                    is AlertUiState.Success -> {
                        state.summary?.let { summary ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                                border = BorderStroke(1.dp, CrudColors.BorderColor),
                                shape = CrudStyles.CardShape
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    AlertSummaryMetric(
                                        "Tồn thấp", summary.lowStockCount, CrudColors.WarnText,
                                        CrudColors.WarnBg, Modifier.weight(1f)
                                    )
                                    AlertSummaryMetric(
                                        "Hết hàng", summary.outOfStockCount, CrudColors.DangerAction,
                                        CrudColors.DangerAction.copy(alpha = 0.1f), Modifier.weight(1f)
                                    )
                                    AlertSummaryMetric(
                                        "Vượt mức", summary.overStockCount, CrudColors.Primary,
                                        CrudColors.Primary.copy(alpha = 0.1f), Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                    else -> { /* No summary when loading/error */ }
                }

                // Tabs
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = Color.White,
                    contentColor = CrudColors.Primary
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Tồn thấp") }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Vượt mức") }
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = {
                            selectedTab = 2
                            viewModel.loadExpiryAlerts()
                        },
                        text = { Text("Cận hạn sử dụng") }
                    )
                }

                // Content list
                AppCard(
                    modifier = Modifier.fillMaxSize(),
                    title = when (selectedTab) {
                        0 -> "Danh sách tồn thấp"
                        1 -> "Danh sách vượt mức"
                        else -> "Danh sách cận hạn sử dụng (US-77)"
                    }
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        when (val state = alertUiState) {
                            is AlertUiState.Loading -> {
                                CircularProgressIndicator(
                                    modifier = Modifier.align(Alignment.Center),
                                    color = CrudColors.Primary
                                )
                            }
                            is AlertUiState.Error -> {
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
                                        onClick = { viewModel.loadAlerts() },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = CrudColors.Primary
                                        )
                                    ) {
                                        Text("Thử lại", color = Color.White)
                                    }
                                }
                            }
                            is AlertUiState.Success -> {
                                if (selectedTab == 0) {
                                    // Low stock tab with client-side pagination
                                    val totalLowStockPages = (state.lowStockAlerts.size + pageSize - 1) / pageSize
                                    val startIndex = (currentLowStockPage - 1) * pageSize
                                    val endIndex = minOf(startIndex + pageSize, state.lowStockAlerts.size)
                                    val currentPageItems = state.lowStockAlerts.subList(startIndex, endIndex)
                                    
                                    if (state.lowStockAlerts.isEmpty()) {
                                        Text(
                                            "Không có sản phẩm tồn thấp!",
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
                                            items(currentPageItems) { alert ->
                                                LowStockAlertCard(alert)
                                            }
                                            
                                            // Client-side pagination
                                            item {
                                                Pagination(
                                                    currentPage = currentLowStockPage,
                                                    totalPages = totalLowStockPages,
                                                    onPageClick = { page -> currentLowStockPage = page },
                                                    onPreviousClick = { 
                                                        if (currentLowStockPage > 1) currentLowStockPage--
                                                    },
                                                    onNextClick = { 
                                                        if (currentLowStockPage < totalLowStockPages) currentLowStockPage++
                                                    }
                                                )
                                            }
                                        }
                                    }
                                } else if (selectedTab == 1) {
                                    // Over stock tab with client-side pagination
                                    val totalOverStockPages = (state.overStockAlerts.size + pageSize - 1) / pageSize
                                    val startIndex = (currentOverStockPage - 1) * pageSize
                                    val endIndex = minOf(startIndex + pageSize, state.overStockAlerts.size)
                                    val currentPageItems = state.overStockAlerts.subList(startIndex, endIndex)
                                    
                                    if (state.overStockAlerts.isEmpty()) {
                                        Text(
                                            "Không có sản phẩm vượt mức!",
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
                                            items(currentPageItems) { alert ->
                                                OverStockAlertCard(alert)
                                            }
                                            
                                            // Client-side pagination
                                            item {
                                                Pagination(
                                                    currentPage = currentOverStockPage,
                                                    totalPages = totalOverStockPages,
                                                    onPageClick = { page -> currentOverStockPage = page },
                                                    onPreviousClick = { 
                                                        if (currentOverStockPage > 1) currentOverStockPage--
                                                    },
                                                    onNextClick = { 
                                                        if (currentOverStockPage < totalOverStockPages) currentOverStockPage++
                                                    }
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    // Expiry Alerts Tab (US-77)
                                    when (val expState = expiryAlertsState) {
                                        is com.sis.android.ui.viewmodel.ExpiryAlertsUiState.Loading -> {
                                            CircularProgressIndicator(
                                                modifier = Modifier.align(Alignment.Center),
                                                color = CrudColors.Primary
                                            )
                                        }
                                        is com.sis.android.ui.viewmodel.ExpiryAlertsUiState.Error -> {
                                            Text(
                                                expState.message,
                                                modifier = Modifier.align(Alignment.Center).padding(16.dp),
                                                color = CrudColors.DangerAction
                                            )
                                        }
                                        is com.sis.android.ui.viewmodel.ExpiryAlertsUiState.Success -> {
                                            if (expState.response.items.isEmpty()) {
                                                Text(
                                                    "Không có sản phẩm/lô hàng cận hạn sử dụng!",
                                                    modifier = Modifier.align(Alignment.Center).padding(16.dp),
                                                    color = CrudColors.TextSecondary
                                                )
                                            } else {
                                                LazyColumn(
                                                    modifier = Modifier.fillMaxSize(),
                                                    contentPadding = PaddingValues(12.dp),
                                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    items(expState.response.items) { alertItem ->
                                                        ExpiryAlertCard(alertItem)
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
    }

    if (showFilterSheet) {
        AlertFilterBottomSheet(
            categories = filterOptions?.categories.orEmpty(),
            suppliers = filterOptions?.suppliers.orEmpty(),
            initialKeyword = keyword,
            initialCategoryId = categoryId,
            initialSupplierId = supplierId,
            onApply = { appliedKeyword, appliedCategoryId, appliedSupplierId ->
                keyword = appliedKeyword
                categoryId = appliedCategoryId
                supplierId = appliedSupplierId
                currentLowStockPage = 1
                currentOverStockPage = 1
                viewModel.applyAlertFilters(appliedCategoryId, appliedSupplierId, appliedKeyword)
                showFilterSheet = false
            },
            onDismiss = { showFilterSheet = false }
        )
    }
}

@Composable
private fun AlertSummaryMetric(
    label: String,
    count: Int,
    color: Color,
    background: Color,
    modifier: Modifier = Modifier
) {
    Surface(modifier = modifier, color = background, shape = CrudStyles.ItemCardShape) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("$count", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = color)
            Text(label, fontSize = 11.sp, color = CrudColors.TextSecondary, maxLines = 1)
        }
    }
}

@Composable
private fun LowStockAlertCard(alert: LowStockAlert) {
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        alert.productName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = CrudColors.TextPrimary
                    )
                    Text(
                        alert.sku,
                        fontSize = 12.sp,
                        color = CrudColors.TextSecondary
                    )
                }
                Surface(
                    color = if (alert.totalStock == 0) 
                        CrudColors.DangerAction.copy(alpha = 0.1f)
                    else 
                        CrudColors.WarnBg,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        if (alert.totalStock == 0) "Hết hàng" else "Tồn thấp",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        color = if (alert.totalStock == 0) 
                            CrudColors.DangerAction 
                        else 
                            CrudColors.WarnText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Divider(color = CrudColors.BorderColor)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Tồn hiện tại", fontSize = 11.sp, color = CrudColors.TextSecondary)
                    Text(
                        "${alert.totalStock} ${alert.unit}",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = if (alert.totalStock == 0) CrudColors.DangerAction else CrudColors.TextPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Tồn tối thiểu", fontSize = 11.sp, color = CrudColors.TextSecondary)
                    Text(
                        "${alert.minStock} ${alert.unit}",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Số lượng thiếu", fontSize = 11.sp, color = CrudColors.TextSecondary)
                    Text(
                        "${alert.missingQuantity} ${alert.unit}",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = CrudColors.WarnText
                    )
                }
            }

            // Show supplier info for ordering
            alert.supplierName?.let { supplier ->
                Text(
                    "Nhà cung cấp: $supplier",
                    fontSize = 12.sp,
                    color = CrudColors.TextSecondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CrudColors.WarnBg.copy(alpha = 0.3f))
                        .padding(8.dp)
                )
            }
        }
    }
}

@Composable
private fun OverStockAlertCard(alert: OverStockAlert) {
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        alert.productName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = CrudColors.TextPrimary
                    )
                    Text(
                        alert.sku,
                        fontSize = 12.sp,
                        color = CrudColors.TextSecondary
                    )
                }

                Surface(
                    color = CrudColors.Primary.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        "Vượt mức",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        color = CrudColors.Primary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Divider(color = CrudColors.BorderColor)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Tồn hiện tại", fontSize = 11.sp, color = CrudColors.TextSecondary)
                    Text(
                        "${alert.totalStock} ${alert.unit}",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = CrudColors.Primary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Tồn tối đa", fontSize = 11.sp, color = CrudColors.TextSecondary)
                    Text(
                        "${alert.maxStock} ${alert.unit}",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Số lượng vượt", fontSize = 11.sp, color = CrudColors.TextSecondary)
                    Text(
                        "${alert.excessQuantity} ${alert.unit}",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = CrudColors.Primary
                    )
                }
            }

            // Show excess percentage if available
            alert.excessPercent?.let { percent ->
                Text(
                    "Vượt mức: $percent%",
                    fontSize = 12.sp,
                    color = CrudColors.TextSecondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CrudColors.Primary.copy(alpha = 0.1f))
                        .padding(8.dp)
                )
            }
        }
    }
}

@Composable
private fun ExpiryAlertCard(item: com.sis.android.data.model.InventoryExpiryAlertItem) {
    val (badgeBg, badgeText, label) = when (item.alertLevel) {
        "CRITICAL" -> Triple(Color(0xFFFFEBEE), Color(0xFFC62828), "🔴 Rất gấp (${item.daysRemaining} ngày)")
        "WARNING" -> Triple(Color(0xFFFFF3E0), Color(0xFFE65100), "🟠 Cảnh báo (${item.daysRemaining} ngày)")
        else -> Triple(Color(0xFFFFFDE7), Color(0xFFF57F17), "🟡 Chú ý (${item.daysRemaining} ngày)")
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.dp, CrudColors.BorderColor),
        shape = CrudStyles.CardShape
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.productName, fontWeight = FontWeight.Bold, color = CrudColors.TextPrimary, fontSize = 15.sp)
                    Text("${item.sku} · Lô ${item.batchCode} · ${item.warehouseName}", color = CrudColors.TextSecondary, fontSize = 12.sp)
                }
                Surface(color = badgeBg, shape = RoundedCornerShape(50)) {
                    Text(label, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp), color = badgeText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Text("Tồn kho: ${item.stockQuantity.toPlainString()} ${item.unit} · Hạn dùng: ${item.expiryDate}", color = CrudColors.TextSecondary, fontSize = 12.sp)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AlertFilterBottomSheet(
    categories: List<CategoryOption>,
    suppliers: List<SupplierOption>,
    initialKeyword: String,
    initialCategoryId: Long?,
    initialSupplierId: Long?,
    onApply: (keyword: String, categoryId: Long?, supplierId: Long?) -> Unit,
    onDismiss: () -> Unit
) {
    var keyword by remember { mutableStateOf(initialKeyword) }
    var categoryId by remember { mutableStateOf(initialCategoryId) }
    var supplierId by remember { mutableStateOf(initialSupplierId) }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color.White) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Lọc cảnh báo", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            OutlinedTextField(
                value = keyword,
                onValueChange = { keyword = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("SKU hoặc tên sản phẩm") },
                singleLine = true,
                shape = com.sis.android.ui.theme.style.CrudStyles.InputShape
            )
            AlertFilterDropdown(
                label = "Danh mục",
                selectedId = categoryId,
                allLabel = "Tất cả danh mục",
                options = categories,
                id = { it.categoryId },
                name = { it.categoryName },
                onSelect = { categoryId = it }
            )
            AlertFilterDropdown(
                label = "Nhà cung cấp",
                selectedId = supplierId,
                allLabel = "Tất cả nhà cung cấp",
                options = suppliers,
                id = { it.supplierId },
                name = { it.supplierName },
                onSelect = { supplierId = it }
            )
            Text(
                "Nhà cung cấp chỉ áp dụng cho cảnh báo tồn thấp; cảnh báo vượt mức lọc theo danh mục và từ khóa.",
                color = CrudColors.TextSecondary,
                fontSize = 12.sp
            )
            Button(
                onClick = { onApply(keyword, categoryId, supplierId) },
                modifier = Modifier.fillMaxWidth(),
                shape = com.sis.android.ui.theme.style.CrudStyles.ButtonShape,
                colors = ButtonDefaults.buttonColors(containerColor = CrudColors.Primary)
            ) {
                Text("Áp dụng", color = Color.White)
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> AlertFilterDropdown(
    label: String,
    selectedId: Long?,
    allLabel: String,
    options: List<T>,
    id: (T) -> Long,
    name: (T) -> String,
    onSelect: (Long?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { id(it) == selectedId }?.let(name) ?: allLabel
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded }
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            modifier = Modifier.fillMaxWidth().menuAnchor(),
            shape = com.sis.android.ui.theme.style.CrudStyles.InputShape
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            DropdownMenuItem(
                text = { Text(allLabel) },
                onClick = { onSelect(null); expanded = false }
            )
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(name(option)) },
                    onClick = { onSelect(id(option)); expanded = false }
                )
            }
        }
    }
}
