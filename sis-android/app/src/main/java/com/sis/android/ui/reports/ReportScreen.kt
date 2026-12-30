package com.sis.android.ui.reports

import android.content.ContentValues
import android.content.Context
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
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
import com.sis.android.ui.components.layout.AppHeader
import com.sis.android.ui.theme.Dimens
import com.sis.android.ui.theme.color.CrudColors
import com.sis.android.ui.theme.style.CrudStyles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private data class ReportTypeOption(val key: String, val title: String)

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
    var typeExpanded by remember { mutableStateOf(false) }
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
    var transactionId by remember { mutableStateOf("") }
    var fromDate by remember { mutableStateOf("") }
    var toDate by remember { mutableStateOf("") }
    var batchCode by remember { mutableStateOf("") }
    var transactionType by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var expiryFrom by remember { mutableStateOf("") }
    var expiryTo by remember { mutableStateOf("") }
    var expiringDays by remember { mutableStateOf("") }
    var showFilters by remember { mutableStateOf(true) }

    fun buildFilters(): Map<String, Any?> = buildMap {
        if (warehouseId.isNotBlank()) put("warehouseId", warehouseId.trim())
        if (productId.isNotBlank()) put("productId", productId.trim())
        if (categoryId.isNotBlank()) put("categoryId", categoryId.trim())
        if (supplierId.isNotBlank()) put("supplierId", supplierId.trim())
        if (userId.isNotBlank()) put("userId", userId.trim())
        if (transactionId.isNotBlank()) put("transactionId", transactionId.trim())
        if (fromDate.isNotBlank()) put("fromDate", fromDate.trim())
        if (toDate.isNotBlank()) put("toDate", toDate.trim())
        if (batchCode.isNotBlank()) put("batchCode", batchCode.trim())
        if (transactionType.isNotBlank()) put("transactionType", transactionType.trim())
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
                        ExposedDropdownMenuBox(expanded = typeExpanded, onExpandedChange = { typeExpanded = it }) {
                            OutlinedTextField(
                                value = selectedType.title,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Loại báo cáo") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeExpanded) },
                                modifier = Modifier.fillMaxWidth().menuAnchor(),
                                shape = CrudStyles.InputShape
                            )
                            ExposedDropdownMenu(expanded = typeExpanded, onDismissRequest = { typeExpanded = false }) {
                                reportTypes.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(option.title) },
                                        onClick = {
                                            selectedType = option
                                            typeExpanded = false
                                            page = 1
                                            rows = emptyList()
                                        }
                                    )
                                }
                            }
                        }

                        if (showFilters) {
                            Column(
                                modifier = Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterRow(
                                    left = { ReportTextField("Kho ID", warehouseId) { warehouseId = it } },
                                    right = { ReportTextField("Sản phẩm ID", productId) { productId = it } }
                                )
                                FilterRow(
                                    left = { ReportTextField("Danh mục ID", categoryId) { categoryId = it } },
                                    right = { ReportTextField("Nhà cung cấp ID", supplierId) { supplierId = it } }
                                )
                                FilterRow(
                                    left = { ReportTextField("Người dùng ID", userId) { userId = it } },
                                    right = { ReportTextField("Giao dịch ID", transactionId) { transactionId = it } }
                                )
                                FilterRow(
                                    left = { ReportTextField("Từ ngày (YYYY-MM-DD)", fromDate) { fromDate = it } },
                                    right = { ReportTextField("Đến ngày (YYYY-MM-DD)", toDate) { toDate = it } }
                                )
                                FilterRow(
                                    left = { ReportTextField("Mã lô", batchCode) { batchCode = it } },
                                    right = { ReportTextField("Trạng thái", status) { status = it } }
                                )
                                FilterRow(
                                    left = { ReportTextField("Loại giao dịch", transactionType) { transactionType = it } },
                                    right = { ReportTextField("Số ngày cận hạn", expiringDays) { expiringDays = it } }
                                )
                                FilterRow(
                                    left = { ReportTextField("Hạn từ (YYYY-MM-DD)", expiryFrom) { expiryFrom = it } },
                                    right = { ReportTextField("Hạn đến (YYYY-MM-DD)", expiryTo) { expiryTo = it } }
                                )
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

@Composable
private fun ReportRow(row: Any) {
    val fields = when (row) {
        is InventorySummaryRow -> listOf(
            "SKU" to row.sku, "Sản phẩm" to row.productName, "Kho" to row.warehouseName,
            "Lô" to row.batchCode, "Tồn đầu" to row.openingStock, "Nhập" to row.totalImport,
            "Xuất" to row.totalExport, "Tồn cuối" to row.closingStock, "Giá trị tồn" to row.inventoryValue
        )
        is ImportReportRow -> listOf(
            "Phiếu" to row.transactionId, "Ngày" to row.completedAt, "Kho" to row.warehouseName,
            "NCC" to row.supplierName, "Sản phẩm" to row.productName, "Lô" to row.batchCode,
            "Số lượng" to row.quantity, "Thành tiền" to row.lineTotal
        )
        is ExportReportRow -> listOf(
            "Phiếu" to row.transactionId, "Ngày" to row.completedAt, "Kho" to row.warehouseName,
            "Loại" to row.exportType, "Sản phẩm" to row.productName, "Lô" to row.batchCode,
            "Số lượng" to row.quantity, "Thành tiền" to row.lineTotal
        )
        is InventoryMovementRow -> listOf(
            "Phiếu" to row.transactionId, "Loại" to row.transactionType, "Chi tiết" to row.transactionSubtype,
            "Ngày" to row.completedAt, "Kho" to row.warehouseName, "Sản phẩm" to row.productName,
            "Lô" to row.batchCode, "Tăng" to row.quantityIn, "Giảm" to row.quantityOut,
            "Biến động" to row.netChange
        )
        is ExpiringInventoryRow -> listOf(
            "Kho" to row.warehouseName, "SKU" to row.sku, "Sản phẩm" to row.productName,
            "Lô" to row.batchCode, "Hạn SD" to row.expiryDate, "Tồn" to row.stockQuantity,
            "Giữ chỗ" to row.reservedQuantity, "Khả dụng" to row.availableQuantity,
            "Còn lại" to "${row.daysRemaining} ngày"
        )
        is StocktakeDiscrepancyRow -> listOf(
            "Phiếu" to row.transactionId, "Ngày" to row.checkedAt, "Kho" to row.warehouseName,
            "Sản phẩm" to row.productName, "Lô" to row.batchCode,
            "Hệ thống" to row.systemQuantity, "Thực tế" to row.actualQuantity,
            "Chênh lệch" to row.differenceQuantity, "Trạng thái" to row.status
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
