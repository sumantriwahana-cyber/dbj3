package com.example.core.common

enum class AppModule(val label: String) {
    DASHBOARD("Dashboard"),
    ORDERS("Pesanan & POS"),
    MENU("Manajemen Menu"),
    CUSTOMERS("Pelanggan / CRM"),
    PAYMENTS("Pembayaran"),
    KITCHEN("Dapur (KDS)"),
    DELIVERY("Delivery & Pickup"),
    CALENDAR("Kalender & Jadwal"),
    INVENTORY("Inventory & Bahan"),
    EXPENSES("Pengeluaran"),
    REPORTS("Laporan Bisnis"),
    PROFIT("Laba & Harga Pokok"),
    USERS("Manajemen Staff"),
    ROLES("Role & Hak Akses"),
    SETTINGS("Pengaturan & Branding"),
    BACKUP("Backup & Restore"),
    AUDIT("Audit Log"),
    CLOUD("Konfigurasi Cloud")
}

enum class PermissionAction(val label: String) {
    VIEW("Lihat"),
    CREATE("Tambah"),
    EDIT("Edit"),
    DELETE("Hapus"),
    CANCEL("Batalkan"),
    APPROVE("Setujui"),
    EXPORT("Export"),
    PRINT("Cetak"),
    REFUND("Refund"),
    MANAGE("Kelola Penuh")
}

object SystemRoleNames {
    const val OWNER = "OWNER"
    const val ADMIN = "ADMIN"
    const val KASIR = "KASIR"
    const val STAFF_DAPUR = "STAFF_DAPUR"
    const val KURIR = "KURIR"
    const val FINANCE = "FINANCE"
    const val SUPERVISOR = "SUPERVISOR"
}

data class UserSession(
    val userId: String,
    val name: String,
    val username: String,
    val email: String,
    val roleId: String,
    val roleName: String,
    val isOwner: Boolean,
    val permissions: Set<String>
) {
    fun hasPermission(module: AppModule, action: PermissionAction): Boolean {
        if (isOwner || roleName == SystemRoleNames.OWNER) return true
        val exact = "${module.name}:${action.name}"
        val manage = "${module.name}:${PermissionAction.MANAGE.name}"
        return exact in permissions || manage in permissions
    }

    fun canViewModule(module: AppModule): Boolean {
        if (isOwner || roleName == SystemRoleNames.OWNER) return true
        return permissions.any { it.startsWith("${module.name}:") }
    }
}
