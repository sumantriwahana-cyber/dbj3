package com.example.data.repository

import com.example.core.common.AppModule
import com.example.core.common.DeliveryStatus
import com.example.core.common.ExpenseCategory
import com.example.core.common.Formatters
import com.example.core.common.OrderStatus
import com.example.core.common.PaymentMethod
import com.example.core.common.PermissionAction
import com.example.core.common.PickupStatus
import com.example.core.common.UserSession
import com.example.core.database.ExpenseEntity
import com.example.core.database.InventoryEntity
import com.example.core.database.OperationsAndSyncDao
import com.example.core.database.OrderAndPaymentDao
import com.example.core.database.OrderStatusHistoryEntity
import com.example.core.database.StockMovementEntity
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class OperationsRepository(
    private val orderDao: OrderAndPaymentDao,
    private val opsDao: OperationsAndSyncDao,
    private val authRepo: AuthRepository
) {
    fun observeExpenses(): Flow<List<ExpenseEntity>> = opsDao.observeAllExpenses()
    fun observeInventory(): Flow<List<InventoryEntity>> = opsDao.observeAllInventory()
    fun observeStockMovements(): Flow<List<StockMovementEntity>> = opsDao.observeStockMovements()

    suspend fun assignCourier(
        actor: UserSession,
        orderId: String,
        courierId: String,
        courierName: String
    ): Result<Unit> = runCatching {
        require(actor.hasPermission(AppModule.DELIVERY, PermissionAction.EDIT)) {
            "Tidak memiliki izin menugaskan kurir."
        }
        val details = orderDao.getOrderWithDetailsOnce(orderId) ?: error("Pesanan tidak ditemukan.")
        val delivery = details.delivery ?: error("Pesanan bukan Delivery.")
        orderDao.upsertDeliveryDetail(
            delivery.copy(courierId = courierId, courierName = courierName)
        )
        authRepo.logAudit(
            actor.userId,
            actor.name,
            "ASSIGN_COURIER",
            AppModule.DELIVERY.name,
            orderId,
            "${details.order.orderNumber} -> Kurir: $courierName"
        )
    }

    suspend fun updateDeliveryStatus(
        actor: UserSession,
        orderId: String,
        newStatus: DeliveryStatus,
        notes: String = ""
    ): Result<Unit> = runCatching {
        require(actor.hasPermission(AppModule.DELIVERY, PermissionAction.EDIT)) {
            "Tidak memiliki izin memperbarui status pengiriman."
        }
        val details = orderDao.getOrderWithDetailsOnce(orderId) ?: error("Pesanan tidak ditemukan.")
        val delivery = details.delivery ?: error("Detail delivery tidak ditemukan.")
        val now = System.currentTimeMillis()
        orderDao.upsertDeliveryDetail(
            delivery.copy(
                deliveryStatus = newStatus.name,
                notes = if (notes.isNotBlank()) notes.trim() else delivery.notes,
                deliveredAt = if (newStatus == DeliveryStatus.TERKIRIM) now else delivery.deliveredAt
            )
        )
        val mappedOrderStatus = when (newStatus) {
            DeliveryStatus.SIAP_DIKIRIM -> OrderStatus.SIAP
            DeliveryStatus.DALAM_PENGIRIMAN -> OrderStatus.DALAM_PENGIRIMAN
            DeliveryStatus.TERKIRIM -> OrderStatus.SELESAI
            else -> null
        }
        if (mappedOrderStatus != null && details.order.orderStatus != mappedOrderStatus.name) {
            orderDao.updateOrder(
                details.order.copy(
                    orderStatus = mappedOrderStatus.name,
                    isLocked = details.order.isLocked || mappedOrderStatus == OrderStatus.SELESAI,
                    updatedAt = now
                )
            )
            orderDao.insertStatusHistory(
                OrderStatusHistoryEntity(
                    id = UUID.randomUUID().toString(),
                    orderId = orderId,
                    oldStatus = details.order.orderStatus,
                    newStatus = mappedOrderStatus.name,
                    changedBy = actor.userId,
                    changedByName = actor.name,
                    changedAt = now,
                    notes = "Status delivery: ${newStatus.label} ${if (notes.isNotBlank()) "($notes)" else ""}"
                )
            )
        }
        authRepo.logAudit(
            actor.userId,
            actor.name,
            "DELIVERY_STATUS",
            AppModule.DELIVERY.name,
            orderId,
            "${details.order.orderNumber}: ${newStatus.label}"
        )
    }

    suspend fun updatePickupStatus(
        actor: UserSession,
        orderId: String,
        newStatus: PickupStatus
    ): Result<Unit> = runCatching {
        require(
            actor.hasPermission(AppModule.DELIVERY, PermissionAction.EDIT) ||
                actor.hasPermission(AppModule.ORDERS, PermissionAction.EDIT)
        ) { "Tidak memiliki izin memperbarui status pickup." }
        val details = orderDao.getOrderWithDetailsOnce(orderId) ?: error("Pesanan tidak ditemukan.")
        val pickup = details.pickup ?: error("Detail pickup tidak ditemukan.")
        val now = System.currentTimeMillis()
        orderDao.upsertPickupDetail(
            pickup.copy(
                pickupStatus = newStatus.name,
                pickedUpAt = if (newStatus == PickupStatus.SUDAH_DIAMBIL) now else pickup.pickedUpAt
            )
        )
        val mappedOrderStatus = when (newStatus) {
            PickupStatus.MENUNGGU_PRODUKSI -> OrderStatus.MENUNGGU_PRODUKSI
            PickupStatus.SEDANG_DIPROSES -> OrderStatus.SEDANG_DIPROSES
            PickupStatus.SIAP_DIAMBIL -> OrderStatus.SIAP
            PickupStatus.SUDAH_DIAMBIL -> OrderStatus.SELESAI
            PickupStatus.TERLAMBAT_DIAMBIL -> null
        }
        if (mappedOrderStatus != null && details.order.orderStatus != mappedOrderStatus.name) {
            orderDao.updateOrder(
                details.order.copy(
                    orderStatus = mappedOrderStatus.name,
                    isLocked = details.order.isLocked || mappedOrderStatus == OrderStatus.SELESAI,
                    updatedAt = now
                )
            )
            orderDao.insertStatusHistory(
                OrderStatusHistoryEntity(
                    id = UUID.randomUUID().toString(),
                    orderId = orderId,
                    oldStatus = details.order.orderStatus,
                    newStatus = mappedOrderStatus.name,
                    changedBy = actor.userId,
                    changedByName = actor.name,
                    changedAt = now,
                    notes = "Status pickup: ${newStatus.label}"
                )
            )
        }
        authRepo.logAudit(
            actor.userId,
            actor.name,
            "PICKUP_STATUS",
            AppModule.DELIVERY.name,
            orderId,
            "${details.order.orderNumber}: ${newStatus.label}"
        )
    }

    suspend fun saveInventoryItem(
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
    ): Result<InventoryEntity> = runCatching {
        val action = if (existingId == null) PermissionAction.CREATE else PermissionAction.EDIT
        require(actor.hasPermission(AppModule.INVENTORY, action)) {
            "Tidak memiliki izin mengelola inventory."
        }
        require(name.isNotBlank()) { "Nama bahan wajib diisi." }
        val now = System.currentTimeMillis()
        val item = InventoryEntity(
            id = existingId ?: UUID.randomUUID().toString(),
            ingredientName = name.trim(),
            category = category.trim().ifBlank { "Bahan Pokok" },
            quantity = quantity.coerceAtLeast(0.0),
            unit = unit.trim().ifBlank { "kg" },
            minimumStock = minimumStock.coerceAtLeast(0.0),
            costPrice = costPrice.coerceAtLeast(0.0),
            supplier = supplier.trim(),
            lastPurchaseDate = now,
            expirationDate = expirationDate.trim(),
            updatedAt = now
        )
        opsDao.upsertInventory(item)
        authRepo.logAudit(actor.userId, actor.name, "SAVE_INVENTORY", AppModule.INVENTORY.name, item.id, "${item.ingredientName} (${item.quantity} ${item.unit})")
        item
    }

    suspend fun recordStockMovement(
        actor: UserSession,
        inventoryId: String,
        movementType: String, // IN, OUT, OPNAME, ADJUSTMENT
        quantityDeltaOrNewOpname: Double,
        notes: String
    ): Result<Unit> = runCatching {
        require(actor.hasPermission(AppModule.INVENTORY, PermissionAction.EDIT)) {
            "Tidak memiliki izin mengubah stok."
        }
        val item = opsDao.getInventoryById(inventoryId) ?: error("Bahan tidak ditemukan.")
        val now = System.currentTimeMillis()
        val (newQty, delta) = when (movementType) {
            "IN" -> (item.quantity + quantityDeltaOrNewOpname) to quantityDeltaOrNewOpname
            "OUT" -> (item.quantity - quantityDeltaOrNewOpname).coerceAtLeast(0.0) to -quantityDeltaOrNewOpname
            "OPNAME" -> quantityDeltaOrNewOpname.coerceAtLeast(0.0) to (quantityDeltaOrNewOpname - item.quantity)
            else -> (item.quantity + quantityDeltaOrNewOpname).coerceAtLeast(0.0) to quantityDeltaOrNewOpname
        }
        opsDao.upsertInventory(
            item.copy(
                quantity = newQty,
                lastPurchaseDate = if (movementType == "IN") now else item.lastPurchaseDate,
                updatedAt = now
            )
        )
        opsDao.insertStockMovement(
            StockMovementEntity(
                id = UUID.randomUUID().toString(),
                inventoryId = inventoryId,
                movementType = movementType,
                quantity = delta,
                notes = notes.trim(),
                createdAt = now,
                createdBy = actor.name
            )
        )
        authRepo.logAudit(actor.userId, actor.name, "STOCK_$movementType", AppModule.INVENTORY.name, inventoryId, "${item.ingredientName}: delta $delta -> $newQty")
    }

    suspend fun saveExpense(
        actor: UserSession,
        existingId: String?,
        category: ExpenseCategory,
        description: String,
        amount: Double,
        paymentMethod: PaymentMethod,
        notes: String,
        receiptUrl: String? = null
    ): Result<ExpenseEntity> = runCatching {
        val action = if (existingId == null) PermissionAction.CREATE else PermissionAction.EDIT
        require(actor.hasPermission(AppModule.EXPENSES, action)) {
            "Tidak memiliki izin mencatat pengeluaran."
        }
        require(description.isNotBlank()) { "Deskripsi pengeluaran wajib diisi." }
        require(amount > 0.0) { "Nominal pengeluaran harus > 0." }
        val now = System.currentTimeMillis()
        val approvalStatus = if (actor.isOwner || actor.hasPermission(AppModule.EXPENSES, PermissionAction.APPROVE)) {
            "APPROVED"
        } else {
            "PENDING"
        }
        val expense = ExpenseEntity(
            id = existingId ?: UUID.randomUUID().toString(),
            category = category.name,
            description = description.trim(),
            amount = amount,
            expenseDate = now,
            paymentMethod = paymentMethod.name,
            recordedBy = actor.userId,
            recordedByName = actor.name,
            approvalStatus = approvalStatus,
            approvedBy = if (approvalStatus == "APPROVED") actor.name else null,
            receiptUrl = receiptUrl,
            notes = notes.trim()
        )
        opsDao.upsertExpense(expense)
        authRepo.logAudit(
            actor.userId,
            actor.name,
            "SAVE_EXPENSE",
            AppModule.EXPENSES.name,
            expense.id,
            "${category.label}: ${Formatters.formatRupiah(amount)} ($approvalStatus)"
        )
        expense
    }

    suspend fun approveExpense(
        actor: UserSession,
        expense: ExpenseEntity,
        approved: Boolean
    ): Result<Unit> = runCatching {
        require(actor.isOwner || actor.hasPermission(AppModule.EXPENSES, PermissionAction.APPROVE)) {
            "Hanya Owner atau pemegang izin setujui yang dapat menyetujui pengeluaran."
        }
        val status = if (approved) "APPROVED" else "REJECTED"
        opsDao.upsertExpense(expense.copy(approvalStatus = status, approvedBy = actor.name))
        authRepo.logAudit(actor.userId, actor.name, "APPROVE_EXPENSE", AppModule.EXPENSES.name, expense.id, "${expense.description}: $status")
    }
}
