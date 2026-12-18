package com.example.feature.operations

import android.app.Activity
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.core.common.DeliveryStatus
import com.example.core.common.ExpenseCategory
import com.example.core.common.Formatters
import com.example.core.common.OrderStatus
import com.example.core.common.OrderType
import com.example.core.common.PaymentMethod
import com.example.core.common.PaymentType
import com.example.core.common.PickupStatus
import com.example.core.common.ReceiptFormat
import com.example.core.common.ReportBasis
import com.example.core.common.ReportPeriod
import com.example.core.common.UserSession
import com.example.core.database.AuditLogEntity
import com.example.core.database.BackupHistoryEntity
import com.example.core.database.BusinessSettingsEntity
import com.example.core.database.CustomerEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.InventoryEntity
import com.example.core.database.LoginHistoryEntity
import com.example.core.database.MenuCategoryEntity
import com.example.core.database.OrderWithDetails
import com.example.core.database.PaymentEntity
import com.example.core.database.PermissionEntity
import com.example.core.database.ProductEntity
import com.example.core.database.ProductRecipeEntity
import com.example.core.database.RoleEntity
import com.example.core.database.RolePermissionEntity
import com.example.core.database.StockMovementEntity
import com.example.core.database.SyncQueueEntity
import com.example.core.database.UserEntity
import com.example.core.network.SyncWorker
import com.example.core.security.ThemeModePreference
import com.example.core.utils.ExportPrintHelper
import com.example.core.utils.MapsHelper
import com.example.core.utils.WhatsAppHelper
import com.example.data.repository.AuthRepository
import com.example.data.repository.BusinessReportSummary
import com.example.data.repository.CatalogAndCustomerRepository
import com.example.data.repository.CustomerWithStats
import com.example.data.repository.DeliveryFormInput
import com.example.data.repository.OperationsRepository
import com.example.data.repository.OrderAndPaymentRepository
import com.example.data.repository.OrderItemInput
import com.example.data.repository.PickupFormInput
import com.example.data.repository.ReportCalculator
import com.example.data.repository.ScheduleAnalysis
import com.example.data.repository.SettingsBackupRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OperationsUiMessage(
    val message: String,
    val isError: Boolean = false
)

class MainOperationsViewModel(
    private val appContext: Context,
    private val authRepo: AuthRepository,
    private val catalogRepo: CatalogAndCustomerRepository,
    private val orderRepo: OrderAndPaymentRepository,
    private val opsRepo: OperationsRepository,
    private val settingsBackupRepo: SettingsBackupRepository
) : ViewModel() {

    val orders: StateFlow<List<OrderWithDetails>> = orderRepo.observeAllOrders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categories: StateFlow<List<MenuCategoryEntity>> = catalogRepo.observeCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val products: StateFlow<List<ProductEntity>> = catalogRepo.observeProducts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customers: StateFlow<List<CustomerEntity>> = catalogRepo.observeCustomers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customerStats: StateFlow<List<CustomerWithStats>> = combine(customers, orders) { custs, ords ->
        catalogRepo.computeCustomerStats(custs, ords.map { it.order })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val payments: StateFlow<List<PaymentEntity>> = orderRepo.observeAllPayments()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val expenses: StateFlow<List<ExpenseEntity>> = opsRepo.observeExpenses()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val inventory: StateFlow<List<InventoryEntity>> = opsRepo.observeInventory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val stockMovements: StateFlow<List<StockMovementEntity>> = opsRepo.observeStockMovements()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recipes: StateFlow<List<ProductRecipeEntity>> = catalogRepo.observeRecipes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val businessSettings: StateFlow<BusinessSettingsEntity> = settingsBackupRepo.observeBusinessSettings()
        .map { it ?: BusinessSettingsEntity() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BusinessSettingsEntity())

    val users: StateFlow<List<UserEntity>> = authRepo.observeAllUsers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val roles: StateFlow<List<RoleEntity>> = authRepo.observeAllRoles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val permissions: StateFlow<List<PermissionEntity>> = authRepo.observeAllPermissions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val rolePermissions: StateFlow<List<RolePermissionEntity>> = authRepo.observeAllRolePermissions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val backupHistory: StateFlow<List<BackupHistoryEntity>> = settingsBackupRepo.observeBackupHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val syncQueue: StateFlow<List<SyncQueueEntity>> = settingsBackupRepo.observeSyncQueue()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pendingSyncCount: StateFlow<Int> = settingsBackupRepo.observePendingSyncCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val loginHistory: StateFlow<List<LoginHistoryEntity>> = authRepo.observeLoginHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val auditLogs: StateFlow<List<AuditLogEntity>> = authRepo.observeAuditLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _uiMessage = MutableStateFlow<OperationsUiMessage?>(null)
    val uiMessage: StateFlow<OperationsUiMessage?> = _uiMessage.asStateFlow()

    private val _scheduleAnalysis = MutableStateFlow<ScheduleAnalysis?>(null)
    val scheduleAnalysis: StateFlow<ScheduleAnalysis?> = _scheduleAnalysis.asStateFlow()

    fun consumeMessage() {
        _uiMessage.value = null
    }

    private fun postSuccess(msg: String) {
        _uiMessage.value = OperationsUiMessage(msg, isError = false)
    }

    private fun postError(err: Throwable, fallback: String = "Terjadi kesalahan.") {
        _uiMessage.value = OperationsUiMessage(err.message ?: fallback, isError = true)
    }

    fun checkScheduleConflict(dateIso: String, timeHhMm: String) {
        viewModelScope.launch {
            _scheduleAnalysis.value = orderRepo.evaluateScheduleConflict(dateIso, timeHhMm)
        }
    }

    fun createOrder(
        actor: UserSession,
        customer: CustomerEntity,
        orderType: OrderType,
        scheduledDate: String,
        scheduledTime: String,
        items: List<OrderItemInput>,
        discount: Double,
        deliveryFee: Double,
        applyTax: Boolean,
        customerNotes: String,
        kitchenNotes: String,
        deliveryInput: DeliveryFormInput?,
        pickupInput: PickupFormInput?,
        initialPaymentAmount: Double,
        initialPaymentMethod: PaymentMethod,
        initialPaymentType: PaymentType,
        initialStatus: OrderStatus,
        isUrgent: Boolean,
        onCreated: (OrderWithDetails) -> Unit = {}
    ) {
        viewModelScope.launch {
            orderRepo.createOrder(
                actor = actor,
                customer = customer,
                orderType = orderType,
                scheduledDate = scheduledDate,
                scheduledTime = scheduledTime,
                items = items,
                discount = discount,
                deliveryFee = deliveryFee,
                applyTax = applyTax,
                customerNotes = customerNotes,
                kitchenNotes = kitchenNotes,
                deliveryInput = deliveryInput,
                pickupInput = pickupInput,
                initialPaymentAmount = initialPaymentAmount,
                initialPaymentMethod = initialPaymentMethod,
                initialPaymentType = initialPaymentType,
                initialStatus = initialStatus,
                isUrgent = isUrgent
            ).onSuccess { created ->
                postSuccess("Pesanan ${created.order.orderNumber} tersimpan.")
                onCreated(created)
            }.onFailure { postError(it, "Gagal menyimpan pesanan.") }
        }
    }

    fun transitionOrderStatus(actor: UserSession, orderId: String, newStatus: OrderStatus, notes: String = "") {
        viewModelScope.launch {
            orderRepo.transitionOrderStatus(actor, orderId, newStatus, notes)
                .onSuccess { postSuccess("Status pesanan diperbarui ke ${newStatus.label}.") }
                .onFailure { postError(it) }
        }
    }

    fun updateOrderSchedule(actor: UserSession, orderId: String, newDate: String, newTime: String) {
        viewModelScope.launch {
            orderRepo.updateOrderSchedule(actor, orderId, newDate, newTime)
                .onSuccess { postSuccess("Jadwal pesanan diperbarui.") }
                .onFailure { postError(it) }
        }
    }

    fun recordPayment(
        actor: UserSession,
        orderId: String,
        amount: Double,
        method: PaymentMethod,
        type: PaymentType,
        referenceNumber: String,
        notes: String
    ) {
        viewModelScope.launch {
            orderRepo.recordPayment(actor, orderId, amount, method, type, referenceNumber, notes)
                .onSuccess { postSuccess("${type.label} sebesar ${Formatters.formatRupiah(amount)} tercatat.") }
                .onFailure { postError(it) }
        }
    }

    fun saveCategory(actor: UserSession, id: String?, name: String, description: String, isActive: Boolean) {
        viewModelScope.launch {
            catalogRepo.saveCategory(actor, id, name, description, isActive)
                .onSuccess { postSuccess("Kategori ${it.name} tersimpan.") }
                .onFailure { postError(it) }
        }
    }

    fun saveProduct(
        actor: UserSession,
        existingId: String?,
        sku: String,
        name: String,
        categoryId: String,
        description: String,
        imageUrl: String?,
        sellingPrice: Double,
        costPrice: Double,
        unit: String,
        isActive: Boolean,
        isAvailable: Boolean,
        isSeasonal: Boolean,
        isPackage: Boolean,
        isCustom: Boolean,
        estimatedPrepMinutes: Int,
        stockTrackingEnabled: Boolean,
        stockQty: Double,
        notes: String
    ) {
        viewModelScope.launch {
            catalogRepo.saveProduct(
                actor, existingId, sku, name, categoryId, description, imageUrl,
                sellingPrice, costPrice, unit, isActive, isAvailable, isSeasonal,
                isPackage, isCustom, estimatedPrepMinutes, stockTrackingEnabled, stockQty, notes
            ).onSuccess { postSuccess("Menu ${it.name} tersimpan.") }
                .onFailure { postError(it) }
        }
    }

    fun duplicateProduct(actor: UserSession, source: ProductEntity) {
        viewModelScope.launch {
            catalogRepo.duplicateProduct(actor, source)
                .onSuccess { postSuccess("Menu diduplikasi: ${it.name}.") }
                .onFailure { postError(it) }
        }
    }

    fun deleteProduct(actor: UserSession, productId: String) {
        viewModelScope.launch {
            catalogRepo.deleteProduct(actor, productId)
                .onSuccess { postSuccess("Menu dihapus.") }
                .onFailure { postError(it) }
        }
    }

    fun saveRecipeItem(actor: UserSession, productId: String, inventoryId: String, qty: Double) {
        viewModelScope.launch {
            catalogRepo.saveRecipeItem(actor, productId, inventoryId, qty)
                .onSuccess { postSuccess("Resep/BOM bahan ditambahkan.") }
                .onFailure { postError(it) }
        }
    }

    fun deleteRecipeItem(actor: UserSession, recipeId: String) {
        viewModelScope.launch {
            catalogRepo.deleteRecipeItem(actor, recipeId)
                .onSuccess { postSuccess("Item resep dihapus.") }
                .onFailure { postError(it) }
        }
    }

    fun saveCustomer(
        actor: UserSession,
        existingId: String?,
        name: String,
        whatsapp: String,
        address: String,
        subdistrict: String,
        district: String,
        city: String,
        postalCode: String,
        landmark: String,
        notes: String,
        onSaved: (CustomerEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            catalogRepo.saveCustomer(
                actor, existingId, name, whatsapp, address, subdistrict,
                district, city, postalCode, landmark, notes
            ).onSuccess {
                postSuccess("Pelanggan ${it.name} tersimpan.")
                onSaved(it)
            }.onFailure { postError(it) }
        }
    }

    fun assignCourier(actor: UserSession, orderId: String, courierId: String, courierName: String) {
        viewModelScope.launch {
            opsRepo.assignCourier(actor, orderId, courierId, courierName)
                .onSuccess { postSuccess("Kurir $courierName ditugaskan.") }
                .onFailure { postError(it) }
        }
    }

    fun updateDeliveryStatus(actor: UserSession, orderId: String, status: DeliveryStatus, notes: String = "") {
        viewModelScope.launch {
            opsRepo.updateDeliveryStatus(actor, orderId, status, notes)
                .onSuccess { postSuccess("Status pengiriman: ${status.label}.") }
                .onFailure { postError(it) }
        }
    }

    fun updatePickupStatus(actor: UserSession, orderId: String, status: PickupStatus) {
        viewModelScope.launch {
            opsRepo.updatePickupStatus(actor, orderId, status)
                .onSuccess { postSuccess("Status pickup: ${status.label}.") }
                .onFailure { postError(it) }
        }
    }

    fun saveInventoryItem(
        actor: UserSession,
        existingId: String?,
        name: String,
        category: String,
        quantity: Double,
        unit: String,
        minimumStock: Double,
        costPrice: Double,
        supplier: String,
        expirationDate: String
    ) {
        viewModelScope.launch {
            opsRepo.saveInventoryItem(
                actor, existingId, name, category, quantity, unit, minimumStock, costPrice, supplier, expirationDate
            ).onSuccess { postSuccess("Bahan ${it.ingredientName} tersimpan.") }
                .onFailure { postError(it) }
        }
    }

    fun recordStockMovement(actor: UserSession, inventoryId: String, type: String, qty: Double, notes: String) {
        viewModelScope.launch {
            opsRepo.recordStockMovement(actor, inventoryId, type, qty, notes)
                .onSuccess { postSuccess("Stok diperbarui ($type).") }
                .onFailure { postError(it) }
        }
    }

    fun saveExpense(
        actor: UserSession,
        existingId: String?,
        category: ExpenseCategory,
        description: String,
        amount: Double,
        paymentMethod: PaymentMethod,
        notes: String
    ) {
        viewModelScope.launch {
            opsRepo.saveExpense(actor, existingId, category, description, amount, paymentMethod, notes)
                .onSuccess { postSuccess("Pengeluaran tercatat.") }
                .onFailure { postError(it) }
        }
    }

    fun approveExpense(actor: UserSession, expense: ExpenseEntity, approved: Boolean) {
        viewModelScope.launch {
            opsRepo.approveExpense(actor, expense, approved)
                .onSuccess { postSuccess(if (approved) "Pengeluaran disetujui." else "Pengeluaran ditolak.") }
                .onFailure { postError(it) }
        }
    }

    fun computeReport(
        period: ReportPeriod,
        basis: ReportBasis,
        customStartIso: String = "",
        customEndIso: String = ""
    ): BusinessReportSummary {
        val (start, end) = ReportCalculator.computeDateRange(period, customStartIso, customEndIso)
        return ReportCalculator.calculate(orders.value, payments.value, expenses.value, start, end, basis)
    }

    fun createStaffUser(actor: UserSession, name: String, username: String, email: String, password: String, roleId: String) {
        viewModelScope.launch {
            authRepo.createStaffUser(actor, name, username, email, password, roleId)
                .onSuccess { postSuccess("Akun staff ${it.name} dibuat.") }
                .onFailure { postError(it) }
        }
    }

    fun toggleUserActive(actor: UserSession, userId: String, active: Boolean) {
        viewModelScope.launch {
            authRepo.toggleUserActive(actor, userId, active)
                .onSuccess { postSuccess(if (active) "User diaktifkan." else "User dinonaktifkan.") }
                .onFailure { postError(it) }
        }
    }

    fun resetStaffPassword(actor: UserSession, userId: String, newPassword: String) {
        viewModelScope.launch {
            authRepo.resetStaffPassword(actor, userId, newPassword)
                .onSuccess { postSuccess("Password user berhasil direset.") }
                .onFailure { postError(it) }
        }
    }

    fun updateUserRole(actor: UserSession, userId: String, newRoleId: String) {
        viewModelScope.launch {
            authRepo.updateUserRole(actor, userId, newRoleId)
                .onSuccess { postSuccess("Role user diperbarui.") }
                .onFailure { postError(it) }
        }
    }

    fun createCustomRole(actor: UserSession, name: String, desc: String, permissionIds: List<String>) {
        viewModelScope.launch {
            authRepo.createCustomRole(actor, name, desc, permissionIds)
                .onSuccess { postSuccess("Role kustom ${it.name} dibuat.") }
                .onFailure { postError(it) }
        }
    }

    fun updateRolePermissions(actor: UserSession, roleId: String, permissionIds: List<String>) {
        viewModelScope.launch {
            authRepo.updateRolePermissions(actor, roleId, permissionIds)
                .onSuccess { postSuccess("Hak akses role diperbarui.") }
                .onFailure { postError(it) }
        }
    }

    fun changeOwnPassword(actor: UserSession, current: String, newPass: String) {
        viewModelScope.launch {
            authRepo.changeOwnPassword(actor, current, newPass)
                .onSuccess { postSuccess("Password berhasil diperbarui.") }
                .onFailure { postError(it) }
        }
    }

    fun setThemeMode(mode: ThemeModePreference) {
        viewModelScope.launch { authRepo.setThemeMode(mode) }
    }

    fun updateBusinessSettings(actor: UserSession, updated: BusinessSettingsEntity) {
        viewModelScope.launch {
            settingsBackupRepo.updateBusinessSettings(actor, updated)
                .onSuccess { postSuccess("Pengaturan bisnis & branding tersimpan.") }
                .onFailure { postError(it) }
        }
    }

    fun createBackupAndShare(actor: UserSession, shareImmediately: Boolean = false) {
        viewModelScope.launch {
            settingsBackupRepo.createFullBackup(actor, "MANUAL")
                .onSuccess { (file, _) ->
                    postSuccess("Backup tersimpan: ${file.name}")
                    if (shareImmediately) {
                        ExportPrintHelper.shareFile(appContext, file, "application/json", "Bagikan Backup Database")
                    }
                }
                .onFailure { postError(it) }
        }
    }

    fun restoreFromJson(actor: UserSession, rawJson: String) {
        viewModelScope.launch {
            settingsBackupRepo.restoreFromBackupJson(actor, rawJson)
                .onSuccess { count -> postSuccess("Restore berhasil: $count data dipulihkan.") }
                .onFailure { postError(it, "File backup tidak valid.") }
        }
    }

    fun triggerManualCloudSync() {
        val req = OneTimeWorkRequestBuilder<SyncWorker>().build()
        WorkManager.getInstance(appContext).enqueue(req)
        postSuccess("Sinkronisasi cloud dijadwalkan di latar belakang.")
    }

    // Export / Print / WhatsApp / Maps Helpers
    fun printOrShareReceipt(
        activity: Activity?,
        order: OrderWithDetails,
        format: ReceiptFormat,
        printMode: Boolean
    ) {
        ExportPrintHelper.generateReceiptPdf(appContext, order, businessSettings.value, format)
            .onSuccess { file ->
                if (printMode && activity != null) {
                    ExportPrintHelper.printPdfFile(activity, file, "Nota_${order.order.orderNumber}")
                } else {
                    ExportPrintHelper.shareFile(appContext, file, "application/pdf", "Bagikan Nota ${order.order.orderNumber}")
                }
            }
            .onFailure { postError(it, "Gagal membuat nota PDF.") }
    }

    fun shareEscPosText(order: OrderWithDetails, widthChars: Int) {
        val text = ExportPrintHelper.buildEscPosTextReceipt(order, businessSettings.value, widthChars)
        val file = java.io.File(appContext.cacheDir, "exports/Thermal_${order.order.orderNumber}.txt").apply {
            parentFile?.mkdirs()
            writeText(text)
        }
        ExportPrintHelper.shareFile(appContext, file, "text/plain", "Cetak / Kirim Teks Thermal")
    }

    fun exportReport(
        type: String, // PDF, CSV, XLSX
        reportTitle: String,
        headers: List<String>,
        rows: List<List<String>>,
        summaryLines: List<String>
    ) {
        val stamp = Formatters.orderDateStamp()
        val fileName = "${reportTitle.replace(" ", "_")}_$stamp"
        val res = when (type) {
            "PDF" -> ExportPrintHelper.generateReportPdf(appContext, fileName, reportTitle, summaryLines, businessSettings.value)
                .map { it to "application/pdf" }
            "XLSX" -> ExportPrintHelper.generateXlsxFile(appContext, fileName, reportTitle, headers, rows)
                .map { it to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" }
            else -> ExportPrintHelper.generateCsvFile(appContext, fileName, headers, rows)
                .map { it to "text/csv" }
        }
        res.onSuccess { (file, mime) ->
            postSuccess("Export $type siap: ${file.name}")
            ExportPrintHelper.shareFile(appContext, file, mime, "Export $reportTitle ($type)")
        }.onFailure { postError(it, "Gagal export $type.") }
    }

    fun openWhatsAppConfirm(order: OrderWithDetails) {
        val msg = WhatsAppHelper.buildOrderConfirmMessage(order, businessSettings.value)
        WhatsAppHelper.openWhatsAppChat(appContext, order.order.customerWhatsappSnapshot, msg)
            .onFailure { postError(it) }
    }

    fun openWhatsAppPaymentReminder(order: OrderWithDetails) {
        val msg = WhatsAppHelper.buildPaymentReminderMessage(order.order, businessSettings.value)
        WhatsAppHelper.openWhatsAppChat(appContext, order.order.customerWhatsappSnapshot, msg)
            .onFailure { postError(it) }
    }

    fun openWhatsAppScheduleReminder(order: OrderWithDetails) {
        val msg = WhatsAppHelper.buildScheduleReminderMessage(order.order, businessSettings.value)
        WhatsAppHelper.openWhatsAppChat(appContext, order.order.customerWhatsappSnapshot, msg)
            .onFailure { postError(it) }
    }

    fun openWhatsAppDirect(phone: String, message: String) {
        WhatsAppHelper.openWhatsAppChat(appContext, phone, message)
            .onFailure { postError(it) }
    }

    fun openMaps(address: String) {
        MapsHelper.openAddressInMaps(appContext, address)
            .onFailure { postError(it) }
    }

    class Factory(
        private val appContext: Context,
        private val authRepo: AuthRepository,
        private val catalogRepo: CatalogAndCustomerRepository,
        private val orderRepo: OrderAndPaymentRepository,
        private val opsRepo: OperationsRepository,
        private val settingsBackupRepo: SettingsBackupRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainOperationsViewModel(
                appContext, authRepo, catalogRepo, orderRepo, opsRepo, settingsBackupRepo
            ) as T
        }
    }
}
