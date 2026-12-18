package com.sis.android.ui.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sis.android.data.model.CreateExportTransactionRequest
import com.sis.android.data.model.ExportTransactionItemRequest
import com.sis.android.data.model.FefoRecommendationResponse
import com.sis.android.data.model.WarehouseOption
import com.sis.android.ui.components.layout.AppHeader
import com.sis.android.ui.theme.color.CrudColors
import com.sis.android.ui.viewmodel.CreateExportUiState
import com.sis.android.ui.viewmodel.InventoryViewModel
import com.sis.android.ui.viewmodel.WarehouseUiState
import kotlinx.coroutines.launch
import java.math.BigDecimal

private data class ExportLineForm(
    val productId: String = "",
    val batchCode: String = "",
    val quantity: String = "",
    val unitPrice: String = "0",
    val note: String = ""
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportTransactionFormScreen(
    viewModel: InventoryViewModel,
    transactionIdToEdit: Long? = null,
    onBack: () -> Unit,
    onSuccess: (Long) -> Unit
) {
    val warehouseState by viewModel.warehouseUiState.collectAsState()
    val createState by viewModel.createExportUiState.collectAsState()
    val scope = rememberCoroutineScope()
    val items = remember { mutableStateListOf(ExportLineForm()) }
    var warehouseId by remember { mutableStateOf<Long?>(null) }
    var targetWarehouseId by remember { mutableStateOf<Long?>(null) }
    var subtype by remember { mutableStateOf("SALE") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var isEditingLoading by remember { mutableStateOf(transactionIdToEdit != null) }
    var fefoRecommendation by remember { mutableStateOf<FefoRecommendationResponse?>(null) }
    var fefoError by remember { mutableStateOf<String?>(null) }
    var expandedWarehouse by remember { mutableStateOf(false) }
    var expandedTargetWarehouse by remember { mutableStateOf(false) }
    var expandedSubtype by remember { mutableStateOf(false) }

    LaunchedEffect(transactionIdToEdit) {
        viewModel.loadWarehouses()
        viewModel.resetCreateExportState()
        if (transactionIdToEdit != null) {
            try {
                val detail = viewModel.fetchTransactionDetail(transactionIdToEdit)
                warehouseId = detail.warehouseId
                targetWarehouseId = detail.targetWarehouseId
                subtype = detail.transactionSubtype ?: "SALE"
                note = detail.note.orEmpty()
                items.clear()
                items.addAll(detail.details.map {
                    ExportLineForm(
                        productId = it.productId.toString(),
                        batchCode = it.batchCode.orEmpty(),
                        quantity = it.quantity?.stripTrailingZeros()?.toPlainString().orEmpty(),
                        unitPrice = it.unitPrice?.toPlainString() ?: "0",
                        note = it.note.orEmpty()
                    )
                }.ifEmpty { listOf(ExportLineForm()) })
            } catch (e: Exception) {
                error = e.localizedMessage ?: "Không thể tải phiếu xuất nháp"
            } finally {
                isEditingLoading = false
            }
        }
    }

    val warehouses = (warehouseState as? WarehouseUiState.Success)?.warehouses.orEmpty()
    val subtypeOptions = listOf("SALE", "DISPOSAL", "INTERNAL", "OTHER")

    Scaffold(
        containerColor = CrudColors.LightGreenBg,
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            AppHeader(
                title = if (transactionIdToEdit == null) "Tạo phiếu xuất kho" else "Sửa phiếu xuất kho",
                subtitle = "Tạo phiếu nháp và gửi phê duyệt",
                actions = {
                    TextButton(onClick = onBack) { Text("Hủy", color = Color.White) }
                }
            )
            if (isEditingLoading || warehouseState is WarehouseUiState.Loading) {
                Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(color = CrudColors.Primary)
                    Text("Đang tải dữ liệu...", modifier = Modifier.padding(top = 12.dp))
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    (warehouseState as? WarehouseUiState.Error)?.let { state ->
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(state.message, color = CrudColors.DangerAction)
                                TextButton(onClick = viewModel::loadWarehouses) {
                                    Text("Tải lại danh sách kho")
                                }
                            }
                        }
                    }
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                            Column(
                                Modifier.fillMaxWidth().padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ExportDropdown(
                                    label = "Kho xuất *",
                                    expanded = expandedWarehouse,
                                    onExpandedChange = { expandedWarehouse = it },
                                    selectedLabel = warehouses.firstOrNull { it.warehouseId == warehouseId }?.warehouseName.orEmpty(),
                                    options = warehouses,
                                    optionLabel = { it.warehouseName },
                                    onSelect = { warehouseId = it.warehouseId }
                                )
                                ExportDropdown(
                                    label = "Loại xuất *",
                                    expanded = expandedSubtype,
                                    onExpandedChange = { expandedSubtype = it },
                                    selectedLabel = subtype,
                                    options = subtypeOptions,
                                    optionLabel = {
                                        when (it) {
                                            "SALE" -> "Bán hàng"
                                            "DISPOSAL" -> "Hủy / thanh lý"
                                            "INTERNAL" -> "Chuyển nội bộ"
                                            else -> "Khác"
                                        }
                                    },
                                    onSelect = { subtype = it }
                                )
                                if (subtype == "INTERNAL") {
                                    ExportDropdown(
                                        label = "Kho đích *",
                                        expanded = expandedTargetWarehouse,
                                        onExpandedChange = { expandedTargetWarehouse = it },
                                        selectedLabel = warehouses.firstOrNull { it.warehouseId == targetWarehouseId }?.warehouseName.orEmpty(),
                                        options = warehouses,
                                        optionLabel = { it.warehouseName },
                                        onSelect = { targetWarehouseId = it.warehouseId }
                                    )
                                }
                                OutlinedTextField(
                                    value = note,
                                    onValueChange = { note = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text(if (subtype == "DISPOSAL") "Lý do hủy *" else "Ghi chú") },
                                    minLines = 2
                                )
                            }
                        }
                    }
                    item {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Sản phẩm xuất", fontWeight = FontWeight.Bold)
                            OutlinedButton(onClick = { items.add(ExportLineForm()) }) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Text("Thêm dòng")
                            }
                        }
                    }
                    itemsIndexed(items) { index, item ->
                        Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                            Column(
                                Modifier.fillMaxWidth().padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Dòng ${index + 1}", fontWeight = FontWeight.SemiBold)
                                    if (items.size > 1) {
                                        IconButton(onClick = { items.removeAt(index) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Xóa dòng")
                                        }
                                    }
                                }
                                OutlinedTextField(
                                    value = item.productId,
                                    onValueChange = { items[index] = item.copy(productId = it.filter(Char::isDigit)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text("Mã sản phẩm *") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = item.batchCode,
                                        onValueChange = { items[index] = item.copy(batchCode = it) },
                                        modifier = Modifier.weight(1f),
                                        label = { Text("Mã lô") },
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = item.quantity,
                                        onValueChange = { items[index] = item.copy(quantity = it) },
                                        modifier = Modifier.weight(1f),
                                        label = { Text("Số lượng *") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = item.unitPrice,
                                        onValueChange = { items[index] = item.copy(unitPrice = it) },
                                        modifier = Modifier.weight(1f),
                                        label = { Text("Đơn giá") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true
                                    )
                                    TextButton(
                                        enabled = warehouseId != null && item.productId.toLongOrNull() != null &&
                                            item.quantity.toBigDecimalOrNull()?.let { it > BigDecimal.ZERO } == true,
                                        onClick = {
                                            val selectedWarehouseId = warehouseId
                                            val selectedProductId = item.productId.toLongOrNull()
                                            val requestedQuantity = item.quantity.toBigDecimalOrNull()
                                            if (selectedWarehouseId != null &&
                                                selectedProductId != null &&
                                                requestedQuantity != null
                                            ) {
                                                fefoError = null
                                                scope.launch {
                                                    try {
                                                        fefoRecommendation = viewModel.getFefoRecommendation(
                                                            selectedWarehouseId,
                                                            selectedProductId,
                                                            requestedQuantity
                                                        )
                                                    } catch (e: Exception) {
                                                        fefoRecommendation = null
                                                        fefoError = e.localizedMessage ?: "Không thể lấy gợi ý FEFO"
                                                    }
                                                }
                                            }
                                        }
                                    ) {
                                        Text("Gợi ý FEFO")
                                    }
                                }
                                OutlinedTextField(
                                    value = item.note,
                                    onValueChange = { items[index] = item.copy(note = it) },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text("Ghi chú dòng") },
                                    singleLine = true
                                )
                            }
                        }
                    }
                    error?.let { message ->
                        item { Text(message, color = CrudColors.DangerAction) }
                    }
                    (createState as? CreateExportUiState.Error)?.let { state ->
                        item { Text(state.message, color = CrudColors.DangerAction) }
                    }
                }
                Button(
                    onClick = {
                        val validationError = validateExportInput(
                            warehouseId, targetWarehouseId, subtype, note, items
                        )
                        if (validationError != null) {
                            error = validationError
                            return@Button
                        }
                        val selectedWarehouseId = warehouseId ?: return@Button
                        error = null
                        val request = CreateExportTransactionRequest(
                            warehouseId = selectedWarehouseId,
                            targetWarehouseId = targetWarehouseId.takeIf { subtype == "INTERNAL" },
                            subtype = subtype,
                            note = note.takeIf(String::isNotBlank),
                            items = items.map {
                                ExportTransactionItemRequest(
                                    productId = it.productId.toLong(),
                                    batchCode = it.batchCode,
                                    quantity = it.quantity.toBigDecimal(),
                                    unitPrice = it.unitPrice.toBigDecimalOrNull() ?: BigDecimal.ZERO,
                                    note = it.note.takeIf(String::isNotBlank)
                                )
                            }
                        )
                        if (transactionIdToEdit == null) {
                            viewModel.createExportDraft(request) { onSuccess(it) }
                        } else {
                            viewModel.updateExportDraft(transactionIdToEdit, request) { onSuccess(it) }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    enabled = createState !is CreateExportUiState.Loading,
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = CrudColors.Primary)
                ) {
                    if (createState is CreateExportUiState.Loading) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.height(20.dp))
                    } else {
                        Text(if (transactionIdToEdit == null) "Lưu phiếu xuất nháp" else "Cập nhật phiếu xuất")
                    }
                }
            }
        }
    }

    fefoError?.let { message ->
        AlertDialog(
            onDismissRequest = { fefoError = null },
            confirmButton = { TextButton(onClick = { fefoError = null }) { Text("Đóng") } },
            title = { Text("Gợi ý FEFO") },
            text = { Text(message) }
        )
    }
    fefoRecommendation?.let { recommendation ->
        AlertDialog(
            onDismissRequest = { fefoRecommendation = null },
            confirmButton = { TextButton(onClick = { fefoRecommendation = null }) { Text("Đóng") } },
            title = { Text("Phân bổ theo FEFO") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(recommendation.message)
                    recommendation.allocations.forEach { allocation ->
                        TextButton(
                            onClick = {
                                val index = items.indexOfFirst { it.productId.toLongOrNull() == allocation.productId }
                                if (index >= 0) {
                                    items[index] = items[index].copy(
                                        batchCode = allocation.batchCode,
                                        quantity = allocation.allocatedQuantity.stripTrailingZeros().toPlainString()
                                    )
                                }
                                fefoRecommendation = null
                            }
                        ) {
                            Text(
                                "Lô ${allocation.batchCode}: ${allocation.allocatedQuantity} " +
                                    "(HSD ${allocation.expiryDate})"
                            )
                        }
                    }
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> ExportDropdown(
    label: String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    selectedLabel: String,
    options: List<T>,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit
) {
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = onExpandedChange) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            modifier = Modifier.fillMaxWidth().menuAnchor(),
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) }
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { onExpandedChange(false) }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(optionLabel(option)) },
                    onClick = {
                        onSelect(option)
                        onExpandedChange(false)
                    }
                )
            }
        }
    }
}

private fun validateExportInput(
    warehouseId: Long?,
    targetWarehouseId: Long?,
    subtype: String,
    note: String,
    items: List<ExportLineForm>
): String? {
    if (warehouseId == null) return "Vui lòng chọn kho xuất."
    if (subtype == "INTERNAL" && targetWarehouseId == null) return "Vui lòng chọn kho đích."
    if (subtype == "INTERNAL" && targetWarehouseId == warehouseId) return "Kho đích phải khác kho xuất."
    if (subtype == "DISPOSAL" && note.isBlank()) return "Vui lòng nhập lý do hủy / thanh lý."
    if (items.isEmpty()) return "Phiếu cần có ít nhất một sản phẩm."
    items.forEachIndexed { index, item ->
        if (item.productId.toLongOrNull()?.let { it > 0 } != true) {
            return "Mã sản phẩm ở dòng ${index + 1} không hợp lệ."
        }
        val quantity = item.quantity.toBigDecimalOrNull()
        if (quantity == null || quantity <= BigDecimal.ZERO || quantity.stripTrailingZeros().scale() > 0) {
            return "Số lượng ở dòng ${index + 1} phải là số nguyên dương."
        }
        val price = item.unitPrice.toBigDecimalOrNull()
        if (price == null || price < BigDecimal.ZERO) return "Đơn giá ở dòng ${index + 1} không hợp lệ."
    }
    return null
}
