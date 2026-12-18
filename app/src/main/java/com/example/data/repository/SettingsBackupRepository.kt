package com.example.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.example.core.common.AppModule
import com.example.core.common.Formatters
import com.example.core.common.PermissionAction
import com.example.core.common.UserSession
import com.example.core.database.AuditLogEntity
import com.example.core.database.BackupHistoryEntity
import com.example.core.database.BusinessSettingsEntity
import com.example.core.database.CustomerEntity
import com.example.core.database.DapurDatabase
import com.example.core.database.DeliveryDetailEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.InventoryEntity
import com.example.core.database.MenuCategoryEntity
import com.example.core.database.OrderEntity
import com.example.core.database.OrderItemEntity
import com.example.core.database.OrderStatusHistoryEntity
import com.example.core.database.PaymentEntity
import com.example.core.database.PermissionEntity
import com.example.core.database.PickupDetailEntity
import com.example.core.database.ProductEntity
import com.example.core.database.ProductRecipeEntity
import com.example.core.database.RoleEntity
import com.example.core.database.RolePermissionEntity
import com.example.core.database.StockMovementEntity
import com.example.core.database.SyncQueueEntity
import com.example.core.database.UserEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

@Serializable
data class DatabaseBackupSnapshot(
    val schemaVersion: Int = 2,
    val exportedAt: Long,
    val exportedBy: String,
    val settings: BusinessSettingsEntity? = null,
    val roles: List<RoleEntity> = emptyList(),
    val permissions: List<PermissionEntity> = emptyList(),
    val rolePermissions: List<RolePermissionEntity> = emptyList(),
    val users: List<UserEntity> = emptyList(),
    val customers: List<CustomerEntity> = emptyList(),
    val categories: List<MenuCategoryEntity> = emptyList(),
    val products: List<ProductEntity> = emptyList(),
    val recipes: List<ProductRecipeEntity> = emptyList(),
    val inventory: List<InventoryEntity> = emptyList(),
    val stockMovements: List<StockMovementEntity> = emptyList(),
    val orders: List<OrderEntity> = emptyList(),
    val orderItems: List<OrderItemEntity> = emptyList(),
    val deliveryDetails: List<DeliveryDetailEntity> = emptyList(),
    val pickupDetails: List<PickupDetailEntity> = emptyList(),
    val payments: List<PaymentEntity> = emptyList(),
    val statusHistory: List<OrderStatusHistoryEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList(),
    val auditLogs: List<AuditLogEntity> = emptyList()
)

class SettingsBackupRepository(
    private val context: Context,
    private val db: DapurDatabase,
    private val authRepo: AuthRepository
) {
    private val authDao = db.authAndSettingsDao()
    private val catalogDao = db.catalogAndCustomerDao()
    private val orderDao = db.orderAndPaymentDao()
    private val opsDao = db.operationsAndSyncDao()

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    fun observeBusinessSettings(): Flow<BusinessSettingsEntity?> = authDao.observeBusinessSettings()
    fun observeBackupHistory(): Flow<List<BackupHistoryEntity>> = opsDao.observeBackupHistory()
    fun observeSyncQueue(): Flow<List<SyncQueueEntity>> = opsDao.observeSyncQueue()
    fun observePendingSyncCount(): Flow<Int> = opsDao.observePendingSyncCount()

    suspend fun updateBusinessSettings(
        actor: UserSession,
        updated: BusinessSettingsEntity
    ): Result<Unit> = runCatching {
        require(actor.hasPermission(AppModule.SETTINGS, PermissionAction.EDIT) || actor.isOwner) {
            "Tidak memiliki izin mengubah pengaturan bisnis."
        }
        require(updated.businessName.isNotBlank()) { "Nama usaha wajib diisi." }
        authDao.upsertBusinessSettings(updated)
        authRepo.logAudit(
            actor.userId,
            actor.name,
            "UPDATE_SETTINGS",
            AppModule.SETTINGS.name,
            "default",
            "Perbarui pengaturan & branding (${updated.businessName})"
        )
    }

    suspend fun createFullBackup(
        actor: UserSession,
        backupType: String = "MANUAL"
    ): Result<Pair<File, BackupHistoryEntity>> = runCatching {
        require(actor.hasPermission(AppModule.BACKUP, PermissionAction.CREATE) || actor.isOwner) {
            "Tidak memiliki izin membuat backup."
        }
        val now = System.currentTimeMillis()
        val snapshot = DatabaseBackupSnapshot(
            schemaVersion = 2,
            exportedAt = now,
            exportedBy = actor.name,
            settings = authDao.getBusinessSettingsOnce(),
            roles = authDao.getAllRolesOnce(),
            permissions = authDao.getAllPermissionsOnce(),
            rolePermissions = authDao.getAllRolePermissionsOnce(),
            users = authDao.getAllUsersOnce(),
            customers = catalogDao.getAllCustomersOnce(),
            categories = catalogDao.getAllCategoriesOnce(),
            products = catalogDao.getAllProductsOnce(),
            recipes = opsDao.getAllRecipesOnce(),
            inventory = opsDao.getAllInventoryOnce(),
            stockMovements = opsDao.getAllStockMovementsOnce(),
            orders = orderDao.getAllOrdersOnce(),
            orderItems = orderDao.getAllOrderItemsOnce(),
            deliveryDetails = orderDao.getAllDeliveryDetailsOnce(),
            pickupDetails = orderDao.getAllPickupDetailsOnce(),
            payments = orderDao.getAllPaymentsOnce(),
            statusHistory = orderDao.getAllStatusHistoryOnce(),
            expenses = opsDao.getAllExpensesOnce(),
            auditLogs = authDao.getAllAuditLogsOnce()
        )
        val totalRecords = snapshot.users.size + snapshot.customers.size + snapshot.products.size +
            snapshot.orders.size + snapshot.payments.size + snapshot.expenses.size + snapshot.inventory.size

        val dir = File(context.filesDir, "backups").apply { mkdirs() }
        val fileName = "DBJ_Backup_${Formatters.orderDateStamp(now)}_${now % 10000}.json"
        val outFile = File(dir, fileName)
        outFile.writeText(json.encodeToString(snapshot), Charsets.UTF_8)

        val history = BackupHistoryEntity(
            id = UUID.randomUUID().toString(),
            backupDate = now,
            backupType = backupType,
            backupLocation = outFile.absolutePath,
            status = "BERHASIL",
            recordCount = totalRecords,
            createdBy = actor.name
        )
        opsDao.insertBackupHistory(history)
        authRepo.logAudit(actor.userId, actor.name, "CREATE_BACKUP", AppModule.BACKUP.name, history.id, "$fileName ($totalRecords record)")
        outFile to history
    }

    fun validateBackupJson(rawJson: String): Result<DatabaseBackupSnapshot> = runCatching {
        val snapshot = json.decodeFromString<DatabaseBackupSnapshot>(rawJson)
        require(snapshot.schemaVersion >= 1) { "Versi skema backup tidak valid." }
        require(snapshot.roles.isNotEmpty() || snapshot.users.isNotEmpty() || snapshot.orders.isNotEmpty()) {
            "File backup kosong atau rusak."
        }
        snapshot
    }

    suspend fun restoreFromBackupJson(
        actor: UserSession,
        rawJson: String
    ): Result<Int> = runCatching {
        require(actor.hasPermission(AppModule.BACKUP, PermissionAction.MANAGE) || actor.isOwner) {
            "Hanya Owner atau pemegang izin kelola backup yang dapat melakukan restore."
        }
        val snapshot = validateBackupJson(rawJson).getOrThrow()

        db.withTransaction {
            db.clearAllTables()
            DapurDatabase.seedInitialStructure(db)
            snapshot.settings?.let { authDao.upsertBusinessSettings(it) }
            if (snapshot.roles.isNotEmpty()) authDao.insertRoles(snapshot.roles)
            if (snapshot.permissions.isNotEmpty()) authDao.insertPermissions(snapshot.permissions)
            if (snapshot.rolePermissions.isNotEmpty()) authDao.insertRolePermissions(snapshot.rolePermissions)
            snapshot.users.forEach { authDao.insertUser(it) }
            if (snapshot.categories.isNotEmpty()) catalogDao.insertCategories(snapshot.categories)
            snapshot.customers.forEach { catalogDao.upsertCustomer(it) }
            snapshot.products.forEach { catalogDao.upsertProduct(it) }
            snapshot.inventory.forEach { opsDao.upsertInventory(it) }
            snapshot.recipes.forEach { opsDao.upsertRecipe(it) }
            snapshot.orders.forEach { orderDao.upsertOrder(it) }
            if (snapshot.orderItems.isNotEmpty()) orderDao.insertOrderItems(snapshot.orderItems)
            snapshot.deliveryDetails.forEach { orderDao.upsertDeliveryDetail(it) }
            snapshot.pickupDetails.forEach { orderDao.upsertPickupDetail(it) }
            snapshot.payments.forEach { orderDao.insertPayment(it) }
            snapshot.statusHistory.forEach { orderDao.insertStatusHistory(it) }
            snapshot.stockMovements.forEach { opsDao.insertStockMovement(it) }
            snapshot.expenses.forEach { opsDao.upsertExpense(it) }
        }
        val restoredCount = snapshot.orders.size + snapshot.customers.size + snapshot.products.size + snapshot.payments.size
        authRepo.logAudit(actor.userId, actor.name, "RESTORE_BACKUP", AppModule.BACKUP.name, "restore", "Pulihkan $restoredCount entitas utama")
        restoredCount
    }
}
