package com.sis.android.ui.staffmanagement

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sis.android.data.model.ManagedStaff
import com.sis.android.ui.components.display.Pagination
import com.sis.android.ui.components.display.StatusBadge
import com.sis.android.ui.theme.color.CrudColors
import com.sis.android.ui.theme.style.CrudStyles

@Composable
fun StaffManagementListScreen(
    isAdmin: Boolean,
    onAddStaff: () -> Unit,
    onOpenStaff: (ManagedStaff) -> Unit,
    onMenuClick: () -> Unit,
    viewModel: StaffManagementViewModel
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val filteredStaff = state.filteredStaff
    var selectedPage by remember { mutableStateOf(1) }
    val totalPages = StaffManagementUiRules.pageCount(filteredStaff.size).coerceAtLeast(1)
    val currentPage = selectedPage.coerceIn(1, totalPages)
    val pageItems = StaffManagementUiRules.itemsForPage(filteredStaff, currentPage)

    LaunchedEffect(state.searchQuery) {
        selectedPage = 1
    }
    LaunchedEffect(totalPages) {
        selectedPage = selectedPage.coerceIn(1, totalPages)
    }

    Scaffold(
        containerColor = StaffManagementColors.Background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            if (isAdmin) {
                FloatingActionButton(
                    onClick = onAddStaff,
                    modifier = Modifier.padding(bottom = 8.dp),
                    containerColor = StaffManagementColors.Button,
                    contentColor = Color.White,
                    shape = CircleShape,
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Thêm nhân viên",
                        tint = Color.White
                    )
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(StaffManagementColors.Background)
        ) {
            StaffManagementHeader(
                title = "Quản lý nhân viên",
                subtitle = "${state.staff.size} tài khoản · ${state.activeCount} đang hoạt động",
                onMenuClick = onMenuClick
            )

            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = viewModel::search,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 12.dp),
                placeholder = {
                    Text(
                        "Tìm tên hoặc email...",
                        color = CrudColors.TextSecondary,
                        fontSize = 14.sp
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Tìm kiếm",
                        tint = CrudColors.TextSecondary
                    )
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

            state.errorMessage?.let { error ->
                Text(
                    text = error,
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)
                )
            }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                shape = CrudStyles.CardShape,
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, CrudColors.BorderColor),
                elevation = CardDefaults.cardElevation(0.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp)
                ) {
                    when {
                        state.isLoading && state.staff.isEmpty() -> Box(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = StaffManagementColors.Button)
                        }
                        pageItems.isEmpty() -> Box(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Không tìm thấy nhân viên",
                                color = StaffManagementColors.SecondaryText
                            )
                        }
                        else -> LazyColumn(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            items(pageItems, key = { it.id }) { staff ->
                                StaffManagementItem(
                                    staff = staff,
                                    onClick = { onOpenStaff(staff) }
                                )
                                if (staff != pageItems.last()) {
                                    HorizontalDivider(
                                        color = CrudColors.BorderColor,
                                        thickness = 1.dp
                                    )
                                }
                            }
                        }
                    }

                    if (filteredStaff.isNotEmpty()) {
                        Pagination(
                            currentPage = currentPage,
                            totalPages = totalPages,
                            onPageClick = { selectedPage = it },
                            onPreviousClick = { selectedPage = currentPage - 1 },
                            onNextClick = { selectedPage = currentPage + 1 }
                        )
                    } else {
                        Spacer(Modifier.height(12.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun StaffManagementItem(
    staff: ManagedStaff,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(CrudColors.AvatarBg, CrudStyles.ItemCardShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = staff.fullName
                    .split(" ")
                    .takeLast(2)
                    .mapNotNull { it.firstOrNull()?.uppercase() }
                    .joinToString(""),
                color = CrudColors.AvatarText,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = staff.fullName,
                color = CrudColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${staff.email} · ${if (staff.phone.isNotBlank()) staff.phone else staff.role}",
                color = CrudColors.TextSecondary,
                fontSize = 11.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        StatusBadge(
            text = if (staff.isActive) "Hoạt động" else "Đã khóa",
            ok = staff.isActive
        )
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = "Chi tiết",
            tint = CrudColors.TextSecondary,
            modifier = Modifier.size(23.dp)
        )
    }
}
