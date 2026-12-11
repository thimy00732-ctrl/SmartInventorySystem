package com.sis.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sis.android.data.model.Category
import com.sis.android.data.model.ManagedStaff
import com.sis.android.data.model.Product
import com.sis.android.data.model.Supplier
import com.sis.android.data.model.User
import com.sis.android.data.remote.RetrofitClient
import com.sis.android.di.AppModule
import com.sis.android.ui.auth.LoginScreen
import com.sis.android.ui.categories.CategoryDetailScreen
import com.sis.android.ui.categories.CategoryFormScreen
import com.sis.android.ui.categories.CategoryListScreen
import com.sis.android.ui.components.PlaceholderScreen
import com.sis.android.ui.inventory.InventoryAlertsScreen
import com.sis.android.ui.inventory.InventoryModuleHost
import com.sis.android.ui.inventory.InventoryUserRole
import com.sis.android.ui.navigation.AppNavigationDrawer
import com.sis.android.ui.products.BarcodeScannerScreen
import com.sis.android.ui.products.ProductDetailScreen
import com.sis.android.ui.products.ProductFormScreen
import com.sis.android.ui.products.ProductListScreen
import com.sis.android.ui.staffmanagement.StaffManagementDetailScreen
import com.sis.android.ui.staffmanagement.StaffManagementFormScreen
import com.sis.android.ui.staffmanagement.StaffManagementListScreen
import com.sis.android.ui.staffmanagement.StaffManagementViewModel
import com.sis.android.ui.suppliers.SupplierDetailScreen
import com.sis.android.ui.suppliers.SupplierFormScreen
import com.sis.android.ui.suppliers.SupplierListScreen
import com.sis.android.ui.theme.SISTheme
import com.sis.android.ui.transactions.TransactionDetailScreen
import com.sis.android.ui.transactions.TransactionFormScreen
import com.sis.android.ui.transactions.TransactionListScreen
import com.sis.android.ui.viewmodel.CategoryViewModel
import com.sis.android.ui.viewmodel.InventoryViewModel
import com.sis.android.ui.viewmodel.ProductViewModel
import com.sis.android.ui.viewmodel.SupplierViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RetrofitClient.initialize(this)
        enableEdgeToEdge()
        setContent {
            SISTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppRoot()
                }
            }
        }
    }

    @Composable
    private fun AppRoot() {
        val authRepository = remember { AppModule.provideAuthRepository(this@MainActivity) }
        val sessionManager = remember { AppModule.provideSessionManager(this@MainActivity) }
        val scope = rememberCoroutineScope()

        var isLoggedIn by remember { mutableStateOf(false) }

        if (!isLoggedIn) {
            LoginScreen(
                onLoginSuccess = { _ -> isLoggedIn = true }
            )
        } else {
            MainScreen(
                currentUser = User(
                    user_id = sessionManager.getUserId(),
                    fullName = sessionManager.getFullName() ?: "User",
                    email = authRepository.getRememberedEmail(),
                    role = sessionManager.getRole() ?: "WAREHOUSE_STAFF",
                    is_active = true
                ),
                onLogout = {
                    scope.launch {
                        authRepository.logout()
                        isLoggedIn = false
                    }
                }
            )
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun MainScreen(currentUser: User, onLogout: () -> Unit) {
        val scope = rememberCoroutineScope()
        val drawerState = rememberDrawerState(DrawerValue.Closed)
        val isAdmin = currentUser.role == "ADMIN"

        // ── ViewModels ────────────────────────────────────────────────────────
        val productViewModel: ProductViewModel = viewModel()
        val categoryViewModel: CategoryViewModel = viewModel()
        val supplierViewModel: SupplierViewModel = viewModel()

        val staffRepository = remember { AppModule.provideStaffRepository() }
        val sessionManager = remember { AppModule.provideSessionManager(this@MainActivity) }
        val staffViewModel: StaffManagementViewModel = viewModel(
            factory = StaffManagementViewModel.Factory(
                repository = staffRepository,
                sessionManager = sessionManager
            )
        )

        val inventoryRepository = remember { AppModule.provideInventoryRepository() }
        val inventoryViewModel: InventoryViewModel = viewModel(
            factory = InventoryViewModel.Factory(inventoryRepository)
        )

        // ── Navigation state ──────────────────────────────────────────────────
        var currentScreen by remember { mutableStateOf("dashboard") }

        // Products
        var selectedProduct by remember { mutableStateOf<Product?>(null) }
        // Categories
        var selectedCategory by remember { mutableStateOf<Category?>(null) }
        // Suppliers
        var selectedSupplier by remember { mutableStateOf<Supplier?>(null) }
        // Staff
        var selectedStaff by remember { mutableStateOf<ManagedStaff?>(null) }
        var showAddStaffForm by remember { mutableStateOf(false) }
        var showEditStaffForm by remember { mutableStateOf(false) }
        // Export transaction
        var selectedExportTransactionId by remember { mutableStateOf<Long?>(null) }

        val inventoryRole = if (isAdmin) InventoryUserRole.ADMIN else InventoryUserRole.WAREHOUSE_STAFF

        val onMenuClick: () -> Unit = {
            scope.launch {
                if (drawerState.isClosed) drawerState.open() else drawerState.close()
            }
        }

        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                AppNavigationDrawer(
                    currentUser = currentUser,
                    currentRoute = currentScreen,
                    onNavigate = { route ->
                        currentScreen = route
                        selectedExportTransactionId = null
                    },
                    onCloseDrawer = { scope.launch { drawerState.close() } },
                    onLogout = onLogout
                )
            }
        ) {
            when {

                // ── Staff Management ──────────────────────────────────────────
                showAddStaffForm -> StaffManagementFormScreen(
                    staff = null,
                    isLoading = false,
                    onBack = { showAddStaffForm = false },
                    onSave = { fullName, email, phone, password, role ->
                        staffViewModel.addStaff(fullName, email, phone, password, role)
                        showAddStaffForm = false
                    }
                )

                showEditStaffForm && selectedStaff != null -> StaffManagementFormScreen(
                    staff = selectedStaff,
                    isLoading = false,
                    onBack = { showEditStaffForm = false },
                    onSave = { fullName, email, phone, _, role ->
                        val updated = selectedStaff!!.copy(
                            fullName = fullName, email = email, phone = phone, role = role
                        )
                        staffViewModel.updateStaff(updated)
                        selectedStaff = updated
                        showEditStaffForm = false
                    }
                )

                currentScreen == "STAFF_LIST" && selectedStaff != null -> {
                    val uiState by staffViewModel.uiState.collectAsState()
                    val latest = uiState.staff.find { it.id == selectedStaff!!.id } ?: selectedStaff!!
                    StaffManagementDetailScreen(
                        staff = latest,
                        isAdmin = isAdmin,
                        onBack = { selectedStaff = null },
                        onEdit = { showEditStaffForm = true },
                        onToggleActive = { staffViewModel.toggleActive(latest) }
                    )
                }

                currentScreen == "STAFF_LIST" -> StaffManagementListScreen(
                    isAdmin = isAdmin,
                    viewModel = staffViewModel,
                    onAddStaff = { showAddStaffForm = true },
                    onOpenStaff = { staff -> selectedStaff = staff }
                )

                // ── Inventory Module (nhóm) ───────────────────────────────────
                currentScreen.startsWith("inventory/") -> InventoryModuleHost(
                    onGoToProducts = { currentScreen = "products" },
                    userRole = inventoryRole,
                    apiService = RetrofitClient.apiService,
                    initialScreen = currentScreen.removePrefix("inventory/"),
                    onReturnToInventoryList = { currentScreen = "inventory/list" },
                    onMenuClick = onMenuClick
                )

                // ── Phiếu xuất kho — màn hình của bạn ────────────────────────
                currentScreen == "receipts/export" -> {
                    if (selectedExportTransactionId != null) {
                        TransactionDetailScreen(
                            transactionId = selectedExportTransactionId!!,
                            viewModel = inventoryViewModel,
                            onBack = { selectedExportTransactionId = null }
                        )
                    } else {
                        TransactionFormScreen(
                            viewModel = inventoryViewModel,
                            onBack = { currentScreen = "dashboard" },
                            onCreatedSuccess = { id -> selectedExportTransactionId = id }
                        )
                    }
                }

                // Lịch sử xuất kho
                currentScreen == "receipts/history" -> TransactionListScreen(
                    viewModel = inventoryViewModel,
                    onBack = { currentScreen = "dashboard" },
                    onOpenDetail = { id ->
                        selectedExportTransactionId = id
                        currentScreen = "receipts/export"
                    }
                )

                // ── Products ──────────────────────────────────────────────────
                currentScreen == "products/detail" && selectedProduct != null ->
                    ProductDetailScreen(
                        product = selectedProduct!!,
                        isAdmin = isAdmin,
                        onBackClick = {
                            selectedProduct = null
                            currentScreen = "products"
                        },
                        onEditClick = { p ->
                            selectedProduct = p
                            currentScreen = "products/edit"
                        },
                        onDeleteClick = {
                            productViewModel.deleteProduct(it)
                            selectedProduct = null
                            currentScreen = "products"
                        },
                        onToggleActiveClick = {
                            productViewModel.toggleActive(it)
                        }
                    )

                currentScreen == "products/edit" && selectedProduct != null ->
                    ProductFormScreen(
                        productToEdit = selectedProduct,
                        categories = productViewModel.categories.value,
                        isSaving = productViewModel.isSaving.value,
                        serverError = productViewModel.serverError.value,
                        onSave = { p ->
                            productViewModel.updateProduct(p)
                            currentScreen = "products/detail"
                        },
                        onBackClick = { currentScreen = "products/detail" }
                    )

                currentScreen == "products/add" ->
                    ProductFormScreen(
                        productToEdit = null,
                        categories = productViewModel.categories.value,
                        isSaving = productViewModel.isSaving.value,
                        serverError = productViewModel.serverError.value,
                        onSave = { p ->
                            productViewModel.addProduct(p)
                            currentScreen = "products"
                        },
                        onBackClick = { currentScreen = "products" }
                    )

                currentScreen == "products/scan" ->
                    BarcodeScannerScreen(
                        onBack = { currentScreen = "products" },
                        onScanned = { currentScreen = "products" }
                    )

                currentScreen == "products" ->
                    ProductListScreen(
                        viewModel = productViewModel,
                        isAdmin = isAdmin,
                        onProductClick = { p ->
                            selectedProduct = p
                            currentScreen = "products/detail"
                        },
                        onAddClick = { currentScreen = "products/add" },
                        onScanClick = { currentScreen = "products/scan" },
                        onMenuClick = onMenuClick
                    )

                // ── Categories ────────────────────────────────────────────────
                currentScreen == "categories/detail" && selectedCategory != null ->
                    CategoryDetailScreen(
                        category = selectedCategory!!,
                        isAdmin = isAdmin,
                        onBackClick = {
                            selectedCategory = null
                            currentScreen = "categories"
                        },
                        onEditClick = { c ->
                            selectedCategory = c
                            currentScreen = "categories/edit"
                        },
                        onDeleteClick = {
                            categoryViewModel.deleteCategory(it)
                            selectedCategory = null
                            currentScreen = "categories"
                        },
                        onToggleActiveClick = { categoryViewModel.toggleActive(it) }
                    )

                currentScreen == "categories/edit" && selectedCategory != null ->
                    CategoryFormScreen(
                        categoryToEdit = selectedCategory,
                        isSaving = categoryViewModel.isSaving.value,
                        serverError = categoryViewModel.serverError.value,
                        onSave = { c ->
                            categoryViewModel.updateCategory(c)
                            currentScreen = "categories/detail"
                        },
                        onBackClick = { currentScreen = "categories/detail" }
                    )

                currentScreen == "categories/add" ->
                    CategoryFormScreen(
                        categoryToEdit = null,
                        isSaving = categoryViewModel.isSaving.value,
                        serverError = categoryViewModel.serverError.value,
                        onSave = { c ->
                            categoryViewModel.addCategory(c)
                            currentScreen = "categories"
                        },
                        onBackClick = { currentScreen = "categories" }
                    )

                currentScreen == "categories" ->
                    CategoryListScreen(
                        viewModel = categoryViewModel,
                        isAdmin = isAdmin,
                        onCategoryClick = { c ->
                            selectedCategory = c
                            currentScreen = "categories/detail"
                        },
                        onAddClick = { currentScreen = "categories/add" },
                        onMenuClick = onMenuClick
                    )

                // ── Suppliers ─────────────────────────────────────────────────
                currentScreen == "suppliers/detail" && selectedSupplier != null ->
                    SupplierDetailScreen(
                        supplier = selectedSupplier!!,
                        isAdmin = isAdmin,
                        onBackClick = {
                            selectedSupplier = null
                            currentScreen = "suppliers"
                        },
                        onEditClick = { s ->
                            selectedSupplier = s
                            currentScreen = "suppliers/edit"
                        },
                        onDeleteClick = {
                            supplierViewModel.deleteSupplier(it)
                            selectedSupplier = null
                            currentScreen = "suppliers"
                        },
                        onToggleActiveClick = { supplierViewModel.toggleActive(it) }
                    )

                currentScreen == "suppliers/edit" && selectedSupplier != null ->
                    SupplierFormScreen(
                        supplierToEdit = selectedSupplier,
                        isSaving = supplierViewModel.isSaving.value,
                        serverError = supplierViewModel.serverError.value,
                        onSave = { s ->
                            supplierViewModel.updateSupplier(s)
                            currentScreen = "suppliers/detail"
                        },
                        onBackClick = { currentScreen = "suppliers/detail" }
                    )

                currentScreen == "suppliers/add" ->
                    SupplierFormScreen(
                        supplierToEdit = null,
                        isSaving = supplierViewModel.isSaving.value,
                        serverError = supplierViewModel.serverError.value,
                        onSave = { s ->
                            supplierViewModel.addSupplier(s)
                            currentScreen = "suppliers"
                        },
                        onBackClick = { currentScreen = "suppliers" }
                    )

                currentScreen == "suppliers" ->
                    SupplierListScreen(
                        viewModel = supplierViewModel,
                        isAdmin = isAdmin,
                        onSupplierClick = { s ->
                            selectedSupplier = s
                            currentScreen = "suppliers/detail"
                        },
                        onAddClick = { currentScreen = "suppliers/add" },
                        onMenuClick = onMenuClick
                    )

                // ── Placeholder cho route chưa làm ───────────────────────────
                else -> PlaceholderScreen(
                    title = when (currentScreen) {
                        "dashboard" -> "Tổng quan"
                        "receipts/import" -> "Phiếu nhập kho"
                        "stock-take" -> "Phiếu kiểm kê"
                        "batches" -> "Quản lý lô hàng"
                        "assistant" -> "Trợ lý AI"
                        else -> "Đang phát triển"
                    },
                    description = "Chức năng đang được phát triển.",
                    onMenuClick = onMenuClick
                )
            }
        }
    }
}
