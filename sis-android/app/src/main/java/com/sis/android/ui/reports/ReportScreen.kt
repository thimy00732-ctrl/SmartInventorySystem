package com.sis.android.ui.reports

import android.content.ContentValues
import android.content.Context
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sis.android.data.model.report.*
import com.sis.android.data.remote.RetrofitClient
import com.sis.android.data.session.SessionManager
import com.sis.android.ui.components.layout.AppHeader
import com.sis.android.ui.theme.Dimens
import com.sis.android.ui.theme.color.CrudColors
import com.sis.android.ui.theme.style.CrudStyles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeParseException
import java.time.format.DateTimeFormatter

private data class ReportTypeOption(val key: String, val title: String)
private data class NamedOption(val id: Long, val label: String)
private data class NamedStringOption(val value: String, val label: String)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportScreen(
    onBackClick: () -> Unit,
    initialReportType: String? = null,
    isAdmin: Boolean = false,
    refreshKey: Int = 0
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val api = RetrofitClient.apiService
    val reportTypes = listOf(
        ReportTypeOption("inventory-summary", "Tồn kho tổng hợp"),
        ReportTypeOption("imports", "Chi tiết nhập kho"),
        ReportTypeOption("exports", "Chi tiết xuất kho"),
        ReportTypeOption("inventory-movements", "Biến động kho"),
        ReportTypeOption("expiring-inventory", "Hàng cận hạn"),
        ReportTypeOption("stocktake-discrepancies", "Chênh lệch kiểm kê")
    ).filter { isAdmin || it.key != "stocktake-discrepancies" }
    var selectedType by remember(initialReportType, isAdmin) {
        mutableStateOf(reportTypes.find { it.key == initialReportType } ?: reportTypes.first())
    }
    var page by remember { mutableStateOf(1) }
    var pageSize by remember { mutableIntStateOf(10) }
    var totalItems by remember { mutableLongStateOf(0) }
    var totalPages by remember { mutableIntStateOf(0) }
    var rows by remember { mutableStateOf<List<Any>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var warehouseId by remember { mutableStateOf("") }
    var productId by remember { mutableStateOf("") }
    var categoryId by remember { mutableStateOf("") }
    var supplierId by remember { mutableStateOf("") }
    var userId by remember { mutableStateOf("") }
    var fromDate by remember { mutableStateOf("") }
    var toDate by remember { mutableStateOf("") }
    var batchCode by remember { mutableStateOf("") }
    var transactionType by remember { mutableStateOf("") }
    var transactionSubtype by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var expiryFrom by remember { mutableStateOf("") }
    var expiryTo by remember { mutableStateOf("") }
    var expiringDays by remember { mutableStateOf("") }
    var showFilters by remember { mutableStateOf(true) }
    var warehouseOptions by remember { mutableStateOf<List<NamedOption>>(emptyList()) }
    var productOptions by remember { mutableStateOf<List<NamedOption>>(emptyList()) }
    var categoryOptions by remember { mutableStateOf<List<NamedOption>>(emptyList()) }
    var supplierOptions by remember { mutableStateOf<List<NamedOption>>(emptyList()) }
    var warehouseExpanded by remember { mutableStateOf(false) }
    var productExpanded by remember { mutableStateOf(false) }
    var categoryExpanded by remember { mutableStateOf(false) }
    var supplierExpanded by remember { mutableStateOf(false) }
    var userExpanded by remember { mutableStateOf(false) }
    var batchExpanded by remember { mutableStateOf(false) }
    var statusExpanded by remember { mutableStateOf(false) }
    var transactionTypeExpanded by remember { mutableStateOf(false) }
    var transactionSubtypeExpanded by remember { mutableStateOf(false) }
    var userOptions by remember { mutableStateOf<List<NamedOption>>(emptyList()) }
    var batchOptions by remember { mutableStateOf<List<NamedStringOption>>(emptyList()) }

    fun buildFilters(): Map<String, Any?> = buildMap {
        if (warehouseId.isNotBlank()) put("warehouseId", warehouseId.trim())
        if (productId.isNotBlank()) put("productId", productId.trim())
        if (categoryId.isNotBlank()) put("categoryId", categoryId.trim())
        if (supplierId.isNotBlank()) put("supplierId", supplierId.trim())
        if (userId.isNotBlank()) put("userId", userId.trim())
        if (fromDate.isNotBlank()) put("fromDate", fromDate.trim())
        if (toDate.isNotBlank()) put("toDate", toDate.trim())
        if (batchCode.isNotBlank()) put("batchCode", batchCode.trim())
        if (transactionType.isNotBlank()) put("transactionType", transactionType.trim())
        if (transactionSubtype.isNotBlank()) put("transactionSubtype", transactionSubtype.trim())
        if (status.isNotBlank()) put("status", status.trim())
        if (expiryFrom.isNotBlank()) put("expiryFrom", expiryFrom.trim())
        if (expiryTo.isNotBlank()) put("expiryTo", expiryTo.trim())
        if (expiringDays.isNotBlank()) put("expiringDays", expiringDays.trim())
    }

    suspend fun loadData(targetPage: Int = page) {
        isLoading = true
        message = null
        try {
            val filters = buildFilters()
            when (selectedType.key) {
                "imports" -> api.getImportReport(filters, targetPage, pageSize).let {
                    rows = it.items
                    totalItems = it.totalItems
                    totalPages = it.totalPages
                }

                "exports" -> api.getExportReport(filters, targetPage, pageSize).let {
                    rows = it.items
                    totalItems = it.totalItems
                    totalPages = it.totalPages
                }
                "inventory-movements" -> api.getInventoryMovementReport(filters, targetPage, pageSize).let {
                    rows = it.items
                    totalItems = it.totalItems
                    totalPages = it.totalPages
                }
                "expiring-inventory" -> api.getExpiringInventoryReport(filters, targetPage, pageSize).let {
                    rows = it.items
                    totalItems = it.totalItems
                    totalPages = it.totalPages
                }
                "stocktake-discrepancies" -> api.getStocktakeReport(filters, targetPage, pageSize).let {
                    rows = it.items
                    totalItems = it.totalItems
                    totalPages = it.totalPages
                }
                else -> api.getInventorySummaryReport(filters, targetPage, pageSize).let {
                    rows = it.items
                    totalItems = it.totalItems
                    totalPages = it.totalPages
                }
            }
            page = targetPage
        } catch (e: retrofit2.HttpException) {
            val error = e.response()?.errorBody()?.string()
            message = if (!error.isNullOrBlank()) error else "Không thể tải dữ liệu báo cáo."
            rows = emptyList()
        } catch (e: Exception) {
            message = e.message ?: "Không thể kết nối máy chủ."
            rows = emptyList()
        } finally {
            isLoading = false
        }
    }

    LaunchedEffect(refreshKey) {
        if (refreshKey > 0) loadData()
    }

    LaunchedEffect(Unit) {
        try {
            val filterResponse = api.getInventoryFilterOptions()
            if (filterResponse.isSuccessful) {
                filterResponse.body()?.let { options ->
                    warehouseOptions = options.warehouses.map {
                        NamedOption(it.warehouseId, it.warehouseName)
                    }
                    categoryOptions = options.categories.map {
                        NamedOption(it.categoryId, it.categoryName)
                    }
                    supplierOptions = options.suppliers.map {
                        NamedOption(it.supplierId, it.supplierName)
                    }
                }
            }
            val allProducts = mutableListOf<NamedOption>()
            var productPage = 1
            var productTotalPages = 1
            do {
                val productResponse = api.getProducts(page = productPage, size = 100)
                allProducts += productResponse.items.map {
                    NamedOption(it.productId, "${it.productName} (${it.sku})")
                }
                productTotalPages = productResponse.totalPages
                productPage++
            } while (productPage <= productTotalPages)
            productOptions = allProducts
            val batchResponse = api.getReportFilterOptions()
            if (batchResponse.isSuccessful) {
                batchOptions = batchResponse.body().orEmpty().map {
                    NamedStringOption(it, it)
                }
            }
            val token = SessionManager(context).getAccessToken()
            if (!token.isNullOrBlank()) {
                val userResponse = api.getUsers("Bearer $token", limit = 1000, offset = 0)
                if (userResponse.isSuccessful) {
                    userOptions = userResponse.body()?.staff.orEmpty()
                        .mapNotNull { user ->
                            user.fullName?.takeIf { it.isNotBlank() }?.let {
                                NamedOption(user.userId.toLong(), it)
                            }
                        }
                }
            }
        } catch (_: Exception) {
            message = "Không thể tải danh sách lựa chọn bộ lọc."
        }
    }

    fun export(format: String) {
        scope.launch {
            isLoading = true
            message = null
            try {
                val response = if (format == "excel") {
                    api.exportReportExcel(selectedType.key, buildFilters())
                } else {
                    api.exportReportPdf(selectedType.key, buildFilters())
                }
                if (!response.isSuccessful) {
                    message = "Xuất báo cáo thất bại (${response.code()})."
                    return@launch
                }
                val body = response.body()
                if (body == null) {
                    message = "Máy chủ không trả về nội dung file."
                    return@launch
                }
                val extension = if (format == "excel") "xlsx" else "pdf"
                val mimeType = if (format == "excel") {
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                } else "application/pdf"
                val timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
                val fileName = "${selectedType.key}-${timestamp}.${extension}"
                val saved = saveDownload(context, fileName, mimeType, body.bytes())
                message = if (saved) "Đã lưu file $fileName vào thư mục Downloads" else "Không thể lưu file."
            } catch (e: Exception) {
                message = e.message ?: "Không thể xuất báo cáo."
            } finally {
                isLoading = false
            }
        }
    }

    Scaffold(
        containerColor = CrudColors.LightGreenBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            AppHeader(
                title = "Báo cáo kho",
                subtitle = "Lọc, xem và xuất dữ liệu",
                onBack = onBackClick,
                actions = {
                    IconButton(onClick = { showFilters = !showFilters }) {
                        Icon(Icons.Default.Assessment, contentDescription = "Bộ lọc", tint = Color.White)
                    }
                }
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = Dimens.ScreenPadding, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CrudStyles.CardShape,
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            reportTypes.forEach { option ->
                                val selected = selectedType.key == option.key
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        selectedType = option
                                        page = 1
                                        rows = emptyList()
                                    },
                                    label = { Text(option.title, fontSize = 12.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CrudColors.Primary,
                                        selectedLabelColor = Color.White,
                                        containerColor = CrudColors.SurfaceBackground,
                                        labelColor = CrudColors.TextPrimary
                                    )
                                )
                            }
                        }

                        if (showFilters) {
                            Column(
                                modifier = Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterRow(
                                    left = {
                                        NamedDropdown(
                                            label = "Kho",
                                            selectedId = warehouseId,
                                            options = warehouseOptions,
                                            expanded = warehouseExpanded,
                                            onExpandedChange = { warehouseExpanded = it },
                                            onSelect = { warehouseId = it }
                                        )
                                    },
                                    right = {
                                        NamedDropdown(
                                            label = "Sản phẩm",
                                            selectedId = productId,
                                            options = productOptions,
                                            expanded = productExpanded,
                                            onExpandedChange = { productExpanded = it },
                                            onSelect = { productId = it }
                                        )
                                    }
                                )
                                FilterRow(
                                    left = {
                                        NamedDropdown(
                                            label = "Danh mục",
                                            selectedId = categoryId,
                                            options = categoryOptions,
                                            expanded = categoryExpanded,
                                            onExpandedChange = { categoryExpanded = it },
                                            onSelect = { categoryId = it }
                                        )
                                    },
                                    right = {
                                        NamedDropdown(
                                            label = "Nhà cung cấp",
                                            selectedId = supplierId,
                                            options = supplierOptions,
                                            expanded = supplierExpanded,
                                            onExpandedChange = { supplierExpanded = it },
                                            onSelect = { supplierId = it }
                                        )
                                    }
                                )
                                FilterRow(
                                    left = { ReportDatePickerField("Từ ngày", fromDate) { fromDate = it } },
                                    right = { ReportDatePickerField("Đến ngày", toDate) { toDate = it } }
                                )
                                NamedDropdown(
                                    label = "Người dùng",
                                    selectedId = userId,
                                    options = userOptions,
                                    expanded = userExpanded,
                                    onExpandedChange = { userExpanded = it },
                                    onSelect = { userId = it },
                                    enabled = selectedType.key in setOf(
                                        "imports", "exports", "inventory-movements", "stocktake-discrepancies"
                                    )
                                )
                                Text(
                                    "Người dùng chỉ áp dụng cho nhập/xuất/biến động/kiểm kê; lọc theo người tạo phiếu.",
                                    color = CrudColors.TextSecondary,
                                    fontSize = 11.sp
                                )
                                FilterRow(
                                    left = {
                                        StringDropdown(
                                            label = "Mã lô",
                                            selectedValue = batchCode,
                                            options = batchOptions,
                                            expanded = batchExpanded,
                                            onExpandedChange = { batchExpanded = it },
                                            onSelect = { batchCode = it }
                                        )
                                    },
                                    right = {
                                        StringDropdown(
                                            label = "Trạng thái",
                                            selectedValue = status,
                                            options = listOf(
                                                NamedStringOption("COMPLETED", "Hoàn tất"),
                                                NamedStringOption("APPROVED", "Đã duyệt"),
                                                NamedStringOption("PENDING", "Chờ duyệt"),
                                                NamedStringOption("DRAFT", "Nháp"),
                                                NamedStringOption("REJECTED", "Từ chối"),
                                                NamedStringOption("CANCELLED", "Đã hủy")
                                            ),
                                            expanded = statusExpanded,
                                            onExpandedChange = { statusExpanded = it },
                                            onSelect = { status = it }
                                        )
                                    }
                                )
                                FilterRow(
                                    left = {
                                        StringDropdown(
                                            label = "Loại giao dịch",
                                            selectedValue = transactionType,
                                            options = listOf(
                                                NamedStringOption("IMPORT", "Nhập kho"),
                                                NamedStringOption("EXPORT", "Xuất kho"),
                                                NamedStringOption("TRANSFER", "Chuyển kho"),
                                                NamedStringOption("STOCKTAKE", "Kiểm kê"),
                                                NamedStringOption("ADJUSTMENT", "Điều chỉnh")
                                            ),
                                            expanded = transactionTypeExpanded,
                                            onExpandedChange = { transactionTypeExpanded = it },
                                            onSelect = { transactionType = it }
                                        )
                                    },
                                    right = {
                                        StringDropdown(
                                            label = "Loại chi tiết",
                                            selectedValue = transactionSubtype,
                                            options = listOf(
                                                NamedStringOption("PURCHASE", "Mua hàng"),
                                                NamedStringOption("SALE", "Bán hàng"),
                                                NamedStringOption("DISPOSAL", "Hủy hàng"),
                                                NamedStringOption("INTERNAL", "Xuất nội bộ"),
                                                NamedStringOption("COUNT", "Kiểm đếm"),
                                                NamedStringOption("SURPLUS", "Thừa kho"),
                                                NamedStringOption("SHORTAGE", "Thiếu kho"),
                                                NamedStringOption("DAMAGE", "Hàng hỏng"),
                                                NamedStringOption("OTHER", "Khác")
                                            ),
                                            expanded = transactionSubtypeExpanded,
                                            onExpandedChange = { transactionSubtypeExpanded = it },
                                            onSelect = { transactionSubtype = it }
                                        )
                                    }
                                )
                                FilterRow(
                                    left = { ReportDatePickerField("Hạn từ", expiryFrom) { expiryFrom = it } },
                                    right = { ReportDatePickerField("Hạn đến", expiryTo) { expiryTo = it } }
                                )
                                ReportTextField("Số ngày cận hạn", expiringDays) { expiringDays = it }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { scope.launch { loadData(1) } },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = CrudColors.Primary),
                                shape = CrudStyles.ButtonShape
                            ) {
                                Text("Áp dụng", color = Color.White)
                            }
                            OutlinedButton(onClick = { export("excel") }, enabled = !isLoading) {
                                Icon(Icons.Default.TableView, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Excel")
                            }
                            OutlinedButton(onClick = { export("pdf") }, enabled = !isLoading) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("PDF")
                            }
                        }
                    }
                }

                message?.let {
                    Text(
                        text = it,
                        modifier = Modifier.fillMaxWidth().background(Color.White, CrudStyles.CardShape).padding(10.dp),
                        color = if (it.startsWith("Đã lưu")) CrudColors.OkText else CrudColors.DangerAction,
                        fontSize = 13.sp
                    )
                }

                Card(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    shape = CrudStyles.CardShape,
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    if (isLoading) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = CrudColors.Primary)
                        }
                    } else if (rows.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Chưa có dữ liệu. Chọn bộ lọc và nhấn Áp dụng.", color = CrudColors.TextSecondary)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(rows) { row -> ReportRow(row) }
                        }
                    }
                }

                if (totalPages > 0) {
                    ReportPagination(
                        page = page,
                        totalPages = totalPages,
                        totalItems = totalItems,
                        onPrevious = { if (page > 1) scope.launch { loadData(page - 1) } },
                        onNext = { if (page < totalPages) scope.launch { loadData(page + 1) } }
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterRow(left: @Composable () -> Unit, right: @Composable () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f)) { left() }
        Box(Modifier.weight(1f)) { right() }
    }
}

@Composable
private fun ReportTextField(label: String, value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 12.sp) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        shape = CrudStyles.InputShape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = CrudColors.Primary,
            focusedLabelColor = CrudColors.Primary
        )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NamedDropdown(
    label: String,
    selectedId: String,
    options: List<NamedOption>,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSelect: (String) -> Unit,
    enabled: Boolean = true
) {
    val selectedLabel = options.firstOrNull { it.id.toString() == selectedId }?.label ?: "Tất cả"
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { if (enabled) onExpandedChange(it) }
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text(label, fontSize = 12.sp) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.fillMaxWidth().menuAnchor(),
            enabled = enabled,
            shape = CrudStyles.InputShape,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = CrudColors.Primary,
                focusedLabelColor = CrudColors.Primary
            )
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { onExpandedChange(false) }) {
            DropdownMenuItem(
                text = { Text("Tất cả") },
                onClick = { onSelect(""); onExpandedChange(false) }
            )
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label) },
                    onClick = { onSelect(option.id.toString()); onExpandedChange(false) }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StringDropdown(
    label: String,
    selectedValue: String,
    options: List<NamedStringOption>,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSelect: (String) -> Unit
) {
    val selectedLabel = options.firstOrNull { it.value == selectedValue }?.label ?: "Tất cả"
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = onExpandedChange) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text(label, fontSize = 12.sp) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.fillMaxWidth().menuAnchor(),
            shape = CrudStyles.InputShape,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = CrudColors.Primary,
                focusedLabelColor = CrudColors.Primary
            )
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { onExpandedChange(false) }) {
            DropdownMenuItem(
                text = { Text("Tất cả") },
                onClick = { onSelect(""); onExpandedChange(false) }
            )
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label) },
                    onClick = { onSelect(option.value); onExpandedChange(false) }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReportDatePickerField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit
) {
    var showPicker by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value.toReportDateDisplay(),
        onValueChange = {},
        readOnly = true,
        label = { Text(label, fontSize = 12.sp) },
        trailingIcon = {
            if (value.isBlank()) {
                IconButton(onClick = { showPicker = true }) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = "Chọn $label")
                }
            } else {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(Icons.Default.Close, contentDescription = "Xóa $label")
                }
            }
        },
        modifier = Modifier.fillMaxWidth().clickable { showPicker = true },
        singleLine = true,
        shape = CrudStyles.InputShape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = CrudColors.Primary,
            unfocusedBorderColor = CrudColors.BorderColor,
            focusedContainerColor = Color.White,
            unfocusedContainerColor = Color.White
        )
    )
    if (showPicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = value.toReportDatePickerMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            onValueChange(
                                Instant.ofEpochMilli(millis)
                                    .atZone(ZoneOffset.UTC)
                                    .toLocalDate()
                                    .toString()
                            )
                        }
                        showPicker = false
                    },
                    enabled = pickerState.selectedDateMillis != null
                ) { Text("Chọn") }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) { Text("Hủy") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

private fun String.toReportDatePickerMillis(): Long? = try {
    LocalDate.parse(this).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
} catch (_: DateTimeParseException) {
    null
}

private fun String.toReportDateDisplay(): String = try {
    LocalDate.parse(this).format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
} catch (_: DateTimeParseException) {
    this
}

@Composable
private fun ReportRow(row: Any) {
    val fields = when (row) {
        is InventorySummaryRow -> listOf(
            "SKU" to row.sku, "Sản phẩm" to row.productName, "Kho" to row.warehouseName,
            "Lô" to row.batchCode, "Tồn đầu" to row.openingStock, "Nhập" to row.totalImport,
            "Xuất" to row.totalExport, "Tồn cuối" to row.closingStock, "Giá trị tồn" to row.inventoryValue
        )
        is ImportReportRow -> listOf(
            "Ngày" to row.completedAt, "Kho" to row.warehouseName,
            "NCC" to row.supplierName, "Sản phẩm" to row.productName, "Lô" to row.batchCode,
            "Số lượng" to row.quantity, "Thành tiền" to row.lineTotal,
            "Người thực hiện" to row.performerName, "Người duyệt" to row.approverName
        )
        is ExportReportRow -> listOf(
            "Ngày" to row.completedAt, "Kho" to row.warehouseName,
            "Loại" to row.exportType?.toVietnameseReportEnum(), "Sản phẩm" to row.productName, "Lô" to row.batchCode,
            "Số lượng" to row.quantity, "Thành tiền" to row.lineTotal,
            "Người thực hiện" to row.performerName, "Người duyệt" to row.approverName
        )
        is InventoryMovementRow -> listOf(
            "Loại" to row.transactionType?.toVietnameseReportEnum(),
            "Chi tiết" to row.transactionSubtype?.toVietnameseReportEnum(),
            "Ngày" to row.completedAt, "Kho" to row.warehouseName, "Sản phẩm" to row.productName,
            "Lô" to row.batchCode, "Tăng" to row.quantityIn, "Giảm" to row.quantityOut,
            "Biến động" to row.netChange, "Người thực hiện" to row.performerName,
            "Người duyệt" to row.approverName
        )
        is ExpiringInventoryRow -> listOf(
            "Kho" to row.warehouseName, "SKU" to row.sku, "Sản phẩm" to row.productName,
            "Lô" to row.batchCode, "Hạn SD" to row.expiryDate, "Tồn" to row.stockQuantity,
            "Giữ chỗ" to row.reservedQuantity, "Khả dụng" to row.availableQuantity,
            "Còn lại" to "${row.daysRemaining} ngày"
        )
        is StocktakeDiscrepancyRow -> listOf(
            "Ngày" to row.checkedAt, "Kho" to row.warehouseName,
            "Sản phẩm" to row.productName, "Lô" to row.batchCode,
            "Hệ thống" to row.systemQuantity, "Thực tế" to row.actualQuantity,
            "Chênh lệch" to row.differenceQuantity,
            "Trạng thái" to row.status?.toVietnameseReportEnum(),
            "Người thực hiện" to row.performerName, "Người duyệt" to row.approverName
        )
        else -> listOf("Dữ liệu" to row.toString())
    }

    Surface(
        shape = CrudStyles.ItemCardShape,
        color = CrudColors.SurfaceBackground,
        border = androidx.compose.foundation.BorderStroke(1.dp, CrudColors.BorderColor)
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            fields.forEach { (label, value) ->
                if (value != null) {
                    Row(Modifier.fillMaxWidth()) {
                        Text("$label:", Modifier.width(90.dp), color = CrudColors.TextSecondary, fontSize = 12.sp)
                        Text(value.toString(), Modifier.weight(1f), color = CrudColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }

                }

            }
        }
    }
}

private fun String.toVietnameseReportEnum(): String = when (this) {
    "IMPORT" -> "Nhập kho"
    "EXPORT" -> "Xuất kho"
    "TRANSFER" -> "Chuyển kho"
    "STOCKTAKE" -> "Kiểm kê"
    "ADJUSTMENT" -> "Điều chỉnh"
    "PURCHASE" -> "Mua hàng"
    "SALE" -> "Bán hàng"
    "DISPOSAL" -> "Hủy hàng"
    "INTERNAL" -> "Xuất nội bộ"
    "COUNT" -> "Kiểm đếm"
    "SURPLUS" -> "Thừa kho"
    "SHORTAGE" -> "Thiếu kho"
    "DAMAGE" -> "Hàng hỏng"
    "OTHER" -> "Khác"
    "COMPLETED" -> "Hoàn tất"
    "APPROVED" -> "Đã duyệt"
    "PENDING" -> "Chờ duyệt"
    "DRAFT" -> "Nháp"
    "REJECTED" -> "Từ chối"
    "CANCELLED" -> "Đã hủy"
    else -> this
}

@Composable
private fun ReportPagination(page: Int, totalPages: Int, totalItems: Long, onPrevious: () -> Unit, onNext: () -> Unit) {
    Surface(shape = CrudStyles.CardShape, color = Color.White) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            OutlinedButton(onClick = onPrevious, enabled = page > 1) { Text("Trước") }
            Text("Trang $page/$totalPages • $totalItems bản ghi", color = CrudColors.TextSecondary, fontSize = 12.sp)
            OutlinedButton(onClick = onNext, enabled = page < totalPages) { Text("Sau") }
        }
    }
}

private suspend fun saveDownload(context: Context, fileName: String, mimeType: String, bytes: ByteArray): Boolean =
    withContext(Dispatchers.IO) {
        try {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return@withContext false
            resolver.openOutputStream(uri)?.use { it.write(bytes) } ?: return@withContext false
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            true
        } catch (_: Exception) {
            false
        }
    }
