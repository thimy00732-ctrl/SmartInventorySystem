package com.sis.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sis.android.data.remote.RetrofitClient
import com.sis.android.di.AppModule
import com.sis.android.ui.inventory.InventoryAlertsScreen
import com.sis.android.ui.theme.SISTheme
import com.sis.android.ui.theme.color.CrudColors
import com.sis.android.ui.transactions.TransactionDetailScreen
import com.sis.android.ui.transactions.TransactionFormScreen
import com.sis.android.ui.transactions.TransactionListScreen
import com.sis.android.ui.viewmodel.InventoryViewModel

/*
 * Activity chính của ứng dụng Android.
 * Cấu hình hiển thị trực tiếp các màn hình Module Xuất kho (US-49 đến US-80) để phục vụ Manual Test.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Khởi tạo RetrofitClient
        RetrofitClient.initialize(this)

        enableEdgeToEdge()
        setContent {
            SISTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    StockOutManualTestHost()
                }
            }
        }
    }

    @Composable
    private fun StockOutManualTestHost() {
        val authRepository = remember { AppModule.provideAuthRepository(this@MainActivity) }
        var isAuthReady by remember { mutableStateOf(false) }

        // Tự động đăng nhập lấy JWT token thực tế từ Backend khi khởi chạy để tránh lỗi HTTP 401
        LaunchedEffect(Unit) {
            try {
                authRepository.login("admin@warehouse.vn", "admin123", true)
            } catch (e: Exception) {
                android.util.Log.e("MainActivity", "Lỗi tự động đăng nhập Admin: ${e.message}")
            } finally {
                isAuthReady = true
            }
        }

        if (!isAuthReady) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = CrudColors.Primary)
            }
            return
        }

        var selectedTab by remember { mutableStateOf(0) }
        var selectedDetailTransactionId by remember { mutableStateOf<Long?>(null) }

        val inventoryRepository = remember { AppModule.provideInventoryRepository() }
        val inventoryViewModel: InventoryViewModel = viewModel(
            factory = InventoryViewModel.Factory(inventoryRepository)
        )

        Scaffold(
            containerColor = Color.White,
            bottomBar = {
                NavigationBar(
                    containerColor = Color.White,
                    contentColor = CrudColors.Primary,
                    tonalElevation = 4.dp
                ) {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = {
                            selectedTab = 0
                            selectedDetailTransactionId = null
                        },
                        icon = { Icon(Icons.Default.Assignment, contentDescription = "Tạo phiếu xuất") },
                        label = { Text("Tạo / Sửa xuất", fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = CrudColors.Primary,
                            selectedTextColor = CrudColors.Primary,
                            indicatorColor = Color(0xFFE8F5E9)
                        )
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = {
                            selectedTab = 1
                            selectedDetailTransactionId = null
                            inventoryViewModel.loadTransactionMovements()
                        },
                        icon = { Icon(Icons.Default.History, contentDescription = "Lịch sử xuất kho") },
                        label = { Text("Lịch sử xuất", fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = CrudColors.Primary,
                            selectedTextColor = CrudColors.Primary,
                            indicatorColor = Color(0xFFE8F5E9)
                        )
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = {
                            selectedTab = 2
                            selectedDetailTransactionId = null
                            inventoryViewModel.loadExpiryAlerts()
                        },
                        icon = { Icon(Icons.Default.Warning, contentDescription = "Cảnh báo FEFO") },
                        label = { Text("Cảnh báo FEFO", fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = CrudColors.Primary,
                            selectedTextColor = CrudColors.Primary,
                            indicatorColor = Color(0xFFE8F5E9)
                        )
                    )
                }
            }
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                if (selectedDetailTransactionId != null) {
                    TransactionDetailScreen(
                        transactionId = selectedDetailTransactionId!!,
                        viewModel = inventoryViewModel,
                        onBack = { selectedDetailTransactionId = null }
                    )
                } else {
                    when (selectedTab) {
                        0 -> TransactionFormScreen(
                            viewModel = inventoryViewModel,
                            onBack = {},
                            onCreatedSuccess = { id ->
                                selectedDetailTransactionId = id
                            }
                        )
                        1 -> TransactionListScreen(
                            viewModel = inventoryViewModel,
                            onBack = {},
                            onOpenDetail = { id ->
                                selectedDetailTransactionId = id
                            }
                        )
                        2 -> InventoryAlertsScreen(
                            viewModel = inventoryViewModel,
                            canManageThresholds = true,
                            onBack = {},
                            onGoToThresholds = {}
                        )
                    }
                }
            }
        }
    }
}
