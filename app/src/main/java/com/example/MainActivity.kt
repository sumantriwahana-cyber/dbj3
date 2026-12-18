package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AddShoppingCart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Kitchen
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.core.common.AppModule
import com.example.core.common.PermissionAction
import com.example.core.common.UserSession
import com.example.core.database.BusinessSettingsEntity
import com.example.core.designsystem.BrandLogoImage
import com.example.core.designsystem.DapurBumbuJawaTheme
import com.example.core.designsystem.LoadingStateView
import com.example.core.security.ThemeModePreference
import com.example.feature.auth.AuthViewModel
import com.example.feature.auth.LoginScreen
import com.example.feature.auth.OwnerBootstrapScreen
import com.example.feature.calendar.CalendarScreen
import com.example.feature.customers.CustomersScreen
import com.example.feature.dashboard.DashboardScreen
import com.example.feature.delivery.DeliveryPickupScreen
import com.example.feature.finance.FinanceScreen
import com.example.feature.inventory.InventoryScreen
import com.example.feature.kitchen.KitchenScreen
import com.example.feature.menu.MenuScreen
import com.example.feature.operations.MainOperationsViewModel
import com.example.feature.orders.OrderDetailScreen
import com.example.feature.orders.OrdersScreen
import com.example.feature.pos.PosScreen
import com.example.feature.settings.AdminSettingsScreen
import com.example.ui.navigation.RouteAdminSettings
import com.example.ui.navigation.RouteCalendar
import com.example.ui.navigation.RouteCustomers
import com.example.ui.navigation.RouteDashboard
import com.example.ui.navigation.RouteDeliveryPickup
import com.example.ui.navigation.RouteFinance
import com.example.ui.navigation.RouteInventory
import com.example.ui.navigation.RouteKitchen
import com.example.ui.navigation.RouteMenu
import com.example.ui.navigation.RouteOrderDetail
import com.example.ui.navigation.RouteOrders
import com.example.ui.navigation.RoutePos
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as DapurBumbuJawaApp).container

        setContent {
            val authVm: AuthViewModel = viewModel(
                factory = AuthViewModel.Factory(container.authRepository, container.settingsBackupRepository)
            )
            val opsVm: MainOperationsViewModel = viewModel(
                factory = MainOperationsViewModel.Factory(
                    container.appContext,
                    container.authRepository,
                    container.catalogAndCustomerRepository,
                    container.orderAndPaymentRepository,
                    container.operationsRepository,
                    container.settingsBackupRepository
                )
            )

            val needsBootstrap by authVm.needsOwnerBootstrap.collectAsStateWithLifecycle()
            val session by authVm.currentSession.collectAsStateWithLifecycle()
            val themeMode by authVm.themeMode.collectAsStateWithLifecycle()
            val settings by authVm.businessSettings.collectAsStateWithLifecycle()
            val authUiState by authVm.uiState.collectAsStateWithLifecycle()

            val isDark = when (themeMode) {
                ThemeModePreference.SYSTEM -> isSystemInDarkTheme()
                ThemeModePreference.LIGHT -> false
                ThemeModePreference.DARK -> true
            }

            DapurBumbuJawaTheme(
                darkTheme = isDark,
                primaryHex = settings.primaryColorHex,
                secondaryHex = settings.secondaryColorHex
            ) {
                when {
                    needsBootstrap == null -> LoadingStateView("Menyiapkan sistem Dapur Bumbu Jawa...")
                    needsBootstrap == true -> {
                        OwnerBootstrapScreen(
                            settings = settings,
                            uiState = authUiState,
                            onCreateOwner = authVm::bootstrapOwner
                        )
                    }
                    session == null -> {
                        LoginScreen(
                            settings = settings,
                            uiState = authUiState,
                            onLogin = authVm::login
                        )
                    }
                    else -> {
                        AuthenticatedAppShell(
                            session = session!!,
                            settings = settings,
                            themeMode = themeMode,
                            opsVm = opsVm,
                            onLogout = authVm::logout
                        )
                    }
                }
            }
        }
    }
}

private data class NavDestinationItem(
    val route: Any,
    val label: String,
    val icon: ImageVector,
    val testTag: String,
    val isVisible: (UserSession) -> Boolean
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedAppShell(
    session: UserSession,
    settings: BusinessSettingsEntity,
    themeMode: ThemeModePreference,
    opsVm: MainOperationsViewModel,
    onLogout: () -> Unit
) {
    val navController = rememberNavController()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val orders by opsVm.orders.collectAsStateWithLifecycle()
    val categories by opsVm.categories.collectAsStateWithLifecycle()
    val products by opsVm.products.collectAsStateWithLifecycle()
    val customerStats by opsVm.customerStats.collectAsStateWithLifecycle()
    val customers by opsVm.customers.collectAsStateWithLifecycle()
    val payments by opsVm.payments.collectAsStateWithLifecycle()
    val expenses by opsVm.expenses.collectAsStateWithLifecycle()
    val inventory by opsVm.inventory.collectAsStateWithLifecycle()
    val stockMovements by opsVm.stockMovements.collectAsStateWithLifecycle()
    val recipes by opsVm.recipes.collectAsStateWithLifecycle()
    val users by opsVm.users.collectAsStateWithLifecycle()
    val roles by opsVm.roles.collectAsStateWithLifecycle()
    val permissions by opsVm.permissions.collectAsStateWithLifecycle()
    val rolePermissions by opsVm.rolePermissions.collectAsStateWithLifecycle()
    val backupHistory by opsVm.backupHistory.collectAsStateWithLifecycle()
    val syncQueue by opsVm.syncQueue.collectAsStateWithLifecycle()
    val pendingSyncCount by opsVm.pendingSyncCount.collectAsStateWithLifecycle()
    val auditLogs by opsVm.auditLogs.collectAsStateWithLifecycle()
    val loginHistory by opsVm.loginHistory.collectAsStateWithLifecycle()
    val uiMessage by opsVm.uiMessage.collectAsStateWithLifecycle()
    val scheduleAnalysis by opsVm.scheduleAnalysis.collectAsStateWithLifecycle()

    LaunchedEffect(uiMessage) {
        uiMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg.message)
            opsVm.consumeMessage()
        }
    }

    val allDestinations = remember {
        listOf(
            NavDestinationItem(RouteDashboard, "Dashboard", Icons.Outlined.Dashboard, "nav_dashboard") { true },
            NavDestinationItem(RoutePos, "POS Kasir", Icons.Outlined.AddShoppingCart, "nav_pos") {
                it.hasPermission(AppModule.ORDERS, PermissionAction.CREATE)
            },
            NavDestinationItem(RouteOrders, "Pesanan", Icons.AutoMirrored.Outlined.ReceiptLong, "nav_orders") {
                it.canViewModule(AppModule.ORDERS)
            },
            NavDestinationItem(RouteKitchen, "Dapur KDS", Icons.Outlined.Kitchen, "nav_kitchen") {
                it.canViewModule(AppModule.KITCHEN)
            },
            NavDestinationItem(RouteDeliveryPickup, "Delivery & Pickup", Icons.Outlined.LocalShipping, "nav_delivery") {
                it.canViewModule(AppModule.DELIVERY)
            },
            NavDestinationItem(RouteMenu, "Menu", Icons.Outlined.RestaurantMenu, "nav_menu") {
                it.canViewModule(AppModule.MENU)
            },
            NavDestinationItem(RouteCustomers, "Pelanggan", Icons.Outlined.Group, "nav_customers") {
                it.canViewModule(AppModule.CUSTOMERS)
            },
            NavDestinationItem(RouteCalendar, "Kalender", Icons.Outlined.CalendarMonth, "nav_calendar") {
                it.canViewModule(AppModule.CALENDAR)
            },
            NavDestinationItem(RouteFinance, "Keuangan & Laporan", Icons.Outlined.AccountBalanceWallet, "nav_finance") {
                it.canViewModule(AppModule.PAYMENTS) || it.canViewModule(AppModule.EXPENSES) || it.canViewModule(AppModule.REPORTS)
            },
            NavDestinationItem(RouteInventory, "Inventory", Icons.Outlined.Inventory2, "nav_inventory") {
                it.canViewModule(AppModule.INVENTORY)
            },
            NavDestinationItem(RouteAdminSettings, "Pengaturan & Akun", Icons.Outlined.Settings, "nav_settings") { true }
        )
    }

    val visibleDestinations = remember(session) {
        allDestinations.filter { it.isVisible(session) }
    }
    val bottomDestinations = remember(visibleDestinations) {
        visibleDestinations.take(4) + visibleDestinations.last()
    }.distinctBy { it.testTag }

    val backStack by navController.currentBackStackEntryAsState()
    val currentDest = backStack?.destination

    val currentTitle = when {
        currentDest?.hasRoute<RoutePos>() == true -> "POS Kasir"
        currentDest?.hasRoute<RouteOrders>() == true -> "Daftar Pesanan"
        currentDest?.hasRoute<RouteOrderDetail>() == true -> "Detail Pesanan"
        currentDest?.hasRoute<RouteMenu>() == true -> "Manajemen Menu"
        currentDest?.hasRoute<RouteCustomers>() == true -> "Pelanggan (CRM)"
        currentDest?.hasRoute<RouteKitchen>() == true -> "Kitchen Display System"
        currentDest?.hasRoute<RouteDeliveryPickup>() == true -> "Delivery & Pickup"
        currentDest?.hasRoute<RouteCalendar>() == true -> "Kalender Operasional"
        currentDest?.hasRoute<RouteFinance>() == true -> "Keuangan & Laporan"
        currentDest?.hasRoute<RouteInventory>() == true -> "Inventory Bahan Baku"
        currentDest?.hasRoute<RouteAdminSettings>() == true -> "Pengaturan & Administrasi"
        else -> settings.businessName
    }

    fun navigateSingleTop(route: Any) {
        navController.navigate(route) {
            popUpTo(RouteDashboard) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val isDetailRoute = currentDest?.hasRoute<RouteOrderDetail>() == true

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(modifier = Modifier.width(300.dp)) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BrandLogoImage(logoUri = settings.logoUrl, size = 48.dp)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(settings.businessName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${session.name} (${session.roleName})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(8.dp))
                    visibleDestinations.forEach { dest ->
                        val selected = currentDest?.hasRoute(dest.route::class) == true
                        NavigationDrawerItem(
                            label = { Text(dest.label) },
                            icon = { Icon(dest.icon, dest.label) },
                            selected = selected,
                            onClick = {
                                scope.launch { drawerState.close() }
                                navigateSingleTop(dest.route)
                            },
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 700.dp

            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    if (!isDetailRoute) {
                        TopAppBar(
                            title = {
                                Text(
                                    text = currentTitle,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            navigationIcon = {
                                IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier.testTag("open_drawer_btn")
                                ) {
                                    Icon(Icons.Outlined.Menu, "Menu Navigasi")
                                }
                            }
                        )
                    }
                },
                bottomBar = {
                    if (!useRail && !isDetailRoute) {
                        NavigationBar {
                            bottomDestinations.forEach { dest ->
                                val selected = currentDest?.hasRoute(dest.route::class) == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateSingleTop(dest.route) },
                                    icon = { Icon(dest.icon, dest.label) },
                                    label = {
                                        Text(
                                            text = dest.label.substringBefore(" "),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail && !isDetailRoute) {
                        NavigationRail(modifier = Modifier.fillMaxHeight()) {
                            visibleDestinations.take(7).forEach { dest ->
                                val selected = currentDest?.hasRoute(dest.route::class) == true
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateSingleTop(dest.route) },
                                    icon = { Icon(dest.icon, dest.label) },
                                    label = { Text(dest.label.substringBefore(" "), maxLines = 1) }
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        NavHost(navController = navController, startDestination = RouteDashboard) {
                            composable<RouteDashboard> {
                                DashboardScreen(
                                    session = session,
                                    settings = settings,
                                    orders = orders,
                                    pendingSyncCount = pendingSyncCount,
                                    computeReport = { p, b -> opsVm.computeReport(p, b) },
                                    onNavigatePos = { navigateSingleTop(RoutePos) },
                                    onNavigateOrders = { navigateSingleTop(RouteOrders) },
                                    onNavigateMenu = { navigateSingleTop(RouteMenu) },
                                    onNavigateCustomers = { navigateSingleTop(RouteCustomers) },
                                    onNavigateKitchen = { navigateSingleTop(RouteKitchen) },
                                    onNavigateCalendar = { navigateSingleTop(RouteCalendar) },
                                    onNavigateFinance = { navigateSingleTop(RouteFinance) },
                                    onNavigateUsers = { navigateSingleTop(RouteAdminSettings) }
                                )
                            }
                            composable<RoutePos> {
                                PosScreen(
                                    session = session,
                                    settings = settings,
                                    categories = categories,
                                    products = products,
                                    customers = customers,
                                    scheduleAnalysis = scheduleAnalysis,
                                    onEvaluateSchedule = opsVm::checkScheduleConflict,
                                    onQuickAddCustomer = { name, wa, addr, onSaved ->
                                        opsVm.saveCustomer(session, null, name, wa, addr, "", "", "Gresik", "", "", "", onSaved)
                                    },
                                    onCreateOrder = { cust, type, sDate, sTime, items, disc, dFee, tax, cNotes, kNotes, dIn, pIn, payAmt, payMethod, payType, initStatus, urgent, onCreated ->
                                        opsVm.createOrder(session, cust, type, sDate, sTime, items, disc, dFee, tax, cNotes, kNotes, dIn, pIn, payAmt, payMethod, payType, initStatus, urgent, onCreated)
                                    },
                                    onPrintOrder = { act, ow, fmt -> opsVm.printOrShareReceipt(act, ow, fmt, true) },
                                    onWhatsAppOrder = opsVm::openWhatsAppConfirm,
                                    onGoToMenu = { navigateSingleTop(RouteMenu) },
                                    onOrderCreatedNavigate = { id -> navController.navigate(RouteOrderDetail(id)) }
                                )
                            }
                            composable<RouteOrders> {
                                OrdersScreen(
                                    session = session,
                                    orders = orders,
                                    onOpenOrderDetail = { id -> navController.navigate(RouteOrderDetail(id)) },
                                    onCreateNewOrder = { navigateSingleTop(RoutePos) }
                                )
                            }
                            composable<RouteOrderDetail> { entry ->
                                val key = entry.toRoute<RouteOrderDetail>()
                                val detail = orders.find { it.order.id == key.orderId }
                                OrderDetailScreen(
                                    session = session,
                                    orderWithDetails = detail,
                                    onBack = { navController.popBackStack() },
                                    onTransitionStatus = { st, notes -> opsVm.transitionOrderStatus(session, key.orderId, st, notes) },
                                    onRecordPayment = { amt, m, t, ref, n -> opsVm.recordPayment(session, key.orderId, amt, m, t, ref, n) },
                                    onPrintReceipt = { act, fmt, printMode ->
                                        detail?.let { opsVm.printOrShareReceipt(act, it, fmt, printMode) }
                                    },
                                    onShareThermalText = { w -> detail?.let { opsVm.shareEscPosText(it, w) } },
                                    onWhatsAppConfirm = { detail?.let(opsVm::openWhatsAppConfirm) },
                                    onWhatsAppPaymentReminder = { detail?.let(opsVm::openWhatsAppPaymentReminder) },
                                    onOpenMaps = opsVm::openMaps
                                )
                            }
                            composable<RouteMenu> {
                                MenuScreen(
                                    session = session,
                                    categories = categories,
                                    products = products,
                                    inventory = inventory,
                                    recipes = recipes,
                                    onSaveCategory = { id, n, d, act -> opsVm.saveCategory(session, id, n, d, act) },
                                    onSaveProduct = { eid, sku, n, cid, d, img, s, c, u, act, av, seas, pkg, cust, mins, trk, stk, nts ->
                                        opsVm.saveProduct(session, eid, sku, n, cid, d, img, s, c, u, act, av, seas, pkg, cust, mins, trk, stk, nts)
                                    },
                                    onDuplicateProduct = { opsVm.duplicateProduct(session, it) },
                                    onDeleteProduct = { opsVm.deleteProduct(session, it) },
                                    onSaveRecipeItem = { pid, iid, q -> opsVm.saveRecipeItem(session, pid, iid, q) },
                                    onDeleteRecipeItem = { opsVm.deleteRecipeItem(session, it) }
                                )
                            }
                            composable<RouteCustomers> {
                                CustomersScreen(
                                    session = session,
                                    customerStats = customerStats,
                                    orders = orders,
                                    onSaveCustomer = { eid, n, wa, addr, sub, dist, city, post, lmk, nts ->
                                        opsVm.saveCustomer(session, eid, n, wa, addr, sub, dist, city, post, lmk, nts)
                                    },
                                    onOpenOrderDetail = { id -> navController.navigate(RouteOrderDetail(id)) },
                                    onOpenWhatsApp = opsVm::openWhatsAppDirect,
                                    onExportCustomers = { type, h, r ->
                                        opsVm.exportReport(type, "Daftar_Pelanggan", h, r, r.map { it.joinToString(" | ") })
                                    }
                                )
                            }
                            composable<RouteKitchen> {
                                KitchenScreen(
                                    session = session,
                                    orders = orders,
                                    onTransitionStatus = { id, st -> opsVm.transitionOrderStatus(session, id, st, "Update KDS Dapur") },
                                    onOpenOrderDetail = { id -> navController.navigate(RouteOrderDetail(id)) }
                                )
                            }
                            composable<RouteDeliveryPickup> {
                                DeliveryPickupScreen(
                                    session = session,
                                    orders = orders,
                                    users = users,
                                    onAssignCourier = { oid, cid, cname -> opsVm.assignCourier(session, oid, cid, cname) },
                                    onUpdateDeliveryStatus = { oid, st, n -> opsVm.updateDeliveryStatus(session, oid, st, n) },
                                    onUpdatePickupStatus = { oid, st -> opsVm.updatePickupStatus(session, oid, st) },
                                    onOpenMaps = opsVm::openMaps,
                                    onOpenWhatsApp = opsVm::openWhatsAppDirect,
                                    onOpenScheduleReminder = opsVm::openWhatsAppScheduleReminder,
                                    onOpenOrderDetail = { id -> navController.navigate(RouteOrderDetail(id)) }
                                )
                            }
                            composable<RouteCalendar> {
                                CalendarScreen(
                                    session = session,
                                    settings = settings,
                                    orders = orders,
                                    onRescheduleOrder = { oid, nd, nt -> opsVm.updateOrderSchedule(session, oid, nd, nt) },
                                    onOpenOrderDetail = { id -> navController.navigate(RouteOrderDetail(id)) }
                                )
                            }
                            composable<RouteFinance> {
                                FinanceScreen(
                                    session = session,
                                    orders = orders,
                                    payments = payments,
                                    expenses = expenses,
                                    computeReport = opsVm::computeReport,
                                    onOpenOrderDetail = { id -> navController.navigate(RouteOrderDetail(id)) },
                                    onWhatsAppTagih = opsVm::openWhatsAppPaymentReminder,
                                    onSaveExpense = { eid, cat, d, amt, m, n -> opsVm.saveExpense(session, eid, cat, d, amt, m, n) },
                                    onApproveExpense = { exp, ok -> opsVm.approveExpense(session, exp, ok) },
                                    onExportReport = opsVm::exportReport
                                )
                            }
                            composable<RouteInventory> {
                                InventoryScreen(
                                    session = session,
                                    settings = settings,
                                    inventory = inventory,
                                    movements = stockMovements,
                                    onToggleModule = { en, auto ->
                                        opsVm.updateBusinessSettings(session, settings.copy(inventoryModuleEnabled = en, autoDeductStockOnProduction = auto))
                                    },
                                    onSaveInventory = { eid, n, c, q, u, min, cost, sup, exp ->
                                        opsVm.saveInventoryItem(session, eid, n, c, q, u, min, cost, sup, exp)
                                    },
                                    onRecordMovement = { iid, t, q, n -> opsVm.recordStockMovement(session, iid, t, q, n) },
                                    onExportInventory = { h, r ->
                                        opsVm.exportReport("XLSX", "Laporan_Stok_Inventory", h, r, r.map { it.joinToString(" | ") })
                                    }
                                )
                            }
                            composable<RouteAdminSettings> {
                                AdminSettingsScreen(
                                    session = session,
                                    settings = settings,
                                    themeMode = themeMode,
                                    users = users,
                                    roles = roles,
                                    permissions = permissions,
                                    rolePermissions = rolePermissions,
                                    backupHistory = backupHistory,
                                    syncQueue = syncQueue,
                                    auditLogs = auditLogs,
                                    loginHistory = loginHistory,
                                    onChangeThemeMode = opsVm::setThemeMode,
                                    onChangeOwnPassword = { cur, np -> opsVm.changeOwnPassword(session, cur, np) },
                                    onLogout = onLogout,
                                    onCreateUser = { n, u, e, p, rid -> opsVm.createStaffUser(session, n, u, e, p, rid) },
                                    onToggleUserActive = { uid, act -> opsVm.toggleUserActive(session, uid, act) },
                                    onResetPassword = { uid, np -> opsVm.resetStaffPassword(session, uid, np) },
                                    onCreateCustomRole = { n, d, pids -> opsVm.createCustomRole(session, n, d, pids) },
                                    onUpdateRolePermissions = { rid, pids -> opsVm.updateRolePermissions(session, rid, pids) },
                                    onUpdateSettings = { updated -> opsVm.updateBusinessSettings(session, updated) },
                                    onTriggerSync = opsVm::triggerManualCloudSync,
                                    onCreateBackup = { share -> opsVm.createBackupAndShare(session, share) },
                                    onRestoreBackupJson = { raw -> opsVm.restoreFromJson(session, raw) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
