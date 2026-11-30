package com.sis.android.ui.inventory

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import com.sis.android.data.model.ThresholdProduct
import com.sis.android.ui.components.display.Pagination
import com.sis.android.ui.components.layout.AppHeader
import com.sis.android.ui.theme.Dimens
import com.sis.android.ui.theme.color.CrudColors
import com.sis.android.ui.theme.style.CrudStyles
import com.sis.android.ui.viewmodel.InventoryViewModel
import com.sis.android.ui.viewmodel.ThresholdUiState
import com.sis.android.ui.viewmodel.ThresholdFilters

/**
 * UC33: Màn hình Thiết lập Ngưỡng Tồn kho
 * Cho phép ADMIN cập nhật minStock và maxStock
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryThresholdScreen(
    viewModel: InventoryViewModel,
    canEditThresholds: Boolean,
    onBack: () -> Unit
) {
    val thresholdUiState by viewModel.thresholdUiState.collectAsState()
    val filterOptions by viewModel.filterOptions.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategoryId by remember { mutableStateOf<Long?>(null) }
    
    LaunchedEffect(searchQuery, selectedCategoryId) {
        delay(300)
        viewModel.loadThresholds(
            ThresholdFilters(
                categoryId = selectedCategoryId,
                keyword = searchQuery.trim().takeIf(String::isNotEmpty)
            ),
            page = 1
        )
    }

    Scaffold(
        containerColor = CrudColors.LightGreenBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { paddingValues ->
        Column(
            modifier = Modifier.fillMaxSize().padding(paddingValues)
        ) {
            // Header
            AppHeader(
                title = "Thiết lập ngưỡng",
                subtitle = "Cấu hình tồn tối thiểu và tối đa",
                actions = {
                    TextButton(onClick = onBack) {
                        Text("Quay lại", color = Color.White, fontSize = 13.sp)
                    }
                }
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = Dimens.ScreenPadding, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Tìm theo SKU hoặc tên sản phẩm") },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null)
                    },
                    singleLine = true,
                    shape = CrudStyles.InputShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = Color.White,
                        focusedContainerColor = Color.White,
                        unfocusedBorderColor = CrudColors.BorderColor,
                        focusedBorderColor = CrudColors.Primary,
                        cursorColor = CrudColors.Primary
                    )
                )

                var expandedCategory by remember { mutableStateOf(false) }
                val selectedCategory = filterOptions?.categories
                    ?.firstOrNull { it.categoryId == selectedCategoryId }
                    ?.categoryName ?: "Tất cả danh mục"
                ExposedDropdownMenuBox(
                    expanded = expandedCategory,
                    onExpandedChange = { expandedCategory = !expandedCategory }
                ) {
                    OutlinedTextField(
                        value = selectedCategory,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Danh mục") },
                        modifier = Modifier.fillMaxWidth().menuAnchor(),
                        shape = CrudStyles.InputShape,
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedContainerColor = Color.White,
                            focusedContainerColor = Color.White,
                            unfocusedBorderColor = CrudColors.BorderColor,
                            focusedBorderColor = CrudColors.Primary
                        )
                    )
                    ExposedDropdownMenu(
                        expanded = expandedCategory,
                        onDismissRequest = { expandedCategory = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Tất cả danh mục") },
                            onClick = {
                                selectedCategoryId = null
                                expandedCategory = false
                            }
                        )
                        filterOptions?.categories.orEmpty().forEach { category ->
                            DropdownMenuItem(
                                text = { Text(category.categoryName) },
                                onClick = {
                                    selectedCategoryId = category.categoryId
                                    expandedCategory = false
                                }
                            )
                        }
                    }
                }

                // Content
                Card(
                    modifier = Modifier.fillMaxSize(),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, CrudColors.BorderColor),
                    shape = CrudStyles.CardShape
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        when (val state = thresholdUiState) {
                            is ThresholdUiState.Loading -> {
                                CircularProgressIndicator(
                                    modifier = Modifier.align(Alignment.Center),
                                    color = CrudColors.Primary
                                )
                            }
                            is ThresholdUiState.Error -> {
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
                                        onClick = { viewModel.loadThresholds() },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = CrudColors.Primary
                                        )
                                    ) {
                                        Text("Thử lại")
                                    }
                                }
                            }
                            is ThresholdUiState.Success -> {
                                val filteredProducts = state.products
                                if (filteredProducts.isEmpty()) {
                                    Text(
                                        "Không có sản phẩm nào!",
                                        modifier = Modifier
                                            .align(Alignment.Center)
                                            .padding(16.dp),
                                        color = CrudColors.TextSecondary
                                    )
                                } else {
                                    LazyColumn(
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(filteredProducts, key = { it.productId }) { product ->
                                            ThresholdProductCard(
                                                product = product,
                                                canEdit = canEditThresholds,
                                                onSave = { minStock, maxStock, onSuccess, onError ->
                                                    viewModel.updateThreshold(
                                                        productId = product.productId,
                                                        minStock = minStock,
                                                        maxStock = maxStock,
                                                        onSuccess = {
                                                            onSuccess()
                                                            scope.launch {
                                                                snackbarHostState.showSnackbar("Đã cập nhật ngưỡng tồn kho.")
                                                            }
                                                        },
                                                        onError = { error ->
                                                            onError(error)
                                                            scope.launch {
                                                                snackbarHostState.showSnackbar(error)
                                                            }
                                                        }
                                                    )
                                                }
                                            )
                                        }
                                        
                                        item {
                                            if (state.totalPages > 0) {
                                                Pagination(
                                                    currentPage = state.page,
                                                    totalPages = state.totalPages,
                                                    onPageClick = { page -> viewModel.loadThresholds(page = page) },
                                                    onPreviousClick = {
                                                        if (state.page > 1) viewModel.loadThresholds(page = state.page - 1)
                                                    },
                                                    onNextClick = {
                                                        if (state.page < state.totalPages) viewModel.loadThresholds(page = state.page + 1)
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
}

@Composable
private fun ThresholdProductCard(
    product: ThresholdProduct,
    canEdit: Boolean,
    onSave: (
        minStock: Int,
        maxStock: Int,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit
) {
    var minInput by remember { mutableStateOf(product.minStock.toString()) }
    var maxInput by remember { mutableStateOf(product.maxStock.toString()) }
    var isSaving by remember { mutableStateOf(false) }
    
    val minValue = minInput.toIntOrNull()
    val maxValue = maxInput.toIntOrNull()
    var saveError by remember(product.productId) { mutableStateOf<String?>(null) }
    
    val minError = when {
        minInput.isBlank() -> "Không được để trống"
        minValue == null -> "Phải là số nguyên"
        minValue < 0 -> "Phải >= 0"
        else -> null
    }
    
    val maxError = when {
        maxInput.isBlank() -> "Không được để trống"
        maxValue == null -> "Phải là số nguyên"
        maxValue < 0 -> "Phải >= 0"
        minValue != null && maxValue != null && maxValue < minValue -> "Phải >= tối thiểu"
        else -> null
    }
    
    val isValid = minError == null && maxError == null && minValue != null && maxValue != null
    val hasChanges = minValue != product.minStock || maxValue != product.maxStock

    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.dp, CrudColors.BorderColor),
        shape = CrudStyles.CardShape
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Product info
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        product.productName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = CrudColors.TextPrimary
                    )
                    Text(
                        product.sku,
                        fontSize = 13.sp,
                        color = CrudColors.TextSecondary
                    )
                }
                Surface(
                    color = CrudColors.LightGreenBg,
                    shape = CrudStyles.ItemCardShape
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text("Tổng tồn", fontSize = 10.sp, color = CrudColors.TextSecondary)
                        Text(
                            "${product.totalStock} ${product.unit}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = CrudColors.Primary
                        )
                    }
                }
            }

            Divider(color = CrudColors.BorderColor)

            // Threshold inputs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Min Stock
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Tồn tối thiểu",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CrudColors.TextPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    OutlinedTextField(
                        value = minInput,
                        onValueChange = { if (canEdit) minInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("0") },
                        readOnly = !canEdit,
                        singleLine = true,
                        isError = minError != null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = CrudStyles.InputShape,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CrudColors.Primary,
                            unfocusedBorderColor = CrudColors.BorderColor
                        )
                    )
                    if (minError != null) {
                        Text(
                            minError,
                            color = CrudColors.DangerAction,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(start = 4.dp, top = 2.dp)
                        )
                    }
                }

                // Max Stock
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Tồn tối đa",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CrudColors.TextPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    OutlinedTextField(
                        value = maxInput,
                        onValueChange = { if (canEdit) maxInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("1000") },
                        readOnly = !canEdit,
                        singleLine = true,
                        isError = maxError != null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = CrudStyles.InputShape,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CrudColors.Primary,
                            unfocusedBorderColor = CrudColors.BorderColor
                        )
                    )
                    if (maxError != null) {
                        Text(
                            maxError,
                            color = CrudColors.DangerAction,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(start = 4.dp, top = 2.dp)
                        )
                    }
                }
            }

            if (canEdit) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            minInput = product.minStock.toString()
                            maxInput = product.maxStock.toString()
                        },
                        enabled = hasChanges && !isSaving
                    ) {
                        Text("Hủy")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (isValid && minValue != null && maxValue != null) {
                                isSaving = true
                                onSave(
                                    minValue,
                                    maxValue,
                                    { isSaving = false },
                                    { message ->
                                        isSaving = false
                                        saveError = message
                                    }
                                )
                            }
                        },
                        enabled = isValid && hasChanges && !isSaving,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CrudColors.Primary
                        )
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text("Lưu ngưỡng")
                        }
                    }
                }
                saveError?.let {
                    Text(it, color = CrudColors.DangerAction, fontSize = 12.sp)
                }
            }
        }
    }
}
