# Dapur Bumbu Jawa – Order Management System (Android Native)

Aplikasi Android Native untuk manajemen operasional bisnis kuliner **Dapur Bumbu Jawa** (Jl. Giok Raya EB.12 KBD, Gresik • WhatsApp 082233767166).

## Fitur Utama
1. **Autentikasi & Multi-User Aman**: Bootstrap Owner pertama kali tanpa password default permanen, hashing PBKDF2WithHmacSHA256 + salt, session terenkripsi Android Keystore & DataStore, pembatasan percobaan login, login history, dan audit log.
2. **RBAC Granular**: Role bawaan (`OWNER`, `ADMIN`, `KASIR`, `STAFF_DAPUR`, `KURIR`, `FINANCE`, `SUPERVISOR`) serta pembuatan Role Kustom dengan matriks izin per modul & per aksi (`VIEW`, `CREATE`, `EDIT`, `DELETE`, `CANCEL`, `APPROVE`, `EXPORT`, `PRINT`, `REFUND`, `MANAGE`).
3. **Dashboard & Grafik**: Ringkasan pesanan hari ini, omzet, cash in, piutang, pengeluaran, laba bersih (tergantung izin role), grafik omzet Canvas (Harian/Mingguan/Bulanan/Tahunan), perbandingan Delivery vs Pickup, dan menu terlaris.
4. **POS Kasir & Order Management**: Nomor pesanan unik (`DBJ-YYYYMMDD-XXXX`), pencatatan item + snapshot harga, Delivery & Pickup, deteksi bentrok jadwal berdasarkan kapasitas produksi per jam, DP/Pelunasan, simpan draft, konfirmasi, cetak nota, dan kirim WhatsApp.
5. **Kitchen Display System (KDS)**: Antrean produksi, penanda mendesak/terlambat, catatan dapur, dan transisi status 1 sentuhan.
6. **Delivery & Pickup**: Penugasan kurir, buka alamat di Google Maps, pengingat WhatsApp, dan alur status pengiriman/pengambilan.
7. **Kalender Operasional**: Tampilan Harian/Mingguan/Bulanan, indikator kepadatan jadwal, dan ubah jadwal.
8. **Menu, CRM & Inventory/BOM**: Foto menu via Photo Picker, kategori dinamis, riwayat harga aman, CRM pelanggan (Baru/Aktif/Loyal) dengan deteksi duplikasi WhatsApp, modul Inventory & Resep/BOM opsional.
9. **Keuangan, Laporan & Export**: Ledger pembayaran immutable (tanpa hapus transaksi), pengeluaran dengan persetujuan Owner, laporan membedakan Omzet, Pendapatan, Cash In, Piutang, HPP, Gross Profit, dan Net Profit, serta export **PDF (A4 / Thermal 58 mm / Thermal 80 mm)**, **Excel (.xlsx)**, **CSV**, dan **ESC/POS Teks**.
10. **Offline-First, Cloud Sync & Backup/Restore**: Room Database lokal + Sync Queue berbasis UUID + WorkManager + Backup/Restore JSON relasional tervalidasi.

## Build APK Debug & Release
```bash
# Build Debug APK
./gradlew :app:assembleDebug

# Jalankan Unit & Robolectric Tests
./gradlew :app:testDebugUnitTest

# Build Release APK (siapkan keystore & env var STORE_PASSWORD / KEY_PASSWORD / KEYSTORE_PATH)
./gradlew :app:assembleRelease
```

## Dokumentasi Lengkap
- Skema Database & ERD: `docs/DATABASE_AND_ERD.md`
- Konfigurasi Cloud API, Supabase SQL & Sync: `docs/API_AND_SYNC.md`
- Panduan Penggunaan (User Manual): `docs/USER_MANUAL.md`
