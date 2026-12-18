# Database Schema & Entity Relationship Diagram (ERD)

Database lokal menggunakan **Room (SQLite)** dengan 22 tabel relasional, foreign key, dan index. Skema PostgreSQL/Supabase yang setara tersedia pada `docs/supabase_schema.sql`.

## Diagram Relasi Utama (ERD)
```
Roles (1) ──< RolePermissions >── (1) Permissions
Roles (1) ──< Users (is_owner, password_auth_reference)

MenuCategories (1) ──< Products (1) ──< ProductRecipes >── (1) Inventory (1) ──< StockMovements

Customers (1) ──< Orders (order_number UNIQUE)
                    ├──< OrderItems (snapshot harga & modal saat transaksi)
                    ├── (0..1) DeliveryDetails (courier_id, alamat, status)
                    ├── (0..1) PickupDetails (pickup_name, jadwal, status)
                    ├──< Payments (ledger immutable; koreksi via adjustment/refund)
                    └──< OrderStatusHistory (audit perubahan status)

Expenses (recorded_by, approval_status)
BusinessSettings (identitas bisnis, branding, warna, pajak, template WA, cloud config)
AuditLogs | LoginHistory | BackupHistory | SyncQueue (UUID antrean sinkronisasi offline)
```

## Aturan Integritas Data
- **Snapshot Harga**: Perubahan harga jual/modal di `products` tidak pernah mengubah nilai `order_items` atau `orders` lama.
- **Ledger Pembayaran Immutable**: Pembayaran tidak pernah dihapus; koreksi menggunakan entri `ADJUSTMENT` atau `REFUND` negatif.
- **Migrasi**: `DapurDatabase.MIGRATION_1_2` memastikan skema dapat ditingkatkan tanpa kehilangan data.
