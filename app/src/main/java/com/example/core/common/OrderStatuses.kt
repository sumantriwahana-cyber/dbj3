package com.example.core.common

enum class OrderType(val label: String) {
    DELIVERY("Delivery"),
    PICKUP("Pickup")
}

enum class OrderStatus(val label: String, val stepOrder: Int) {
    BARU("Pesanan Baru", 1),
    DIKONFIRMASI("Pesanan Dikonfirmasi", 2),
    MENUNGGU_PRODUKSI("Menunggu Produksi", 3),
    SEDANG_DIPROSES("Sedang Diproses", 4),
    SIAP("Siap Dikirim / Diambil", 5),
    DALAM_PENGIRIMAN("Dalam Pengiriman", 6),
    SELESAI("Pesanan Selesai", 7),
    DITUNDA("Ditunda", 90),
    DIBATALKAN("Dibatalkan", 91),
    REFUND("Refund", 92);

    val isTerminal: Boolean
        get() = this == SELESAI || this == DIBATALKAN || this == REFUND

    val isActiveProduction: Boolean
        get() = this == DIKONFIRMASI || this == MENUNGGU_PRODUKSI || this == SEDANG_DIPROSES || this == SIAP
}

enum class PaymentStatus(val label: String) {
    BELUM_DIBAYAR("Belum Dibayar"),
    DP("DP"),
    DIBAYAR_SEBAGIAN("Dibayar Sebagian"),
    LUNAS("Lunas"),
    REFUND_SEBAGIAN("Refund Sebagian"),
    REFUND_PENUH("Refund Penuh")
}

enum class PaymentType(val label: String) {
    DP("Uang Muka (DP)"),
    PELUNASAN("Pelunasan"),
    SEBAGIAN("Pembayaran Sebagian"),
    REFUND("Refund"),
    ADJUSTMENT("Penyesuaian / Koreksi")
}

enum class PaymentMethod(val label: String) {
    TUNAI("Tunai"),
    TRANSFER_BANK("Transfer Bank"),
    QRIS("QRIS"),
    E_WALLET("E-Wallet"),
    CUSTOM("Metode Custom")
}

enum class DeliveryStatus(val label: String) {
    MENUNGGU_PENGIRIMAN("Menunggu Pengiriman"),
    SIAP_DIKIRIM("Siap Dikirim"),
    DALAM_PENGIRIMAN("Dalam Pengiriman"),
    TERKIRIM("Terkirim"),
    GAGAL_DIKIRIM("Gagal Dikirim"),
    DIJADWALKAN_ULANG("Dijadwalkan Ulang")
}

enum class PickupStatus(val label: String) {
    MENUNGGU_PRODUKSI("Menunggu Produksi"),
    SEDANG_DIPROSES("Sedang Diproses"),
    SIAP_DIAMBIL("Siap Diambil"),
    SUDAH_DIAMBIL("Sudah Diambil"),
    TERLAMBAT_DIAMBIL("Terlambat Diambil")
}

enum class ScheduleConflictLevel(val label: String) {
    NORMAL("Jadwal Normal"),
    PADAT("Jadwal Padat"),
    POTENSI_BENTROK("Potensi Bentrok"),
    MENDESAK("Pesanan Mendesak")
}

enum class ExpenseCategory(val label: String) {
    BAHAN_BAKU("Bahan Baku"),
    GAS("Gas"),
    LISTRIK("Listrik"),
    AIR("Air"),
    KEMASAN("Kemasan"),
    TRANSPORTASI("Transportasi"),
    GAJI("Gaji"),
    SEWA("Sewa"),
    PERAWATAN("Perawatan"),
    OPERASIONAL("Operasional"),
    LAINNYA("Pengeluaran Lainnya")
}

enum class CustomerTier(val label: String) {
    BARU("Pelanggan Baru"),
    AKTIF("Pelanggan Aktif"),
    LOYAL("Pelanggan Loyal")
}

enum class ReportPeriod(val label: String) {
    HARIAN("Harian"),
    MINGGUAN("Mingguan"),
    BULANAN("Bulanan"),
    TAHUNAN("Tahunan"),
    CUSTOM("Rentang Kustom")
}

enum class ReportBasis(val label: String) {
    SELESAI("Transaksi Selesai"),
    DIKONFIRMASI("Transaksi Dikonfirmasi & Aktif")
}

enum class ReceiptFormat(val label: String) {
    A4("A4 Dokumen"),
    THERMAL_58("Thermal 58 mm"),
    THERMAL_80("Thermal 80 mm")
}
