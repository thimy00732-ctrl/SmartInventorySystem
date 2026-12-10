package com.sis.android.ui.inventory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.sis.android.data.model.CategoryOption
import com.sis.android.data.model.ProductSortOption
import com.sis.android.data.model.SortDirectionOption
import com.sis.android.data.model.SupplierOption
import com.sis.android.data.model.WarehouseOption
import com.sis.android.ui.theme.color.CrudColors
import com.sis.android.ui.theme.style.CrudStyles

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun InventoryFilterBottomSheet(
    warehouses: List<WarehouseOption>,
    categories: List<CategoryOption>,
    suppliers: List<SupplierOption>,
    sortByOptions: List<ProductSortOption>,
    sortDirectionOptions: List<SortDirectionOption>,
    initialWarehouseId: Long?,
    initialCategoryId: Long?,
    initialSupplierId: Long?,
    initialSortBy: String,
    initialSortDirection: String,
    initialBatchCode: String,
    initialManufactureDateFrom: String,
    initialManufactureDateTo: String,
    initialExpiryDateFrom: String,
    initialExpiryDateTo: String,
    onApply: (
        warehouseId: Long?,
        categoryId: Long?,
        supplierId: Long?,
        sortBy: String,
        sortDirection: String,
        batchCode: String,
        manufactureDateFrom: String,
        manufactureDateTo: String,
        expiryDateFrom: String,
        expiryDateTo: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var warehouseId by remember { mutableStateOf(initialWarehouseId?.toString()) }
    var categoryId by remember { mutableStateOf(initialCategoryId?.toString()) }
    var supplierId by remember { mutableStateOf(initialSupplierId?.toString()) }
    var sortBy by remember { mutableStateOf(initialSortBy) }
    var sortDirection by remember { mutableStateOf(initialSortDirection) }
    var batchCode by remember { mutableStateOf(initialBatchCode) }
    var manufactureDateFrom by remember { mutableStateOf(initialManufactureDateFrom) }
    var manufactureDateTo by remember { mutableStateOf(initialManufactureDateTo) }
    var expiryDateFrom by remember { mutableStateOf(initialExpiryDateFrom) }
    var expiryDateTo by remember { mutableStateOf(initialExpiryDateTo) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Lọc tồn kho",
                style = MaterialTheme.typography.titleLarge,
                color = CrudColors.TextPrimary
            )
            FilterDropdown(
                label = "Kho hàng",
                selectedValue = warehouseId,
                allLabel = "Tất cả kho",
                options = warehouses.map { it.warehouseId.toString() to it.warehouseName },
                onSelect = { warehouseId = it }
            )
            FilterDropdown(
                label = "Danh mục",
                selectedValue = categoryId,
                allLabel = "Tất cả danh mục",
                options = categories.map { it.categoryId.toString() to it.categoryName },
                onSelect = { categoryId = it }
            )
            FilterDropdown(
                label = "Nhà cung cấp",
                selectedValue = supplierId,
                allLabel = "Tất cả nhà cung cấp",
                options = suppliers.map { it.supplierId.toString() to it.supplierName },
                onSelect = { supplierId = it }
            )
            FilterDropdown(
                label = "Sắp xếp theo",
                selectedValue = sortBy,
                allLabel = "Tên sản phẩm",
                options = sortByOptions.map { it.value to it.label },
                onSelect = { sortBy = it ?: "product_name" }
            )
            FilterDropdown(
                label = "Thứ tự",
                selectedValue = sortDirection,
                allLabel = "Tăng dần",
                options = sortDirectionOptions.map { it.value to it.label },
                onSelect = { sortDirection = it ?: "ASC" }
            )
            OutlinedTextField(
                value = batchCode,
                onValueChange = { batchCode = it },
                label = { Text("Mã lô (US-79)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            OutlinedTextField(
                value = manufactureDateFrom,
                onValueChange = { manufactureDateFrom = it },
                label = { Text("NSX từ ngày (yyyy-MM-dd)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            OutlinedTextField(
                value = manufactureDateTo,
                onValueChange = { manufactureDateTo = it },
                label = { Text("NSX đến ngày (yyyy-MM-dd)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            OutlinedTextField(
                value = expiryDateFrom,
                onValueChange = { expiryDateFrom = it },
                label = { Text("HSD từ ngày (yyyy-MM-dd)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            OutlinedTextField(
                value = expiryDateTo,
                onValueChange = { expiryDateTo = it },
                label = { Text("HSD đến ngày (yyyy-MM-dd)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Button(
                onClick = {
                    onApply(
                        warehouseId?.toLongOrNull(),
                        categoryId?.toLongOrNull(),
                        supplierId?.toLongOrNull(),
                        sortBy,
                        sortDirection,
                        batchCode,
                        manufactureDateFrom,
                        manufactureDateTo,
                        expiryDateFrom,
                        expiryDateTo
                    )
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
                shape = CrudStyles.ButtonShape,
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
private fun FilterDropdown(
    label: String,
    selectedValue: String?,
    allLabel: String,
    options: List<Pair<String, String>>,
    onSelect: (String?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.first == selectedValue }?.second ?: allLabel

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
            shape = CrudStyles.InputShape,
            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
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
            options.forEach { (value, optionLabel) ->
                DropdownMenuItem(
                    text = { Text(optionLabel) },
                    onClick = {
                        onSelect(value)
                        expanded = false
                    }
                )
            }
        }
    }
}
