package com.sis.android.ui.components.form

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sis.android.ui.theme.color.CrudColors
import com.sis.android.ui.theme.style.CrudStyles

/** Ô nhập chung cho mọi form CRUD. */
@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    minLines: Int = 1
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = singleLine,
        minLines = minLines,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        shape = CrudStyles.InputShape,
        modifier = modifier.fillMaxWidth(),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = CrudColors.SurfaceBackground,
            focusedContainerColor = Color.White,
            unfocusedBorderColor = CrudColors.BorderColor,
            focusedBorderColor = CrudColors.Primary,
            focusedLabelColor = CrudColors.Primary,
            cursorColor = CrudColors.Primary,
            unfocusedLabelColor = CrudColors.TextSecondary
        )
    )
}

/** Chip chọn nhanh. */
@Composable
fun AppChip(selected: Boolean, text: String, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp) },
        shape = RoundedCornerShape(12.dp),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Color.White,
            labelColor = CrudColors.TextPrimary,
            selectedContainerColor = CrudColors.Primary,
            selectedLabelColor = Color.White
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = CrudColors.BorderColor,
            selectedBorderColor = Color.Transparent
        )
    )
}

/** Hàng chip cuộn ngang khi màn hình hẹp. */
@Composable
fun ChipRow(content: @Composable () -> Unit) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) { content() }
}

/** Ô chọn từ danh sách dạng Dialog bọc ngoài, đảm bảo không bao giờ bị ẩn hoặc che khuất. */
@Composable
fun <T> AppDropdown(
    label: String,
    options: List<T>,
    selected: T?,
    optionLabel: (T) -> String,
    onSelected: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    var showDialog by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = selected?.let(optionLabel) ?: "",
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = CrudColors.Primary) },
            shape = CrudStyles.InputShape,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showDialog = true },
            enabled = false,
            colors = OutlinedTextFieldDefaults.colors(
                disabledContainerColor = CrudColors.SurfaceBackground,
                disabledBorderColor = CrudColors.BorderColor,
                disabledLabelColor = CrudColors.TextSecondary,
                disabledTextColor = CrudColors.TextPrimary,
                disabledTrailingIconColor = CrudColors.Primary
            )
        )
        // Clickable transparent overlay to ensure tap is caught
        Box(
            modifier = Modifier
                .matchParentSize()
                .semantics { contentDescription = label }
                .clickable { showDialog = true }
        )
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("Chọn $label", fontWeight = FontWeight.Bold, color = CrudColors.TextPrimary) },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(options) { option ->
                        val isSelected = selected == option
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelected(option)
                                    showDialog = false
                                },
                            color = if (isSelected) CrudColors.Primary.copy(alpha = 0.12f) else CrudColors.SurfaceBackground,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = optionLabel(option),
                                modifier = Modifier.padding(14.dp),
                                color = if (isSelected) CrudColors.Primary else CrudColors.TextPrimary,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text("Đóng", color = CrudColors.Primary, fontWeight = FontWeight.Bold)
                }
            },
            containerColor = Color.White,
            shape = CrudStyles.CardShape
        )
    }
}
