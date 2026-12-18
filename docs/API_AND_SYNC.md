# Konfigurasi Cloud Backend, Supabase & Sinkronisasi

Aplikasi bekerja penuh dalam mode **Offline-First** menggunakan Room Database. Untuk sinkronisasi multi-perangkat (Owner, Kasir, Dapur, Kurir):

## 1. Menyiapkan Database PostgreSQL / Supabase
1. Buat project baru di Supabase atau server PostgreSQL + FastAPI.
2. Jalankan SQL migrasi pada file `docs/supabase_schema.sql` di SQL Editor.
3. Aktifkan Row Level Security (RLS) dan fungsi server-side untuk validasi role & anti-duplikasi UUID.

## 2. Menghubungkan Aplikasi Android
1. Login sebagai **Owner** di aplikasi.
2. Buka menu **Pengaturan & Akun → Cloud & Sync**.
3. Masukkan **Base URL Backend** (mis. `https://api.bisnisanda.com`) dan **Client/Anon Token**.
4. Aktifkan **Sinkronisasi Latar Belakang** lalu simpan.
5. Jangan pernah memasukkan Service Role Key backend ke dalam source code Android.

## 3. Kontrak Endpoint Sync Batch (`POST /api/v1/sync/batch`)
```json
{
  "clientTimestamp": 1766051000000,
  "items": [
    {
      "uuid": "uuid-unik-per-operasi",
      "entityType": "ORDER | PAYMENT | CUSTOMER | PRODUCT",
      "entityId": "id-entitas",
      "operation": "UPSERT | STATUS_UPDATE | PAYMENT_APPEND",
      "payloadJson": "{...}"
    }
  ]
}
```
- Server wajib mengecek `uuid` agar transaksi yang dikirim ulang akibat retry jaringan tidak terduplikasi.
- Transaksi `PAYMENT_APPEND` bersifat append-only (tidak boleh ditimpa last-write-wins).
