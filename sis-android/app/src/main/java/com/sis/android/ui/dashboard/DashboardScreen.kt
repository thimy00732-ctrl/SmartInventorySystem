package com.sis.android.ui.dashboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sis.android.data.model.*
import com.sis.android.data.remote.ApiService
import com.sis.android.data.repository.DashboardRepository
import com.sis.android.ui.components.layout.AppHeader
import com.sis.android.ui.theme.Dimens
import com.sis.android.ui.theme.color.CrudColors
import com.sis.android.ui.viewmodel.DashboardDateRange
import com.sis.android.ui.viewmodel.DashboardUiState
import com.sis.android.ui.viewmodel.DashboardViewModel
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale

@Composable
fun DashboardScreen(
    apiService: ApiService,
    isAdmin: Boolean,
    onMenuClick: () -> Unit
) {
    val viewModel: DashboardViewModel = viewModel(
        factory = DashboardViewModelFactory(DashboardRepository(apiService))
    )
    val uiState by viewModel.uiState.collectAsState()
    val warehouseId by viewModel.warehouseId.collectAsState()
    val categoryId by viewModel.categoryId.collectAsState()
    val dateRange by viewModel.dateRange.collectAsState()

    Scaffold(
        containerColor = CrudColors.LightGreenBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            AppHeader(
                title = "Tổng quan kho hàng",
                subtitle = "Theo dõi tồn kho và biến động trong toàn hệ thống",
                actions = {
                    IconButton(onClick = onMenuClick) {
                        Icon(Icons.Default.Menu, contentDescription = "Mở menu", tint = Color.White)
                    }
                    IconButton(onClick = viewModel::load) {
                        Icon(Icons.Default.Refresh, contentDescription = "Làm mới", tint = Color.White)
                    }
                }
            )

            when (val state = uiState) {
                DashboardUiState.Loading -> Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = CrudColors.Primary)
                }

                is DashboardUiState.Error -> DashboardError(
                    message = state.message,
                    onRetry = viewModel::load
                )

                is DashboardUiState.Success -> DashboardContent(
                    data = state.data,
                    isAdmin = isAdmin,
                    warehouseId = warehouseId,
                    categoryId = categoryId,
                    dateRange = dateRange,
                    onWarehouseSelected = viewModel::selectWarehouse,
                    onCategorySelected = viewModel::selectCategory,
                    onDateRangeSelected = viewModel::selectDateRange
                )
            }
        }
    }
}

@Composable
internal fun DashboardContent(
    data: DashboardResponse,
    isAdmin: Boolean,
    warehouseId: Long?,
    categoryId: Long?,
    dateRange: DashboardDateRange,
    onWarehouseSelected: (Long?) -> Unit,
    onCategorySelected: (Long?) -> Unit,
    onDateRangeSelected: (DashboardDateRange) -> Unit
) {
    var selectedAlertTab by remember { mutableIntStateOf(0) }
    var movementMode by remember { mutableIntStateOf(0) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("dashboard-list"),
        contentPadding = PaddingValues(Dimens.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            FilterRow(
                data = data.filters,
                warehouseId = warehouseId,
                categoryId = categoryId,
                dateRange = dateRange,
                onWarehouseSelected = onWarehouseSelected,
                onCategorySelected = onCategorySelected,
                onDateRangeSelected = onDateRangeSelected
            )
        }

        item {
            Text(
                "Cập nhật: ${formatUpdatedAt(data.updatedAt)}",
                color = CrudColors.TextSecondary,
                fontSize = 12.sp
            )
        }

        item {
            val cards = buildList {
                add(
                    KpiCardData(
                        "Sản phẩm đang kinh doanh",
                        data.productStatistics.activeProductCount.toString(),
                        "${data.productStatistics.inventoryProductCount} SKU có tồn trong phạm vi lọc",
                        Icons.Default.Inventory2,
                        CrudColors.Primary
                    )
                )
                if (isAdmin && data.inventoryValue != null) {
                    add(KpiCardData("Giá trị tồn kho", formatCurrency(data.inventoryValue.totalValue), "Theo giá vốn hiện tại", Icons.Default.Payments, CrudColors.Primary))
                }
                add(KpiCardData("Hàng sắp hết", data.kpis.lowStockCount.toString(), "Theo từng kho", Icons.Default.WarningAmber, CrudColors.WarnText))
                add(KpiCardData("Hàng vượt mức", data.kpis.overStockCount.toString(), "Nguy cơ ứ đọng vốn", Icons.Default.TrendingUp, CrudColors.WarnText))
                add(
                    KpiCardData(
                        "Hàng cận hạn",
                        "${data.kpis.expiringLotCount} lô / ${data.kpis.expiringProductQuantity}",
                        "Trong ${data.kpis.nearExpiryDays} ngày · Đã hết hạn ${data.kpis.expiredLotCount} lô / ${data.kpis.expiredProductQuantity}",
                        Icons.Default.Schedule,
                        CrudColors.WarnText
                    )
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                cards.chunked(2).forEach { row ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        row.forEach { card ->
                            KpiCard(card, Modifier.weight(1f))
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        item {
            Column(
                Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DashboardCard(
                    title = "Nhập / Xuất kho",
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TransactionStatisticsSummary(data.transactionStatistics)
                    TabRow(
                        selectedTabIndex = movementMode,
                        containerColor = Color.White,
                        contentColor = CrudColors.Primary
                    ) {
                        Tab(movementMode == 0, { movementMode = 0 }, text = { Text("Theo thời gian") })
                        Tab(movementMode == 1, { movementMode = 1 }, text = { Text("Theo kho") })
                    }
                    if (movementMode == 0) {
                        MovementChart(data.movementSeries)
                    } else {
                        WarehouseMovementChart(data.warehouseMovementSeries)
                    }
                }
                DashboardCard(
                    title = "Top sản phẩm biến động",
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TopMovingProducts(data.topMovingProducts)
                }
            }
        }

        item {
            DashboardCard(title = "Cảnh báo chi tiết") {
                TabRow(
                    selectedTabIndex = selectedAlertTab,
                    containerColor = Color.White,
                    contentColor = CrudColors.Primary
                ) {
                    Tab(selectedAlertTab == 0, { selectedAlertTab = 0 }, text = { Text("Sắp hết") })
                    Tab(selectedAlertTab == 1, { selectedAlertTab = 1 }, text = { Text("Vượt mức") })
                    Tab(selectedAlertTab == 2, { selectedAlertTab = 2 }, text = { Text("Cận hạn") })
                }
                when (selectedAlertTab) {
                    0 -> LowStockTable(data.lowStockProducts)
                    1 -> OverStockTable(data.overStockProducts, isAdmin)
                    2 -> ExpiringLotsTable(data.expiringLots)
                }
            }
        }
    }
}

@Composable
private fun FilterRow(
    data: DashboardFilters,
    warehouseId: Long?,
    categoryId: Long?,
    dateRange: DashboardDateRange,
    onWarehouseSelected: (Long?) -> Unit,
    onCategorySelected: (Long?) -> Unit,
    onDateRangeSelected: (DashboardDateRange) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DashboardDropdown(
                label = "Kho",
                options = data.warehouses.map { it.warehouseId to it.warehouseName },
                selectedId = warehouseId,
                onSelected = onWarehouseSelected,
                modifier = Modifier.weight(1f)
            )
            DashboardDropdown(
                label = "Danh mục",
                options = data.categories.map { it.categoryId to it.categoryName },
                selectedId = categoryId,
                onSelected = onCategorySelected,
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DashboardDateRange.entries.forEach { range ->
                FilterChip(
                    selected = range == dateRange,
                    onClick = { onDateRangeSelected(range) },
                    label = { Text(range.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CrudColors.PrimaryContainer,
                        selectedLabelColor = CrudColors.Primary
                    )
                )
            }
        }
    }
}

@Composable
private fun DashboardDropdown(
    label: String,
    options: List<Pair<Long, String>>,
    selectedId: Long?,
    onSelected: (Long?) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.first == selectedId }?.second ?: "Tất cả $label"

    Box(modifier) {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(selectedLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("Tất cả $label") },
                onClick = { onSelected(null); expanded = false }
            )
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.second) },
                    onClick = { onSelected(option.first); expanded = false }
                )
            }
        }
    }
}

private data class KpiCardData(
    val title: String,
    val value: String,
    val subtitle: String,
    val icon: ImageVector,
    val color: Color
)

@Composable
private fun KpiCard(data: KpiCardData, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(data.icon, null, tint = data.color)
            Text(data.value, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = CrudColors.TextPrimary)
            Text(data.title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Text(data.subtitle, color = CrudColors.TextSecondary, fontSize = 11.sp)
        }
    }
}

@Composable
private fun DashboardCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, fontWeight = FontWeight.Bold, color = CrudColors.TextPrimary)
            content()
        }
    }
}

@Composable
private fun TransactionStatisticsSummary(statistics: DashboardTransactionStatistics) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Nhập ${statistics.importSlipCount} phiếu · ${statistics.importQuantity} sản phẩm")
        Text("Xuất ${statistics.exportSlipCount} phiếu · ${statistics.exportQuantity} sản phẩm")
    }
}

@Composable
private fun MovementChart(series: List<DashboardMovementPoint>) {
    if (series.isEmpty()) {
        EmptyMessage("Chưa có giao dịch nhập/xuất trong kỳ.")
        return
    }

    val max = dashboardChartMaximum(series)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Legend(Color(0xFF2D5A00), "Nhập")
            Legend(Color(0xFFC26A00), "Xuất")
        }
        Canvas(Modifier.fillMaxWidth().height(180.dp)) {
            val barWidth = size.width / (series.size * 2.6f)
            val gap = barWidth * 0.35f
            series.forEachIndexed { index, point ->
                val x = index * (barWidth * 2 + gap) + gap
                val importHeight = size.height * point.importQuantity / max
                val exportHeight = size.height * point.exportQuantity / max
                drawRoundRect(
                    color = Color(0xFF2D5A00),
                    topLeft = Offset(x, size.height - importHeight),
                    size = Size(barWidth, importHeight),
                    cornerRadius = CornerRadius(4.dp.toPx())
                )
                drawRoundRect(
                    color = Color(0xFFC26A00),
                    topLeft = Offset(x + barWidth + gap, size.height - exportHeight),
                    size = Size(barWidth, exportHeight),
                    cornerRadius = CornerRadius(4.dp.toPx())
                )
            }
        }
        Text(
            "${series.first().date} → ${series.last().date}",
            color = CrudColors.TextSecondary,
            fontSize = 11.sp
        )
    }
}

@Composable
private fun WarehouseMovementChart(rows: List<DashboardWarehouseMovement>) {
    if (rows.isEmpty()) {
        EmptyMessage("Chưa có dữ liệu nhập/xuất theo kho.")
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(row.warehouseName, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Nhập ${row.importQuantity}", color = CrudColors.Primary, fontSize = 12.sp)
                    Text("Xuất ${row.exportQuantity}", color = CrudColors.WarnText, fontSize = 12.sp)
                }
                HorizontalDivider(color = CrudColors.BorderColor)
            }
        }
    }
}

@Composable
private fun Legend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(10.dp).background(color, RoundedCornerShape(2.dp)))
        Text(label, fontSize = 12.sp)
    }
}

@Composable
private fun TopMovingProducts(products: List<DashboardTopMovingProduct>) {
    if (products.isEmpty()) {
        EmptyMessage("Chưa có sản phẩm biến động.")
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        products.forEachIndexed { index, product ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("${index + 1}", fontWeight = FontWeight.Bold, color = CrudColors.Primary)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(product.sku, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    Text(product.productName, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(
                    "Tổng ${product.totalQuantity} · +${product.importQuantity} / -${product.exportQuantity}",
                    fontSize = 11.sp
                )
            }
            HorizontalDivider(color = CrudColors.BorderColor)
        }
    }
}

@Composable
private fun LowStockTable(products: List<DashboardLowStockProduct>) {
    if (products.isEmpty()) {
        EmptyMessage("Không có sản phẩm sắp hết.")
        return
    }
    products.forEach { product ->
        AlertRow(
            sku = product.sku,
            name = product.productName,
            location = product.warehouseName,
            values = "Tồn ${product.stockQuantity} · Khả dụng ${product.availableQuantity} · Min ${product.minStock}",
            warning = "Thiếu ${product.shortageQuantity}"
        )
    }
}

@Composable
private fun OverStockTable(products: List<DashboardOverStockProduct>, isAdmin: Boolean) {
    if (products.isEmpty()) {
        EmptyMessage("Không có sản phẩm vượt mức.")
        return
    }
    products.forEach { product ->
        AlertRow(
            sku = product.sku,
            name = product.productName,
            location = product.warehouseName,
            values = "Tồn ${product.stockQuantity} · Max ${product.maxStock}",
            warning = buildString {
                append("Vượt ${product.excessQuantity}")
                if (isAdmin && product.stockValue != null) {
                    append(" · ")
                    append(formatCurrency(product.stockValue))
                }
            }
        )
    }
}

@Composable
private fun ExpiringLotsTable(lots: List<DashboardExpiringLot>) {
    if (lots.isEmpty()) {
        EmptyMessage("Không có lô cận hạn hoặc đã hết hạn.")
        return
    }
    lots.forEach { lot ->
        val expired = lot.status == "EXPIRED"
        AlertRow(
            sku = lot.batchCode.ifBlank { "Không theo lô" },
            name = "${lot.sku} · ${lot.productName}",
            location = lot.warehouseName,
            values = "HSD ${lot.expiryDate} · Tồn ${lot.stockQuantity} · Khả dụng ${lot.availableQuantity}",
            warning = if (expired) {
                "Đã hết hạn ${-lot.daysUntilExpiry} ngày"
            } else {
                "Sắp hết hạn · còn ${lot.daysUntilExpiry} ngày"
            },
            danger = expired
        )
    }
}

@Composable
private fun AlertRow(
    sku: String,
    name: String,
    location: String,
    values: String,
    warning: String,
    danger: Boolean = false
) {
    Card(colors = CardDefaults.cardColors(containerColor = CrudColors.SurfaceBackground)) {
        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(sku, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Text(name, fontWeight = FontWeight.SemiBold)
            Text(location, color = CrudColors.TextSecondary, fontSize = 12.sp)
            Text(values, fontSize = 12.sp)
            Text(
                warning,
                color = if (danger) CrudColors.DangerAction else CrudColors.WarnText,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun DashboardError(message: String, onRetry: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(message, color = CrudColors.DangerAction)
            Button(onClick = onRetry, colors = ButtonDefaults.buttonColors(containerColor = CrudColors.Primary)) {
                Text("Thử lại")
            }
        }
    }
}

@Composable
private fun EmptyMessage(message: String) {
    Text(message, color = CrudColors.TextSecondary, modifier = Modifier.padding(12.dp))
}

private fun formatCurrency(value: BigDecimal): String =
    NumberFormat.getCurrencyInstance(Locale("vi", "VN")).format(value)

private fun formatUpdatedAt(value: String): String =
    value.replace('T', ' ').take(19)

internal fun dashboardChartMaximum(series: List<DashboardMovementPoint>): Int =
    series.maxOfOrNull { maxOf(it.importQuantity, it.exportQuantity) }?.coerceAtLeast(1) ?: 1

class DashboardViewModelFactory(
    private val repository: DashboardRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(DashboardViewModel::class.java)) {
            return DashboardViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
