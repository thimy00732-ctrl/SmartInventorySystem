package com.sis.android.ui.transactions

import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sis.android.data.model.*
import com.sis.android.data.repository.ProductRepository
import com.sis.android.ui.components.form.AppTextField
import com.sis.android.ui.components.form.AppDropdown
import com.sis.android.ui.components.layout.AppHeader
import com.sis.android.ui.theme.Dimens
import com.sis.android.ui.theme.color.CrudColors
import com.sis.android.ui.theme.style.CrudStyles
import com.sis.android.ui.viewmodel.InventoryViewModel
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class TransactionDetailFormItem(
    productId: Long = 0L,
    productSkuName: String = "",
    batchCode: String = "",
    manufactureDate: String = "",
    expiryDate: String = "",
    quantity: String = "1",
    unitPrice: String = "0"
) {
    var productId by mutableStateOf(productId)
    var productSkuName by mutableStateOf(productSkuName)
    var batchCode by mutableStateOf(batchCode)
    var manufactureDate by mutableStateOf(manufactureDate)
    var expiryDate by mutableStateOf(expiryDate)
    var quantity by mutableStateOf(quantity)
    var unitPrice by mutableStateOf(unitPrice)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ImportDatePickerField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier
) {
    var showPicker by remember { mutableStateOf(false) }

    OutlinedTextField(
        value = value,
        onValueChange = {},
        readOnly = true,
        label = { Text(label) },
        trailingIcon = {
            IconButton(onClick = { showPicker = true }) {
                Icon(Icons.Default.CalendarMonth, contentDescription = "Chọn $label")
            }
        },
        modifier = modifier
            .fillMaxWidth()
            .clickable { showPicker = true },
        shape = CrudStyles.InputShape,
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = CrudColors.SurfaceBackground,
            focusedContainerColor = Color.White,
            unfocusedBorderColor = CrudColors.BorderColor,
            focusedBorderColor = CrudColors.Primary,
            focusedLabelColor = CrudColors.Primary,
            unfocusedLabelColor = CrudColors.TextSecondary
        )
    )

    if (showPicker) {
        val initialDate = value.toPickerDateMillis()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialDate)
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { selectedMillis ->
                            onValueChange(
                                Instant.ofEpochMilli(selectedMillis)
                                    .atZone(ZoneOffset.UTC)
                                    .toLocalDate()
                                    .toString()
                            )
                        }
                        showPicker = false
                    },
                    enabled = pickerState.selectedDateMillis != null
                ) {
                    Text("Chọn")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) { Text("Hủy") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

private fun String.toPickerDateMillis(): Long? = try {
    LocalDate.parse(this).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
} catch (_: java.time.format.DateTimeParseException) {
    null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportTransactionFormScreen(
    viewModel: InventoryViewModel,
    onBack: () -> Unit,
    onSuccess: (Long) -> Unit,
    draftTransactionId: Long? = null
) {
    var note by remember { mutableStateOf("") }
    var warehouses by remember { mutableStateOf<List<WarehouseOption>>(emptyList()) }
    var selectedWarehouse by remember { mutableStateOf<WarehouseOption?>(null) }

    var suppliers by remember { mutableStateOf<List<SupplierOption>>(emptyList()) }
    var selectedSupplier by remember { mutableStateOf<SupplierOption?>(null) }

    // Strictly loaded from MySQL database via API
    var products by remember { mutableStateOf<List<Product>>(emptyList()) }
    val items = remember { mutableStateListOf<TransactionDetailFormItem>() }

    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var isDataLoading by remember { mutableStateOf(true) }

    // Load options and products strictly from MySQL / Backend API
    LaunchedEffect(Unit) {
        isDataLoading = true
        val productRepo = ProductRepository()

        // 1. Load warehouses & suppliers from MySQL
        try {
            val filterOpts = viewModel.fetchInventoryFilterOptions()
            if (filterOpts != null) {
                warehouses = filterOpts.warehouses
                suppliers = filterOpts.suppliers
                if (warehouses.isNotEmpty()) {
                    selectedWarehouse = warehouses.first()
                }
            }
        } catch (e: Exception) {
            Log.e("TransactionForm", "Error loading filter options from MySQL: ${e.message}", e)
            errorMessage = "Không thể tải danh mục kho/nhà cung cấp từ MySQL: ${e.localizedMessage}"
        }

        // 2. Load products from MySQL
        try {
            val prodResp = productRepo.getProducts(isActive = true, size = 100)
            products = prodResp.items
        } catch (e: Exception) {
            Log.e("TransactionForm", "Error loading products from MySQL: ${e.message}", e)
            errorMessage = "Không thể tải danh sách sản phẩm từ MySQL: ${e.localizedMessage}"
        }

        if (draftTransactionId != null) {
            try {
                val draft = viewModel.fetchTransactionDetail(draftTransactionId)
                selectedWarehouse = warehouses.find { it.warehouseId == draft.warehouseId }
                selectedSupplier = suppliers.find { it.supplierId == draft.supplierId }
                note = draft.note.orEmpty()
                items.clear()
                items.addAll(draft.details.map { detail ->
                    TransactionDetailFormItem(
                        productId = detail.productId,
                        productSkuName = detail.productName,
                        batchCode = detail.batchCode.orEmpty(),
                        manufactureDate = detail.manufactureDate.orEmpty(),
                        expiryDate = detail.expiryDate.orEmpty(),
                        quantity = detail.quantity?.stripTrailingZeros()?.toPlainString().orEmpty(),
                        unitPrice = detail.unitPrice?.toPlainString().orEmpty()
                    )
                })
            } catch (e: Exception) {
                Log.e("TransactionForm", "Error loading import draft: ${e.message}", e)
                errorMessage = e.localizedMessage ?: "Không thể tải phiếu nhập nháp"
            }
        }
        isDataLoading = false
    }

    Scaffold(
        containerColor = CrudColors.LightGreenBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            AppHeader(
                title = if (draftTransactionId == null) "Tạo Phiếu Nhập Kho " else "Sửa Phiếu Nhập Kho #$draftTransactionId",
                subtitle = "Nhập kho và quản lý lô hàng",
                actions = {
                    TextButton(onClick = onBack) {
                        Text("Hủy", color = Color.White, fontSize = 13.sp)
                    }
                }
            )

            if (isDataLoading) {
                Box(
                    modifier = Modifier.fillMaxSize().weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = CrudColors.Primary)
                        Spacer(Modifier.height(10.dp))
                        Text("Đang tải dữ liệu từ MySQL...", color = CrudColors.TextSecondary, fontSize = 13.sp)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f)
                        .padding(horizontal = Dimens.ScreenPadding, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 20.dp)
                ) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, CrudColors.BorderColor),
                            shape = CrudStyles.CardShape
                        ) {
                            Column(
                                Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    "Thông tin chung phiếu nhập",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = CrudColors.TextPrimary
                                )

                                AppDropdown(
                                    label = "Chọn Kho nhập *",
                                    options = warehouses,
                                    selected = selectedWarehouse,
                                    optionLabel = { it.warehouseName },
                                    onSelected = { selectedWarehouse = it }
                                )

                                AppDropdown(
                                    label = "Chọn Nhà cung cấp",
                                    options = suppliers,
                                    selected = selectedSupplier,
                                    optionLabel = { it.supplierName },
                                    onSelected = { selectedSupplier = it }
                                )

                                AppTextField(
                                    value = note,
                                    onValueChange = { note = it },
                                    label = "Ghi chú phiếu nhập",
                                    singleLine = false,
                                    minLines = 2
                                )
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Danh sách sản phẩm nhập & Lô hàng",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = CrudColors.TextPrimary
                            )
                            OutlinedButton(
                                onClick = { items.add(TransactionDetailFormItem()) },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = CrudColors.Primary)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Thêm dòng")
                            }
                        }
                    }

                    itemsIndexed(items) { index, detailItem ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, CrudColors.BorderColor),
                            shape = CrudStyles.CardShape
                        ) {
                            Column(
                                Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Dòng sản phẩm #${index + 1}",
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp,
                                        color = CrudColors.Primary
                                    )
                                    if (items.size > 1) {
                                        IconButton(
                                            onClick = { items.removeAt(index) },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "Xóa", tint = CrudColors.DangerAction)
                                        }
                                    }
                                }

                                // MySQL Product Dropdown
                                AppDropdown(
                                    label = "Sản phẩm *",
                                    options = products,
                                    selected = products.find { it.productId == detailItem.productId },
                                    optionLabel = { "${it.sku} - ${it.productName}" },
                                    onSelected = { prod ->
                                        detailItem.productId = prod.productId
                                        detailItem.productSkuName = prod.productName
                                        detailItem.unitPrice = prod.costPrice.toString()
                                    }
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    AppTextField(
                                        value = detailItem.quantity,
                                        onValueChange = { detailItem.quantity = it },
                                        label = "Số lượng *",
                                        keyboardType = KeyboardType.Number,
                                        modifier = Modifier.weight(1f)
                                    )
                                    AppTextField(
                                        value = detailItem.unitPrice,
                                        onValueChange = { detailItem.unitPrice = it },
                                        label = "Đơn giá",
                                        keyboardType = KeyboardType.Number,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                AppTextField(
                                    value = detailItem.batchCode,
                                    onValueChange = { detailItem.batchCode = it },
                                    label = "Mã lô"
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ImportDatePickerField(
                                        value = detailItem.manufactureDate,
                                        onValueChange = { detailItem.manufactureDate = it },
                                        label = "NSX",
                                        modifier = Modifier.weight(1f)
                                    )
                                    ImportDatePickerField(
                                        value = detailItem.expiryDate,
                                        onValueChange = { detailItem.expiryDate = it },
                                        label = "HSD",
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    if (errorMessage != null) {
                        item {
                            Surface(
                                color = Color(0xFFFFEBEE),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    errorMessage!!,
                                    color = CrudColors.DangerAction,
                                    modifier = Modifier.padding(12.dp),
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }

                    item {
                        Button(
                            onClick = {
                                if (selectedWarehouse == null) {
                                    errorMessage = "Vui lòng chọn kho nhập"
                                    return@Button
                                }
                                if (items.any { it.productId == 0L }) {
                                    errorMessage = "Vui lòng chọn sản phẩm cho tất cả các dòng"
                                    return@Button
                                }
                                if (items.any {
                                        val quantity = it.quantity.toBigDecimalOrNull()
                                        quantity == null || quantity <= BigDecimal.ZERO ||
                                            quantity.stripTrailingZeros().scale() > 0 ||
                                            quantity > BigDecimal.valueOf(Int.MAX_VALUE.toLong())
                                    }
                                ) {
                                    errorMessage = "Số lượng mỗi dòng phải là số nguyên từ 1 đến ${Int.MAX_VALUE}"
                                    return@Button
                                }
                                if (items.any {
                                        val price = it.unitPrice.toBigDecimalOrNull()
                                        price == null || price < BigDecimal.ZERO
                                    }
                                ) {
                                    errorMessage = "Đơn giá mỗi dòng phải là số không âm"
                                    return@Button
                                }
                                isLoading = true
                                errorMessage = null

                                val requestDetails = items.map { item ->
                                    CreateTransactionDetailItem(
                                        productId = item.productId,
                                        batchCode = item.batchCode.takeIf { it.isNotBlank() },
                                        manufactureDate = item.manufactureDate.takeIf { it.isNotBlank() },
                                        expiryDate = item.expiryDate.takeIf { it.isNotBlank() },
                                        quantity = item.quantity.toBigDecimal(),
                                        unitPrice = item.unitPrice.toBigDecimal(),
                                        note = null
                                    )
                                }

                                val warehouse = selectedWarehouse ?: run {
                                    errorMessage = "Vui lòng chọn kho nhập"
                                    return@Button
                                }
                                val request = CreateTransactionRequest(
                                    transactionType = "IMPORT",
                                    transactionSubtype = "PURCHASE",
                                    warehouseId = warehouse.warehouseId,
                                    supplierId = selectedSupplier?.supplierId,
                                    note = note.takeIf { it.isNotBlank() },
                                    details = requestDetails
                                )
                                val onSaved: (TransactionDetail) -> Unit = { savedDetail ->
                                    isLoading = false
                                    onSuccess(savedDetail.transactionId)
                                }
                                val onSaveError: (String) -> Unit = { err ->
                                    isLoading = false
                                    errorMessage = err
                                }
                                if (draftTransactionId == null) {
                                    viewModel.createTransaction(request, onSaved, onSaveError)
                                } else {
                                    viewModel.updateTransaction(
                                        draftTransactionId,
                                        UpdateTransactionRequest(
                                            warehouseId = warehouse.warehouseId,
                                            supplierId = selectedSupplier?.supplierId,
                                            note = request.note,
                                            details = request.details
                                        ),
                                        onSaved,
                                        onSaveError
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CrudColors.Primary,
                                contentColor = Color.White,
                                disabledContainerColor = CrudColors.Primary.copy(alpha = 0.6f),
                                disabledContentColor = Color.White
                            ),
                            shape = CrudStyles.ButtonShape,
                            enabled = !isLoading
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                            } else {
                                Text(if (draftTransactionId == null) "Lưu Phiếu Nhập (DRAFT)" else "Cập nhật Phiếu Nhập (DRAFT)", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}
