package com.example.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "roles",
    indices = [Index(value = ["name"], unique = true)]
)
data class RoleEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    @ColumnInfo(name = "is_system_role") val isSystemRole: Boolean = false,
    @ColumnInfo(name = "created_at") val createdAt: Long
)

@Serializable
@Entity(
    tableName = "permissions",
    indices = [Index(value = ["module", "action"], unique = true)]
)
data class PermissionEntity(
    @PrimaryKey val id: String,
    val module: String,
    val action: String,
    val description: String
)

@Serializable
@Entity(
    tableName = "role_permissions",
    primaryKeys = ["role_id", "permission_id"],
    foreignKeys = [
        ForeignKey(
            entity = RoleEntity::class,
            parentColumns = ["id"],
            childColumns = ["role_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = PermissionEntity::class,
            parentColumns = ["id"],
            childColumns = ["permission_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("role_id"), Index("permission_id")]
)
data class RolePermissionEntity(
    @ColumnInfo(name = "role_id") val roleId: String,
    @ColumnInfo(name = "permission_id") val permissionId: String
)

@Serializable
@Entity(
    tableName = "users",
    foreignKeys = [
        ForeignKey(
            entity = RoleEntity::class,
            parentColumns = ["id"],
            childColumns = ["role_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["username"], unique = true),
        Index(value = ["email"], unique = true),
        Index(value = ["role_id"])
    ]
)
data class UserEntity(
    @PrimaryKey val id: String,
    val name: String,
    val email: String,
    val username: String,
    @ColumnInfo(name = "password_auth_reference") val passwordAuthReference: String,
    @ColumnInfo(name = "role_id") val roleId: String,
    @ColumnInfo(name = "is_active") val isActive: Boolean = true,
    @ColumnInfo(name = "is_owner") val isOwner: Boolean = false,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long
)

@Serializable
@Entity(
    tableName = "login_history",
    indices = [Index("user_id"), Index("login_at")]
)
data class LoginHistoryEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "user_id") val userId: String?,
    @ColumnInfo(name = "identifier_used") val identifierUsed: String,
    val success: Boolean,
    val reason: String,
    @ColumnInfo(name = "device_info") val deviceInfo: String,
    @ColumnInfo(name = "login_at") val loginAt: Long
)

@Serializable
@Entity(
    tableName = "customers",
    indices = [Index("whatsapp"), Index("name")]
)
data class CustomerEntity(
    @PrimaryKey val id: String,
    val name: String,
    val whatsapp: String,
    val address: String = "",
    val subdistrict: String = "", // Kelurahan
    val district: String = "",    // Kecamatan
    val city: String = "Gresik",
    @ColumnInfo(name = "postal_code") val postalCode: String = "",
    val landmark: String = "",    // Patokan lokasi
    val notes: String = "",
    @ColumnInfo(name = "is_active") val isActive: Boolean = true,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long
)

@Serializable
@Entity(
    tableName = "menu_categories",
    indices = [Index(value = ["name"], unique = true)]
)
data class MenuCategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String = "",
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0,
    @ColumnInfo(name = "is_active") val isActive: Boolean = true
)

@Serializable
@Entity(
    tableName = "products",
    foreignKeys = [
        ForeignKey(
            entity = MenuCategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index("category_id"), Index("sku"), Index("name")]
)
data class ProductEntity(
    @PrimaryKey val id: String,
    val sku: String,
    val name: String,
    @ColumnInfo(name = "category_id") val categoryId: String,
    val description: String = "",
    @ColumnInfo(name = "image_url") val imageUrl: String? = null,
    @ColumnInfo(name = "selling_price") val sellingPrice: Double,
    @ColumnInfo(name = "cost_price") val costPrice: Double = 0.0,
    val unit: String = "Porsi",
    @ColumnInfo(name = "is_active") val isActive: Boolean = true,
    @ColumnInfo(name = "is_available") val isAvailable: Boolean = true,
    @ColumnInfo(name = "is_seasonal") val isSeasonal: Boolean = false,
    @ColumnInfo(name = "is_package") val isPackage: Boolean = false,
    @ColumnInfo(name = "is_custom") val isCustom: Boolean = false,
    @ColumnInfo(name = "estimated_prep_minutes") val estimatedPrepMinutes: Int = 30,
    @ColumnInfo(name = "stock_tracking_enabled") val stockTrackingEnabled: Boolean = false,
    @ColumnInfo(name = "stock_qty") val stockQty: Double = 0.0,
    val notes: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long
)

@Serializable
@Entity(
    tableName = "orders",
    foreignKeys = [
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customer_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["order_number"], unique = true),
        Index("customer_id"),
        Index("scheduled_date"),
        Index("order_status"),
        Index("payment_status"),
        Index("cashier_id")
    ]
)
data class OrderEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "order_number") val orderNumber: String,
    @ColumnInfo(name = "customer_id") val customerId: String,
    @ColumnInfo(name = "customer_name_snapshot") val customerNameSnapshot: String,
    @ColumnInfo(name = "customer_whatsapp_snapshot") val customerWhatsappSnapshot: String,
    @ColumnInfo(name = "order_type") val orderType: String, // DELIVERY / PICKUP
    @ColumnInfo(name = "order_date") val orderDate: Long,
    @ColumnInfo(name = "scheduled_date") val scheduledDate: String, // yyyy-MM-dd
    @ColumnInfo(name = "scheduled_time") val scheduledTime: String, // HH:mm
    val subtotal: Double,
    val discount: Double = 0.0,
    @ColumnInfo(name = "delivery_fee") val deliveryFee: Double = 0.0,
    val tax: Double = 0.0,
    val total: Double,
    @ColumnInfo(name = "paid_amount") val paidAmount: Double = 0.0,
    @ColumnInfo(name = "remaining_amount") val remainingAmount: Double = total,
    @ColumnInfo(name = "payment_status") val paymentStatus: String,
    @ColumnInfo(name = "order_status") val orderStatus: String,
    @ColumnInfo(name = "customer_notes") val customerNotes: String = "",
    @ColumnInfo(name = "kitchen_notes") val kitchenNotes: String = "",
    @ColumnInfo(name = "delivery_notes") val deliveryNotes: String = "",
    @ColumnInfo(name = "cashier_id") val cashierId: String,
    @ColumnInfo(name = "cashier_name_snapshot") val cashierNameSnapshot: String,
    @ColumnInfo(name = "assigned_staff_id") val assignedStaffId: String? = null,
    @ColumnInfo(name = "is_urgent") val isUrgent: Boolean = false,
    @ColumnInfo(name = "is_locked") val isLocked: Boolean = false,
    @ColumnInfo(name = "device_id") val deviceId: String = "",
    @ColumnInfo(name = "sync_status") val syncStatus: String = "PENDING",
    val version: Int = 1,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long
)

@Serializable
@Entity(
    tableName = "order_items",
    foreignKeys = [
        ForeignKey(
            entity = OrderEntity::class,
            parentColumns = ["id"],
            childColumns = ["order_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("order_id"), Index("product_id")]
)
data class OrderItemEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "order_id") val orderId: String,
    @ColumnInfo(name = "product_id") val productId: String,
    @ColumnInfo(name = "product_name_snapshot") val productNameSnapshot: String,
    @ColumnInfo(name = "unit_price_snapshot") val unitPriceSnapshot: Double,
    @ColumnInfo(name = "cost_price_snapshot") val costPriceSnapshot: Double = 0.0,
    @ColumnInfo(name = "unit_snapshot") val unitSnapshot: String = "Porsi",
    val quantity: Int,
    val subtotal: Double,
    val notes: String = ""
)

@Serializable
@Entity(
    tableName = "delivery_details",
    foreignKeys = [
        ForeignKey(
            entity = OrderEntity::class,
            parentColumns = ["id"],
            childColumns = ["order_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["order_id"], unique = true), Index("courier_id")]
)
data class DeliveryDetailEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "order_id") val orderId: String,
    @ColumnInfo(name = "recipient_name") val recipientName: String,
    val whatsapp: String,
    val address: String,
    val subdistrict: String = "",
    val district: String = "",
    val city: String = "Gresik",
    val landmark: String = "",
    @ColumnInfo(name = "delivery_fee") val deliveryFee: Double = 0.0,
    @ColumnInfo(name = "scheduled_date") val scheduledDate: String,
    @ColumnInfo(name = "scheduled_time") val scheduledTime: String,
    @ColumnInfo(name = "courier_id") val courierId: String? = null,
    @ColumnInfo(name = "courier_name") val courierName: String = "",
    @ColumnInfo(name = "delivery_status") val deliveryStatus: String,
    val notes: String = "",
    @ColumnInfo(name = "delivered_at") val deliveredAt: Long? = null
)

@Serializable
@Entity(
    tableName = "pickup_details",
    foreignKeys = [
        ForeignKey(
            entity = OrderEntity::class,
            parentColumns = ["id"],
            childColumns = ["order_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["order_id"], unique = true)]
)
data class PickupDetailEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "order_id") val orderId: String,
    @ColumnInfo(name = "pickup_name") val pickupName: String,
    val whatsapp: String,
    @ColumnInfo(name = "scheduled_date") val scheduledDate: String,
    @ColumnInfo(name = "scheduled_time") val scheduledTime: String,
    @ColumnInfo(name = "pickup_status") val pickupStatus: String,
    val notes: String = "",
    @ColumnInfo(name = "picked_up_at") val pickedUpAt: Long? = null
)

@Serializable
@Entity(
    tableName = "payments",
    foreignKeys = [
        ForeignKey(
            entity = OrderEntity::class,
            parentColumns = ["id"],
            childColumns = ["order_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index("order_id"), Index("payment_date")]
)
data class PaymentEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "order_id") val orderId: String,
    @ColumnInfo(name = "payment_method") val paymentMethod: String,
    val amount: Double, // Positive for payment, negative for refund/reversal
    @ColumnInfo(name = "payment_type") val paymentType: String, // DP, PELUNASAN, SEBAGIAN, REFUND, ADJUSTMENT
    @ColumnInfo(name = "payment_status") val paymentStatus: String,
    @ColumnInfo(name = "payment_date") val paymentDate: Long,
    @ColumnInfo(name = "recorded_by") val recordedBy: String,
    @ColumnInfo(name = "recorded_by_name") val recordedByName: String,
    @ColumnInfo(name = "reference_number") val referenceNumber: String = "",
    @ColumnInfo(name = "proof_uri") val proofUri: String? = null,
    val notes: String = "",
    @ColumnInfo(name = "is_valid") val isValid: Boolean = true
)

@Serializable
@Entity(
    tableName = "expenses",
    indices = [Index("expense_date"), Index("category")]
)
data class ExpenseEntity(
    @PrimaryKey val id: String,
    val category: String,
    val description: String,
    val amount: Double,
    @ColumnInfo(name = "expense_date") val expenseDate: Long,
    @ColumnInfo(name = "payment_method") val paymentMethod: String,
    @ColumnInfo(name = "recorded_by") val recordedBy: String,
    @ColumnInfo(name = "recorded_by_name") val recordedByName: String,
    @ColumnInfo(name = "approval_status") val approvalStatus: String = "APPROVED", // PENDING, APPROVED, REJECTED
    @ColumnInfo(name = "approved_by") val approvedBy: String? = null,
    @ColumnInfo(name = "receipt_url") val receiptUrl: String? = null,
    val notes: String = ""
)

@Serializable
@Entity(
    tableName = "inventory",
    indices = [Index("ingredient_name"), Index("category")]
)
data class InventoryEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "ingredient_name") val ingredientName: String,
    val category: String,
    val quantity: Double,
    val unit: String,
    @ColumnInfo(name = "minimum_stock") val minimumStock: Double,
    @ColumnInfo(name = "cost_price") val costPrice: Double = 0.0,
    val supplier: String = "",
    @ColumnInfo(name = "last_purchase_date") val lastPurchaseDate: Long? = null,
    @ColumnInfo(name = "expiration_date") val expirationDate: String = "",
    @ColumnInfo(name = "updated_at") val updatedAt: Long
)

@Serializable
@Entity(
    tableName = "stock_movements",
    foreignKeys = [
        ForeignKey(
            entity = InventoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["inventory_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("inventory_id"), Index("created_at")]
)
data class StockMovementEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "inventory_id") val inventoryId: String,
    @ColumnInfo(name = "movement_type") val movementType: String, // IN, OUT, ADJUSTMENT, OPNAME, PRODUCTION
    val quantity: Double,
    @ColumnInfo(name = "reference_id") val referenceId: String? = null,
    val notes: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "created_by") val createdBy: String
)

@Serializable
@Entity(
    tableName = "product_recipes",
    foreignKeys = [
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["product_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = InventoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["inventory_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("product_id"), Index("inventory_id")]
)
data class ProductRecipeEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "product_id") val productId: String,
    @ColumnInfo(name = "inventory_id") val inventoryId: String,
    @ColumnInfo(name = "quantity_per_unit") val quantityPerUnit: Double
)

@Serializable
@Entity(
    tableName = "order_status_history",
    foreignKeys = [
        ForeignKey(
            entity = OrderEntity::class,
            parentColumns = ["id"],
            childColumns = ["order_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("order_id"), Index("changed_at")]
)
data class OrderStatusHistoryEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "order_id") val orderId: String,
    @ColumnInfo(name = "old_status") val oldStatus: String,
    @ColumnInfo(name = "new_status") val newStatus: String,
    @ColumnInfo(name = "changed_by") val changedBy: String,
    @ColumnInfo(name = "changed_by_name") val changedByName: String,
    @ColumnInfo(name = "changed_at") val changedAt: Long,
    val notes: String = ""
)

@Serializable
@Entity(tableName = "business_settings")
data class BusinessSettingsEntity(
    @PrimaryKey val id: String = "default",
    @ColumnInfo(name = "business_name") val businessName: String = "Dapur Bumbu Jawa",
    val address: String = "Jl. Giok Raya EB.12 KBD, Gresik",
    val whatsapp: String = "082233767166",
    @ColumnInfo(name = "logo_url") val logoUrl: String? = null,
    @ColumnInfo(name = "icon_url") val iconUrl: String? = null,
    @ColumnInfo(name = "cover_url") val coverUrl: String? = null,
    val currency: String = "IDR",
    val timezone: String = "Asia/Jakarta",
    @ColumnInfo(name = "tax_enabled") val taxEnabled: Boolean = false,
    @ColumnInfo(name = "tax_percent") val taxPercent: Double = 11.0,
    @ColumnInfo(name = "order_number_prefix") val orderNumberPrefix: String = "DBJ",
    @ColumnInfo(name = "max_hourly_orders") val maxHourlyOrders: Int = 5,
    @ColumnInfo(name = "operating_hours") val operatingHours: String = "07:00 - 21:00",
    @ColumnInfo(name = "inventory_module_enabled") val inventoryModuleEnabled: Boolean = true,
    @ColumnInfo(name = "auto_deduct_stock_on_production") val autoDeductStockOnProduction: Boolean = false,
    @ColumnInfo(name = "primary_color_hex") val primaryColorHex: String = "#820E12",
    @ColumnInfo(name = "secondary_color_hex") val secondaryColorHex: String = "#C59338",
    @ColumnInfo(name = "receipt_footer") val receiptFooter: String = "Terima kasih telah memesan di Dapur Bumbu Jawa.\nCita Rasa Ngangenin • Since 2023",
    @ColumnInfo(name = "wa_template_confirm") val waTemplateConfirm: String = DEFAULT_WA_CONFIRM_TEMPLATE,
    @ColumnInfo(name = "wa_template_payment") val waTemplatePayment: String = DEFAULT_WA_PAYMENT_TEMPLATE,
    @ColumnInfo(name = "wa_template_schedule") val waTemplateSchedule: String = DEFAULT_WA_SCHEDULE_TEMPLATE,
    @ColumnInfo(name = "cloud_api_base_url") val cloudApiBaseUrl: String = "",
    @ColumnInfo(name = "cloud_api_key_ref") val cloudApiKeyRef: String = "",
    @ColumnInfo(name = "cloud_sync_enabled") val cloudSyncEnabled: Boolean = false,
    @ColumnInfo(name = "auto_backup_enabled") val autoBackupEnabled: Boolean = true,
    @ColumnInfo(name = "settings_json") val settingsJson: String = "{}"
) {
    companion object {
        const val DEFAULT_WA_CONFIRM_TEMPLATE =
            "Halo [Nama Pelanggan].\n\nTerima kasih telah memesan di [Nama Usaha].\n\nNomor pesanan: [Nomor Pesanan]\nTanggal: [Tanggal]\nJam: [Jam]\nJenis pesanan: [Jenis Pesanan]\n\nPesanan:\n[Daftar Menu]\n\nTotal: [Total]\nDP / Terbayar: [DP]\nSisa pembayaran: [Sisa]\nStatus: [Status Pesanan]\n\nTerima kasih.\n[Nama Usaha]\n[Alamat Usaha]\nWhatsApp: [WhatsApp Usaha]"

        const val DEFAULT_WA_PAYMENT_TEMPLATE =
            "Halo [Nama Pelanggan].\n\nKami ingin mengingatkan bahwa pesanan Anda dengan nomor [Nomor Pesanan] masih memiliki sisa pembayaran sebesar [Sisa Pembayaran].\n\nTerima kasih.\n[Nama Usaha]"

        const val DEFAULT_WA_SCHEDULE_TEMPLATE =
            "Halo [Nama Pelanggan].\n\nPesanan Anda di [Nama Usaha] dijadwalkan pada:\nTanggal: [Tanggal]\nJam: [Jam]\nJenis: [Jenis Pesanan]\nNomor pesanan: [Nomor Pesanan]\n\nTerima kasih."
    }
}

@Serializable
@Entity(
    tableName = "audit_logs",
    indices = [Index("user_id"), Index("module"), Index("timestamp")]
)
data class AuditLogEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "user_id") val userId: String,
    @ColumnInfo(name = "user_name") val userName: String,
    val action: String,
    val module: String,
    @ColumnInfo(name = "entity_id") val entityId: String,
    val timestamp: Long,
    val metadata: String
)

@Serializable
@Entity(
    tableName = "backup_history",
    indices = [Index("backup_date")]
)
data class BackupHistoryEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "backup_date") val backupDate: Long,
    @ColumnInfo(name = "backup_type") val backupType: String, // MANUAL, AUTO, CLOUD
    @ColumnInfo(name = "backup_location") val backupLocation: String,
    val status: String,
    @ColumnInfo(name = "record_count") val recordCount: Int = 0,
    @ColumnInfo(name = "created_by") val createdBy: String
)

@Serializable
@Entity(
    tableName = "sync_queue",
    indices = [Index("status"), Index("created_at")]
)
data class SyncQueueEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "entity_type") val entityType: String,
    @ColumnInfo(name = "entity_id") val entityId: String,
    val operation: String, // UPSERT, STATUS_UPDATE, PAYMENT_APPEND
    @ColumnInfo(name = "payload_json") val payloadJson: String,
    val status: String = "PENDING", // PENDING, SYNCED, CONFLICT, FAILED
    @ColumnInfo(name = "retry_count") val retryCount: Int = 0,
    @ColumnInfo(name = "last_error") val lastError: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long
)
