package com.example.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.core.common.AppModule
import com.example.core.common.PermissionAction
import com.example.core.common.SystemRoleNames
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        RoleEntity::class,
        PermissionEntity::class,
        RolePermissionEntity::class,
        UserEntity::class,
        LoginHistoryEntity::class,
        CustomerEntity::class,
        MenuCategoryEntity::class,
        ProductEntity::class,
        OrderEntity::class,
        OrderItemEntity::class,
        DeliveryDetailEntity::class,
        PickupDetailEntity::class,
        PaymentEntity::class,
        ExpenseEntity::class,
        InventoryEntity::class,
        StockMovementEntity::class,
        ProductRecipeEntity::class,
        OrderStatusHistoryEntity::class,
        BusinessSettingsEntity::class,
        AuditLogEntity::class,
        BackupHistoryEntity::class,
        SyncQueueEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class DapurDatabase : RoomDatabase() {
    abstract fun authAndSettingsDao(): AuthAndSettingsDao
    abstract fun catalogAndCustomerDao(): CatalogAndCustomerDao
    abstract fun orderAndPaymentDao(): OrderAndPaymentDao
    abstract fun operationsAndSyncDao(): OperationsAndSyncDao

    companion object {
        const val DB_NAME = "dapur_bumbu_jawa_v1.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS index_orders_cashier_id ON orders(cashier_id)")
            }
        }

        @Volatile
        private var INSTANCE: DapurDatabase? = null

        fun getInstance(context: Context): DapurDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): DapurDatabase {
            return Room.databaseBuilder(context, DapurDatabase::class.java, DB_NAME)
                .addMigrations(MIGRATION_1_2)
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            seedInitialStructure(getInstance(context))
                        }
                    }

                    override fun onOpen(db: SupportSQLiteDatabase) {
                        super.onOpen(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            seedInitialStructure(getInstance(context))
                        }
                    }
                })
                .build()
        }

        suspend fun seedInitialStructure(database: DapurDatabase) {
            val authDao = database.authAndSettingsDao()
            val catalogDao = database.catalogAndCustomerDao()
            val now = System.currentTimeMillis()

            // 1. Seed Business Settings (defaults for Dapur Bumbu Jawa; editable in Settings)
            if (authDao.getBusinessSettingsOnce() == null) {
                authDao.upsertBusinessSettings(BusinessSettingsEntity())
            }

            // 2. Seed Permissions matrix
            val permissions = mutableListOf<PermissionEntity>()
            AppModule.entries.forEach { module ->
                PermissionAction.entries.forEach { action ->
                    permissions.add(
                        PermissionEntity(
                            id = "perm_${module.name.lowercase()}_${action.name.lowercase()}",
                            module = module.name,
                            action = action.name,
                            description = "${action.label} ${module.label}"
                        )
                    )
                }
            }
            authDao.insertPermissions(permissions)

            // 3. Seed System Roles (no default admin/owner user password!)
            val systemRoles = listOf(
                RoleEntity("role_owner", SystemRoleNames.OWNER, "Administrator utama dengan akses penuh seluruh sistem", true, now),
                RoleEntity("role_admin", SystemRoleNames.ADMIN, "Pengelola operasional menu, pelanggan, pesanan, dan staff", true, now),
                RoleEntity("role_kasir", SystemRoleNames.KASIR, "Kasir POS: buat pesanan, catat pembayaran, cetak nota, WhatsApp", true, now),
                RoleEntity("role_dapur", SystemRoleNames.STAFF_DAPUR, "Staff dapur: lihat jadwal produksi, detail item, dan perbarui status masak", true, now),
                RoleEntity("role_kurir", SystemRoleNames.KURIR, "Kurir delivery: lihat tugas kirim, alamat, dan perbarui status pengiriman", true, now),
                RoleEntity("role_finance", SystemRoleNames.FINANCE, "Keuangan: lihat laporan keuangan, pembayaran, piutang, dan pengeluaran", true, now),
                RoleEntity("role_supervisor", SystemRoleNames.SUPERVISOR, "Supervisor: awasi pesanan, produksi, jadwal, staff, dan laporan operasional", true, now)
            )
            authDao.insertRoles(systemRoles)

            // Assign default permissions only if role has none yet
            val existingRp = authDao.getAllRolePermissionsOnce()
            if (existingRp.isEmpty()) {
                val rp = mutableListOf<RolePermissionEntity>()
                fun grant(roleId: String, module: AppModule, vararg actions: PermissionAction) {
                    actions.forEach { action ->
                        rp.add(RolePermissionEntity(roleId, "perm_${module.name.lowercase()}_${action.name.lowercase()}"))
                    }
                }

                // OWNER: all permissions
                permissions.forEach { rp.add(RolePermissionEntity("role_owner", it.id)) }

                // ADMIN
                grant("role_admin", AppModule.DASHBOARD, PermissionAction.VIEW)
                grant("role_admin", AppModule.ORDERS, PermissionAction.VIEW, PermissionAction.CREATE, PermissionAction.EDIT, PermissionAction.CANCEL, PermissionAction.PRINT)
                grant("role_admin", AppModule.MENU, PermissionAction.VIEW, PermissionAction.CREATE, PermissionAction.EDIT, PermissionAction.DELETE)
                grant("role_admin", AppModule.CUSTOMERS, PermissionAction.VIEW, PermissionAction.CREATE, PermissionAction.EDIT, PermissionAction.EXPORT)
                grant("role_admin", AppModule.PAYMENTS, PermissionAction.VIEW, PermissionAction.CREATE, PermissionAction.PRINT)
                grant("role_admin", AppModule.KITCHEN, PermissionAction.VIEW, PermissionAction.EDIT)
                grant("role_admin", AppModule.DELIVERY, PermissionAction.VIEW, PermissionAction.EDIT)
                grant("role_admin", AppModule.CALENDAR, PermissionAction.VIEW, PermissionAction.EDIT)
                grant("role_admin", AppModule.INVENTORY, PermissionAction.VIEW, PermissionAction.CREATE, PermissionAction.EDIT)
                grant("role_admin", AppModule.REPORTS, PermissionAction.VIEW, PermissionAction.EXPORT)
                grant("role_admin", AppModule.USERS, PermissionAction.VIEW, PermissionAction.CREATE, PermissionAction.EDIT)

                // KASIR
                grant("role_kasir", AppModule.DASHBOARD, PermissionAction.VIEW)
                grant("role_kasir", AppModule.ORDERS, PermissionAction.VIEW, PermissionAction.CREATE, PermissionAction.EDIT, PermissionAction.PRINT)
                grant("role_kasir", AppModule.MENU, PermissionAction.VIEW)
                grant("role_kasir", AppModule.CUSTOMERS, PermissionAction.VIEW, PermissionAction.CREATE, PermissionAction.EDIT)
                grant("role_kasir", AppModule.PAYMENTS, PermissionAction.VIEW, PermissionAction.CREATE, PermissionAction.PRINT)
                grant("role_kasir", AppModule.DELIVERY, PermissionAction.VIEW)
                grant("role_kasir", AppModule.CALENDAR, PermissionAction.VIEW)

                // STAFF DAPUR
                grant("role_dapur", AppModule.DASHBOARD, PermissionAction.VIEW)
                grant("role_dapur", AppModule.KITCHEN, PermissionAction.VIEW, PermissionAction.EDIT)
                grant("role_dapur", AppModule.ORDERS, PermissionAction.VIEW)
                grant("role_dapur", AppModule.MENU, PermissionAction.VIEW)
                grant("role_dapur", AppModule.CALENDAR, PermissionAction.VIEW)
                grant("role_dapur", AppModule.INVENTORY, PermissionAction.VIEW)

                // KURIR
                grant("role_kurir", AppModule.DASHBOARD, PermissionAction.VIEW)
                grant("role_kurir", AppModule.DELIVERY, PermissionAction.VIEW, PermissionAction.EDIT)
                grant("role_kurir", AppModule.ORDERS, PermissionAction.VIEW)

                // FINANCE
                grant("role_finance", AppModule.DASHBOARD, PermissionAction.VIEW)
                grant("role_finance", AppModule.PAYMENTS, PermissionAction.VIEW, PermissionAction.CREATE, PermissionAction.EDIT, PermissionAction.REFUND, PermissionAction.EXPORT, PermissionAction.PRINT)
                grant("role_finance", AppModule.EXPENSES, PermissionAction.VIEW, PermissionAction.CREATE, PermissionAction.EDIT, PermissionAction.EXPORT)
                grant("role_finance", AppModule.REPORTS, PermissionAction.VIEW, PermissionAction.EXPORT, PermissionAction.PRINT)
                grant("role_finance", AppModule.PROFIT, PermissionAction.VIEW, PermissionAction.EXPORT)
                grant("role_finance", AppModule.ORDERS, PermissionAction.VIEW)

                // SUPERVISOR
                grant("role_supervisor", AppModule.DASHBOARD, PermissionAction.VIEW)
                grant("role_supervisor", AppModule.ORDERS, PermissionAction.VIEW, PermissionAction.EDIT, PermissionAction.PRINT)
                grant("role_supervisor", AppModule.KITCHEN, PermissionAction.VIEW, PermissionAction.EDIT)
                grant("role_supervisor", AppModule.DELIVERY, PermissionAction.VIEW, PermissionAction.EDIT)
                grant("role_supervisor", AppModule.CALENDAR, PermissionAction.VIEW, PermissionAction.EDIT)
                grant("role_supervisor", AppModule.REPORTS, PermissionAction.VIEW)
                grant("role_supervisor", AppModule.USERS, PermissionAction.VIEW)

                authDao.insertRolePermissions(rp)
            }

            // 4. Seed Initial Menu Categories (No permanent sample menu items per specification)
            if (catalogDao.getAllCategoriesOnce().isEmpty()) {
                val initialCategories = listOf(
                    "Makanan Utama",
                    "Ayam Bakar",
                    "Ayam Goreng",
                    "Lauk",
                    "Sayur",
                    "Sambal",
                    "Minuman",
                    "Nasi Box",
                    "Paket Catering",
                    "Paket Keluarga",
                    "Menu Tambahan",
                    "Custom Order"
                ).mapIndexed { idx, name ->
                    MenuCategoryEntity(
                        id = "cat_${idx + 1}",
                        name = name,
                        description = "Kategori $name",
                        sortOrder = idx + 1,
                        isActive = true
                    )
                }
                catalogDao.insertCategories(initialCategories)
            }
        }
    }
}
