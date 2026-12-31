package com.sis.android.ui.transactions

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sis.android.data.model.*
import com.sis.android.data.repository.ProductRepository
import com.sis.android.ui.components.layout.AppHeader
import com.sis.android.ui.components.display.AppCard
import com.sis.android.ui.components.form.AppDropdown
import com.sis.android.ui.theme.color.CrudColors
import com.sis.android.ui.viewmodel.CreateExportUiState
import com.sis.android.ui.viewmodel.InventoryViewModel
import kotlinx.coroutines.launch
import com.sis.android.ui.viewmodel.WarehouseUiState
import java.math.BigDecimal

/**
 * US-49: Màn hình tạo phiếu xuất kho DRAFT.
 * - Chọn kho xuất, loại xuất, ghi chú
 * - Thêm/xóa dòng sản phẩm (productId, batchCode, quantity, unitPrice)
 * - Gọi POST /api/transactions/export
 * - Sau khi tạo thành công → navigate tới TransactionDetailScreen
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionFormScreen(
    viewModel: InventoryViewModel,
    transactionIdToEdit: Long? = null,
    onBack: () -> Unit,
    onCreatedSuccess: (transactionId: Long) -> Unit
) {
    val warehouseState by viewModel.warehouseUiState.collectAsStateWithLifecycle()
    val createState by viewModel.createExportUiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val productRepository = remember { ProductRepository() }
    var activeProducts by remember { mutableStateOf<List<Product>>(emptyList()) }
    var errorMessage by remember { mutableStateOf("") }

    // ─── Load warehouses and active products when opening screen ─────────────
    LaunchedEffect(Unit) {
        viewModel.loadWarehouses()
        viewModel.resetCreateExportState()
        scope.launch {
            try {
                activeProducts = productRepository.getProducts(isActive = true, size = 100).items
            } catch (exception: Exception) {
                errorMessage = "Không thể tải danh sách sản phẩm đang kinh doanh."
            }
        }
    }

    // ─── Form state ───────────────────────────────────────────────────────────
    var transactionToEdit by remember(transactionIdToEdit) {
        mutableStateOf<TransactionDetail?>(null)
    }
    var isEditLoading by remember(transactionIdToEdit) {
        mutableStateOf(transactionIdToEdit != null)
    }
    var selectedWarehouse by remember { mutableStateOf<WarehouseOption?>(null) }
    var warehouseExpanded by remember { mutableStateOf(false) }
    var selectedTargetWarehouse by remember { mutableStateOf<WarehouseOption?>(null) }
    var targetWarehouseExpanded by remember { mutableStateOf(false) }
    var selectedSubtype by remember { mutableStateOf("SALE") }
    var subtypeExpanded by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    var items by remember { mutableStateOf(listOf(emptyExportItem())) }
    var showRejectDialog by remember { mutableStateOf(false) }
    var rejectionReasonInput by remember { mutableStateOf("") }
    var showCancelDialog by remember { mutableStateOf(false) }
    var cancellationReasonInput by remember { mutableStateOf("") }

    LaunchedEffect(transactionIdToEdit) {
        if (transactionIdToEdit != null) {
            try {
                transactionToEdit = viewModel.fetchTransactionDetail(transactionIdToEdit)
                if (transactionToEdit?.transactionType != "EXPORT") {
                    errorMessage = "Phiếu cần sửa không phải phiếu xuất kho."
                    transactionToEdit = null
                }
            } catch (e: Exception) {
                errorMessage = e.localizedMessage ?: "Không thể tải phiếu xuất nháp"
            } finally {
                isEditLoading = false
            }
        }
    }

    LaunchedEffect(transactionToEdit?.transactionId, warehouseState) {
        val detail = transactionToEdit ?: return@LaunchedEffect
        val availableWarehouses = (warehouseState as? WarehouseUiState.Success)?.warehouses
            ?: return@LaunchedEffect
        selectedWarehouse = availableWarehouses.firstOrNull { it.warehouseId == detail.warehouseId }
        selectedTargetWarehouse = availableWarehouses.firstOrNull {
            it.warehouseId == detail.targetWarehouseId
        }
        selectedSubtype = detail.transactionSubtype ?: "SALE"
        note = detail.note.orEmpty()
        items = detail.details.map { item ->
            ExportItemState(
                productId = item.productId,
                batchCode = item.batchCode.orEmpty(),
                quantity = item.quantity ?: BigDecimal.ZERO,
                unitPrice = item.unitPrice ?: BigDecimal.ZERO,
                unitPriceInput = item.unitPrice?.toPlainString().orEmpty(),
                note = item.note.orEmpty()
            )
        }.ifEmpty { listOf(emptyExportItem()) }
    }

    val editingTransaction = transactionToEdit

    val subtypeOptions = listOf(
        "SALE" to "Bán hàng",
        "DISPOSAL" to "Hủy hàng",
        "INTERNAL" to "Xuất nội bộ",
        "OTHER" to "Khác"
    )

    Scaffold(
        containerColor = CrudColors.LightGreenBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Header
            AppHeader(
                title = if (transactionIdToEdit == null) "Tạo phiếu xuất kho" else "Cập nhật phiếu xuất kho DRAFT",
                subtitle = "Trạng thái: DRAFT",
                actions = {
                    TextButton(onClick = onBack) {
                        Text("Huỷ", color = Color.White, fontSize = 13.sp)
                    }
                }
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isEditLoading) {
                    item {
                        Box(
                            Modifier.fillMaxWidth().padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = CrudColors.Primary)
                        }
                    }
                }
                // ─── Card thông tin chung ──────────────────────────────────────
                item {
                    SectionCard(title = "Thông tin phiếu") {

                        // Chọn kho
                        FormLabel("Kho xuất *")
                        ExposedDropdownMenuBox(
                            expanded = warehouseExpanded,
                            onExpandedChange = { warehouseExpanded = !warehouseExpanded }
                        ) {
                            OutlinedTextField(
                                value = selectedWarehouse?.warehouseName ?: "",
                                onValueChange = {},
                                readOnly = true,
                                placeholder = { Text("Chọn kho", color = Color(0xFFB8BED0)) },
                                trailingIcon = {
                                    ExposedDropdownMenuDefaults.TrailingIcon(warehouseExpanded)
                                },
                                modifier = Modifier
                                    .menuAnchor()
                                    .fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = formFieldColors()
                            )
                            ExposedDropdownMenu(
                                expanded = warehouseExpanded,
                                onDismissRequest = { warehouseExpanded = false }
                            ) {
                                when (val ws = warehouseState) {
                                    is WarehouseUiState.Success -> ws.warehouses.forEach { w ->
                                        DropdownMenuItem(
                                            text = {
                                                Column {
                                                    Text(w.warehouseName, fontWeight = FontWeight.Medium)
                                                    w.location?.let {
                                                        Text(it, fontSize = 11.sp, color = CrudColors.TextSecondary)
                                                    }
                                                }
                                            },
                                            onClick = {
                                                selectedWarehouse = w
                                                warehouseExpanded = false
                                                errorMessage = ""
                                            }
                                        )
                                    }
                                    is WarehouseUiState.Loading ->
                                        DropdownMenuItem(
                                            text = { Text("Đang tải...") },
                                            onClick = {}
                                        )
                                    is WarehouseUiState.Error ->
                                        DropdownMenuItem(
                                            text = { Text("Lỗi tải kho", color = CrudColors.DangerAction) },
                                            onClick = { viewModel.loadWarehouses() }
                                        )
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        // Loại xuất kho
                        FormLabel("Loại xuất *")
                        ExposedDropdownMenuBox(
                            expanded = subtypeExpanded,
                            onExpandedChange = { subtypeExpanded = !subtypeExpanded }
                        ) {
                            OutlinedTextField(
                                value = subtypeOptions.find { it.first == selectedSubtype }?.second ?: selectedSubtype,
                                onValueChange = {},
                                readOnly = true,
                                trailingIcon = {
                                    ExposedDropdownMenuDefaults.TrailingIcon(subtypeExpanded)
                                },
                                modifier = Modifier
                                    .menuAnchor()
                                    .fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = formFieldColors()
                            )
                            ExposedDropdownMenu(
                                expanded = subtypeExpanded,
                                onDismissRequest = { subtypeExpanded = false }
                            ) {
                                subtypeOptions.forEach { (value, label) ->
                                    DropdownMenuItem(
                                        text = { Text(label) },
                                        onClick = {
                                            selectedSubtype = value
                                            subtypeExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        // Chọn kho đích (chỉ hiển thị khi xuất chuyển nội bộ INTERNAL)
                        if (selectedSubtype == "INTERNAL") {
                            Spacer(Modifier.height(12.dp))
                            FormLabel("Kho đích *")
                            ExposedDropdownMenuBox(
                                expanded = targetWarehouseExpanded,
                                onExpandedChange = { targetWarehouseExpanded = !targetWarehouseExpanded }
                            ) {
                                OutlinedTextField(
                                    value = selectedTargetWarehouse?.warehouseName ?: "",
                                    onValueChange = {},
                                    readOnly = true,
                                    placeholder = { Text("Chọn kho đích", color = Color(0xFFB8BED0)) },
                                    trailingIcon = {
                                        ExposedDropdownMenuDefaults.TrailingIcon(targetWarehouseExpanded)
                                    },
                                    modifier = Modifier
                                        .menuAnchor()
                                        .fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = formFieldColors()
                                )
                                ExposedDropdownMenu(
                                    expanded = targetWarehouseExpanded,
                                    onDismissRequest = { targetWarehouseExpanded = false }
                                ) {
                                    when (val ws = warehouseState) {
                                        is WarehouseUiState.Success -> ws.warehouses.forEach { w ->
                                            DropdownMenuItem(
                                                text = {
                                                    Column {
                                                        Text(w.warehouseName, fontWeight = FontWeight.Medium)
                                                        w.location?.let {
                                                            Text(it, fontSize = 11.sp, color = CrudColors.TextSecondary)
                                                        }
                                                    }
                                                },
                                                onClick = {
                                                    selectedTargetWarehouse = w
                                                    targetWarehouseExpanded = false
                                                    errorMessage = ""
                                                }
                                            )
                                        }
                                        is WarehouseUiState.Loading ->
                                            DropdownMenuItem(
                                                text = { Text("Đang tải...") },
                                                onClick = {}
                                            )
                                        is WarehouseUiState.Error ->
                                            DropdownMenuItem(
                                                text = { Text("Lỗi tải kho", color = CrudColors.DangerAction) },
                                                onClick = { viewModel.loadWarehouses() }
                                            )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        // Ghi chú
                        FormLabel(
                            if (selectedSubtype == "DISPOSAL") "Lý do hủy / thanh lý *" else "Ghi chú"
                        )
                        OutlinedTextField(
                            value = note,
                            onValueChange = { note = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = {
                                Text(
                                    if (selectedSubtype == "DISPOSAL") "Nhập nguyên nhân hủy/thanh lý (bắt buộc)"
                                    else "Nhập ghi chú (tuỳ chọn)",
                                    color = Color(0xFFB8BED0)
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = formFieldColors(),
                            minLines = 2,
                            maxLines = 4
                        )
                    }
                }

                // ─── Thống kê tổng quan phiếu real-time (US-51) ─────────────
                item {
                    val totalLines = items.size
                    val totalQuantity = items.fold(BigDecimal.ZERO) { acc, i -> acc.add(i.quantity) }
                    val totalValue = items.fold(BigDecimal.ZERO) { acc, i -> acc.add(i.quantity.multiply(i.unitPrice)) }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFF4F6FA)),
                        shape = RoundedCornerShape(14.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CrudColors.BorderColor)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Số dòng sản phẩm", fontSize = 11.sp, color = CrudColors.TextSecondary)
                                Text("$totalLines dòng", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = CrudColors.TextPrimary)
                            }
                            Column {
                                Text("Tổng số lượng", fontSize = 11.sp, color = CrudColors.TextSecondary)
                                Text(totalQuantity.toPlainString(), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = CrudColors.Primary)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Tổng tiền ước tính", fontSize = 11.sp, color = CrudColors.TextSecondary)
                                Text("${totalValue.toPlainString()} đ", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = CrudColors.Primary)
                            }
                        }
                    }
                }

                // ─── Danh sách sản phẩm ────────────────────────────────────────
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Danh sách sản phẩm",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = CrudColors.TextPrimary
                        )
                        TextButton(
                            onClick = { items = items + emptyExportItem() }
                        ) {
                            Icon(Icons.Default.Add, null, tint = CrudColors.Primary)
                            Spacer(Modifier.width(4.dp))
                            Text("Thêm dòng", color = CrudColors.Primary, fontSize = 13.sp)
                        }
                    }
                }

                itemsIndexed(items, key = { idx, _ -> idx }) { idx, item ->
                    ExportItemCard(
                        index = idx,
                        item = item,
                        subtype = selectedSubtype,
                        activeProducts = activeProducts,
                        canDelete = items.size > 1,
                        onDelete = { items = items.toMutableList().also { it.removeAt(idx) } },
                        onFefoClick = {
                            val warehouseId = selectedWarehouse?.warehouseId
                            if (warehouseId != null && item.productId > 0) {
                                scope.launch {
                                    val qty = if (item.quantity > BigDecimal.ZERO) item.quantity else BigDecimal("1")
                                    try {
                                        val res = viewModel.getFefoRecommendation(warehouseId, item.productId, qty)
                                        val firstBatch = res.allocations.firstOrNull()?.batchCode
                                        if (!firstBatch.isNullOrBlank()) {
                                            items = items.toMutableList().also {
                                                it[idx] = item.copy(batchCode = firstBatch)
                                            }
                                        } else {
                                            errorMessage = res.message
                                        }
                                    } catch (e: Exception) {
                                        errorMessage = e.localizedMessage ?: "Không thể lấy gợi ý FEFO"
                                    }
                                }
                            }
                        },
                        onUpdate = { updated ->
                            items = items.toMutableList().also { it[idx] = updated }
                            errorMessage = ""
                        }
                    )
                }

                // ─── Error message ────────────────────────────────────────────
                if (errorMessage.isNotBlank()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEBEE)),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                errorMessage,
                                modifier = Modifier.padding(12.dp),
                                color = CrudColors.DangerAction,
                                fontSize = 13.sp
                            )
                        }
                    }
                }

                // ─── Loading state ────────────────────────────────────────────
                if (createState is CreateExportUiState.Error) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEBEE)),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                (createState as CreateExportUiState.Error).message,
                                modifier = Modifier.padding(12.dp),
                                color = CrudColors.DangerAction,
                                fontSize = 13.sp
                            )
                        }
                    }
                }

                item { Spacer(Modifier.height(80.dp)) }
            }

            // ─── Nút Hành động: Lưu nháp / Gửi duyệt ─────────────────────
            Surface(
                shadowElevation = 8.dp,
                color = Color.White
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            errorMessage = validate(selectedWarehouse, selectedTargetWarehouse, selectedSubtype, note, items)
                            if (errorMessage.isBlank()) {
                                scope.launch {
                                    val inactiveItem = items.firstOrNull { item ->
                                        val product = productRepository.getProductById(item.productId)
                                        product != null && !product.isActive
                                    }
                                    if (inactiveItem != null) {
                                        errorMessage =
                                            "Sản phẩm ID ${inactiveItem.productId} đã ngừng kinh doanh, không thể thêm vào phiếu xuất."
                                        return@launch
                                    }
                                    val request = CreateExportTransactionRequest(
                                        warehouseId = selectedWarehouse!!.warehouseId,
                                        targetWarehouseId = if (selectedSubtype == "INTERNAL") selectedTargetWarehouse?.warehouseId else null,
                                        subtype = selectedSubtype,
                                        note = note.ifBlank { null },
                                        items = items.map {
                                            ExportTransactionItemRequest(
                                                productId = it.productId,
                                                batchCode = it.batchCode,
                                                quantity = it.quantity,
                                                unitPrice = it.unitPrice,
                                                note = it.note.ifBlank { null }
                                            )
                                        }
                                    )
                                    if (editingTransaction != null) {
                                        viewModel.updateExportDraft(editingTransaction.transactionId, request, onCreatedSuccess)
                                    } else {
                                        viewModel.createExportDraft(request, onCreatedSuccess)
                                    }
                                }
                            }
                        },
                        enabled = !isEditLoading &&
                            (transactionIdToEdit == null || editingTransaction != null) &&
                            createState !is CreateExportUiState.Loading,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CrudColors.Primary,
                            contentColor = Color.White,
                            disabledContainerColor = CrudColors.Primary.copy(alpha = 0.5f),
                            disabledContentColor = Color.White
                        )
                    ) {
                        if (createState is CreateExportUiState.Loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text("Lưu nháp (DRAFT)", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }

                    if (editingTransaction != null && (editingTransaction.status == "DRAFT" || editingTransaction.status.isBlank())) {
                        Button(
                            onClick = {
                                viewModel.submitExportTransaction(
                                    editingTransaction.transactionId,
                                    onSuccess = { onCreatedSuccess(editingTransaction.transactionId) },
                                    onError = { errorMessage = it }
                                )
                            },
                            enabled = createState !is CreateExportUiState.Loading,
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF27844B),
                                contentColor = Color.White
                            )
                        ) {
                            Text("Gửi duyệt", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }

                    if (editingTransaction != null && editingTransaction.status == "PENDING") {
                        Button(
                            onClick = {
                                viewModel.approveExportTransaction(
                                    editingTransaction.transactionId,
                                    onSuccess = { onCreatedSuccess(editingTransaction.transactionId) },
                                    onError = { errorMessage = it }
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF27844B),
                                contentColor = Color.White
                            )
                        ) {
                            Text("Duyệt", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }

                        Button(
                            onClick = { showRejectDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CrudColors.DangerAction,
                                contentColor = Color.White
                            )
                        ) {
                            Text("Từ chối", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }

                    if (editingTransaction != null && (editingTransaction.status == "DRAFT" || editingTransaction.status == "PENDING")) {
                        OutlinedButton(
                            onClick = { showCancelDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, CrudColors.DangerAction)
                        ) {
                            Text("Hủy phiếu", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = CrudColors.DangerAction)
                        }
                    }

                    if (editingTransaction != null && editingTransaction.status == "APPROVED") {
                        Button(
                            onClick = {
                                viewModel.completeExportTransaction(
                                    editingTransaction.transactionId,
                                    onSuccess = { onCreatedSuccess(editingTransaction.transactionId) },
                                    onError = { errorMessage = it }
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF27844B),
                                contentColor = Color.White
                            )
                        ) {
                            Text("Hoàn tất xuất kho", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }
        }
    }

    if (showCancelDialog && editingTransaction != null) {
        AlertDialog(
            onDismissRequest = { showCancelDialog = false },
            title = { Text("Hủy phiếu xuất kho") },
            text = {
                Column {
                    Text("Nhập lý do hủy phiếu (bắt buộc):", fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = cancellationReasonInput,
                        onValueChange = { cancellationReasonInput = it },
                        placeholder = { Text("VD: Khách hàng hủy đơn, lập sai thông tin...") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (cancellationReasonInput.isNotBlank()) {
                            viewModel.cancelExportTransaction(
                                editingTransaction.transactionId,
                                cancellationReasonInput,
                                onSuccess = {
                                    showCancelDialog = false
                                    onCreatedSuccess(editingTransaction.transactionId)
                                },
                                onError = { errorMessage = it }
                            )
                        }
                    }
                ) {
                    Text("Xác nhận hủy", color = CrudColors.DangerAction)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCancelDialog = false }) {
                    Text("Đóng")
                }
            }
        )
    }

    if (showRejectDialog && editingTransaction != null) {
        AlertDialog(
            onDismissRequest = { showRejectDialog = false },
            title = { Text("Từ chối phiếu xuất kho") },
            text = {
                Column {
                    Text("Nhập lý do từ chối (bắt buộc):", fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = rejectionReasonInput,
                        onValueChange = { rejectionReasonInput = it },
                        placeholder = { Text("VD: Tồn kho thực tế không đủ...") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (rejectionReasonInput.isNotBlank()) {
                            viewModel.rejectExportTransaction(
                                editingTransaction.transactionId,
                                rejectionReasonInput,
                                onSuccess = {
                                    showRejectDialog = false
                                    onCreatedSuccess(editingTransaction.transactionId)
                                },
                                onError = { errorMessage = it }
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

// ─── Form Item Card ────────────────────────────────────────────────────────────

@Composable
private fun ExportItemCard(
    index: Int,
    item: ExportItemState,
    subtype: String,
    activeProducts: List<Product>,
    canDelete: Boolean,
    onDelete: () -> Unit,
    onFefoClick: () -> Unit = {},
    onUpdate: (ExportItemState) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(0.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, CrudColors.BorderColor),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = CrudColors.Primary,
                    shape = CircleShape,
                    modifier = Modifier.size(26.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("${index + 1}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = onFefoClick,
                        contentPadding = PaddingValues(horizontal = 6.dp)
                    ) {
                        Text("Gợi ý FEFO", fontSize = 11.sp, color = CrudColors.Primary, fontWeight = FontWeight.Bold)
                    }
                    if (canDelete) {
                        IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Delete, null, tint = CrudColors.DangerAction, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Chọn sản phẩm theo SKU/tên; Product ID chỉ được lưu nội bộ.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    AppDropdown(
                        label = "Sản phẩm *",
                        options = activeProducts,
                        selected = activeProducts.find { it.productId == item.productId },
                        optionLabel = { "${it.sku} - ${it.productName}" },
                        onSelected = { product ->
                            onUpdate(
                                item.copy(
                                    productId = product.productId
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Column(Modifier.weight(1f)) {
                    FormLabel("Mã lô")
                    OutlinedTextField(
                        value = item.batchCode,
                        onValueChange = { onUpdate(item.copy(batchCode = it)) },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("LO-A", color = Color(0xFFB8BED0)) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = formFieldColors()
                    )
                    Text(
                        if (subtype == "DISPOSAL") "Cho phép xuất hủy lô đã hết hạn" else "Không xuất lô hết hạn",
                        fontSize = 10.sp,
                        color = if (subtype == "DISPOSAL") CrudColors.Primary else CrudColors.TextSecondary,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    FormLabel("Số lượng *")
                    OutlinedTextField(
                        value = if (item.quantity > BigDecimal.ZERO) item.quantity.toPlainString() else "",
                        onValueChange = { v ->
                            onUpdate(item.copy(quantity = v.toBigDecimalOrNull() ?: BigDecimal.ZERO))
                        },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("0", color = Color(0xFFB8BED0)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = formFieldColors()
                    )
                    Text("Kiểm tra tồn khả dụng tự động theo kho", fontSize = 10.sp, color = CrudColors.TextSecondary, modifier = Modifier.padding(top = 2.dp))
                }
                Column(Modifier.weight(1f)) {
                    FormLabel("Đơn giá")
                    OutlinedTextField(
                        value = item.unitPriceInput,
                        onValueChange = { v ->
                            onUpdate(
                                item.copy(
                                    unitPriceInput = v,
                                    unitPrice = v.toBigDecimalOrNull() ?: BigDecimal.ZERO
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("0", color = Color(0xFFB8BED0)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        isError = item.unitPriceInput.isNotBlank() &&
                            item.unitPriceInput.toBigDecimalOrNull() == null,
                        colors = formFieldColors()
                    )
                }
            }

            // Ghi chú dòng
            FormLabel("Ghi chú dòng")
            OutlinedTextField(
                value = item.note,
                onValueChange = { onUpdate(item.copy(note = it)) },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Ghi chú tuỳ chọn", color = Color(0xFFB8BED0)) },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = formFieldColors()
            )
        }
    }
}

// ─── Helpers ──────────────────────────────────────────────────────────────────

@Composable
private fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    AppCard(title = title, content = content)
}

@Composable
private fun FormLabel(text: String) {
    Text(
        text,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = CrudColors.TextSecondary,
        modifier = Modifier.padding(bottom = 5.dp)
    )
}

@Composable
private fun formFieldColors() = OutlinedTextFieldDefaults.colors(
    unfocusedContainerColor = CrudColors.SurfaceBackground,
    focusedContainerColor = Color.White,
    unfocusedBorderColor = CrudColors.BorderColor,
    focusedBorderColor = CrudColors.Primary
)

/** State nội bộ cho mỗi dòng sản phẩm trong form — xem data/model/ExportItemState.kt */

private data class ExportItemState(
    val productId: Long = 0,
    val batchCode: String = "",
    val quantity: BigDecimal = BigDecimal.ZERO,
    val unitPrice: BigDecimal = BigDecimal.ZERO,
    val unitPriceInput: String = "",
    val note: String = ""
)

private fun emptyExportItem() = ExportItemState()

private fun validate(
    warehouse: WarehouseOption?,
    targetWarehouse: WarehouseOption?,
    subtype: String,
    note: String,
    items: List<ExportItemState>
): String {
    if (warehouse == null) return "Vui lòng chọn kho xuất nguồn."
    if (items.isEmpty() || items.all { it.productId <= 0 }) {
        return "Vui lòng thêm ít nhất một dòng sản phẩm hợp lệ."
    }

    if (subtype == "INTERNAL") {
        if (targetWarehouse == null) return "Xuất chuyển nội bộ (INTERNAL) yêu cầu chọn Kho đích."
        if (targetWarehouse.warehouseId == warehouse.warehouseId) return "Kho đích không được trùng với Kho xuất nguồn."
    }

    if (subtype == "DISPOSAL" && note.isBlank()) {
        return "Xuất hủy / thanh lý (DISPOSAL) yêu cầu nhập ghi chú nguyên nhân."
    }

    val seenPairs = mutableSetOf<Pair<Long, String>>()
    for ((idx, item) in items.withIndex()) {
        val lineNo = idx + 1
        if (item.productId <= 0) return "Dòng $lineNo: Mã sản phẩm không hợp lệ."
        if (item.quantity <= BigDecimal.ZERO) return "Dòng $lineNo: Số lượng phải lớn hơn 0."
        if (
            item.quantity.stripTrailingZeros().scale() > 0 ||
            item.quantity > BigDecimal.valueOf(Int.MAX_VALUE.toLong())
        ) {
            return "Dòng $lineNo: Số lượng phải là số nguyên không vượt quá ${Int.MAX_VALUE}."
        }
        if (item.unitPrice < BigDecimal.ZERO) return "Dòng $lineNo: Đơn giá không được âm."
        if (
            item.unitPriceInput.isNotBlank() &&
            item.unitPriceInput.toBigDecimalOrNull() == null
        ) {
            return "Dòng $lineNo: Đơn giá không hợp lệ."
        }

        val key = Pair(item.productId, item.batchCode.trim().uppercase())
        if (key in seenPairs) {
            return "Dòng $lineNo: Sản phẩm ID ${item.productId} với mã lô '${item.batchCode}' bị trùng lặp với dòng trước."
        }
        seenPairs.add(key)
    }
    return ""
}
