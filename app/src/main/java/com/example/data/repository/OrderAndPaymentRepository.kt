package com.example.data.repository

import android.os.Build
import com.example.core.common.AppModule
import com.example.core.common.DeliveryStatus
import com.example.core.common.Formatters
import com.example.core.common.OrderStatus
import com.example.core.common.OrderType
import com.example.core.common.PaymentMethod
import com.example.core.common.PaymentStatus
import com.example.core.common.PaymentType
import com.example.core.common.PermissionAction
import com.example.core.common.PickupStatus
import com.example.core.common.ScheduleConflictLevel
import com.example.core.common.UserSession
import com.example.core.database.AuthAndSettingsDao
import com.example.core.database.CatalogAndCustomerDao
import com.example.core.database.CustomerEntity
import com.example.core.database.DeliveryDetailEntity
import com.example.core.database.OperationsAndSyncDao
import com.example.core.database.OrderAndPaymentDao
import com.example.core.database.OrderEntity
import com.example.core.database.OrderItemEntity
import com.example.core.database.OrderStatusHistoryEntity
import com.example.core.database.OrderWithDetails
import com.example.core.database.PaymentEntity
import com.example.core.database.PickupDetailEntity
import com.example.core.database.ProductEntity
import com.example.core.database.StockMovementEntity
import com.example.core.database.SyncQueueEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Locale
import java.util.UUID

data class OrderItemInput(
    val product: ProductEntity,
    val quantity: Int,
    val notes: String = ""
)

data class DeliveryFormInput(
    val recipientName: String,
    val whatsapp: String,
    val address: String,
    val subdistrict: String = "",
    val district: String = "",
    val city: String = "Gresik",
    val landmark: String = "",
    val notes: String = ""
)

data class PickupFormInput(
    val pickupName: String,
    val whatsapp: String,
    val notes: String = ""
)

data class ScheduleAnalysis(
    val level: ScheduleConflictLevel,
    val sameSlotCount: Int,
    val message: String
)

class OrderAndPaymentRepository(
    private val orderDao: OrderAndPaymentDao,
    private val catalogDao: CatalogAndCustomerDao,
    private val authDao: AuthAndSettingsDao,
    private val opsDao: OperationsAndSyncDao,
    private val authRepo: AuthRepository
) {
    private val json = Json { ignoreUnknownKeys = true }

    fun observeAllOrders(): Flow<List<OrderWithDetails>> = orderDao.observeAllOrdersWithDetails()
    fun observeOrder(orderId: String): Flow<OrderWithDetails?> = orderDao.observeOrderWithDetails(orderId)
    fun observeAllPayments(): Flow<List<PaymentEntity>> = orderDao.observeAllPayments()

    suspend fun evaluateScheduleConflict(
        scheduledDate: String,
        scheduledTime: String,
        excludeOrderId: String? = null
    ): ScheduleAnalysis {
        val settings = authDao.getBusinessSettingsOnce()
        val maxHourly = settings?.maxHourlyOrders ?: 5
        val hourPrefix = scheduledTime.take(2)
        val sameDayOrders = orderDao.getOrdersByScheduledDate(scheduledDate)
            .filter {
                it.id != excludeOrderId &&
                    it.orderStatus != OrderStatus.DIBATALKAN.name &&
                    it.orderStatus != OrderStatus.REFUND.name
            }
        val sameHourCount = sameDayOrders.count { it.scheduledTime.startsWith(hourPrefix) }

        val targetMillis = Formatters.startOfDayMillis(scheduledDate) +
            ((scheduledTime.substringBefore(":").toIntOrNull() ?: 0) * 3_600_000L)
        val diffHours = (targetMillis - System.currentTimeMillis()) / 3_600_000.0

        return when {
            sameHourCount >= maxHourly -> ScheduleAnalysis(
                ScheduleConflictLevel.POTENSI_BENTROK,
                sameHourCount,
                "Potensi bentrok: sudah ada $sameHourCount pesanan pada jam $hourPrefix:xx (kapasitas maks $maxHourly)."
            )
            diffHours in 0.0..2.0 -> ScheduleAnalysis(
                ScheduleConflictLevel.MENDESAK,
                sameHourCount,
                "Pesanan mendesak (< 2 jam dari sekarang). Pastikan dapur siap."
            )
            sameHourCount >= (maxHourly * 0.6).toInt().coerceAtLeast(2) -> ScheduleAnalysis(
                ScheduleConflictLevel.PADAT,
                sameHourCount,
                "Jadwal padat: ada $sameHourCount pesanan lain di jam $hourPrefix:xx."
            )
            else -> ScheduleAnalysis(
                ScheduleConflictLevel.NORMAL,
                sameHourCount,
                "Jadwal normal ($sameHourCount pesanan di jam $hourPrefix:xx)."
            )
        }
    }

    suspend fun createOrder(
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
        isUrgent: Boolean
    ): Result<OrderWithDetails> = runCatching {
        require(actor.hasPermission(AppModule.ORDERS, PermissionAction.CREATE)) {
            "Anda tidak memiliki izin membuat pesanan."
        }
        require(items.isNotEmpty()) { "Minimal pilih 1 item menu." }
        require(items.all { it.quantity > 0 }) { "Quantity item harus > 0." }

        val settings = authDao.getBusinessSettingsOnce()
        val now = System.currentTimeMillis()
        val orderId = UUID.randomUUID().toString()
        val prefix = settings?.orderNumberPrefix?.ifBlank { "DBJ" } ?: "DBJ"
        val dateStamp = Formatters.orderDateStamp(now)
        val existingCount = orderDao.countOrdersWithNumberPrefix("$prefix-$dateStamp-%")
        val seq = String.format(Locale.US, "%04d", existingCount + 1)
        val orderNumber = "$prefix-$dateStamp-$seq"

        val subtotal = items.sumOf { it.product.sellingPrice * it.quantity }
        val cleanDiscount = discount.coerceIn(0.0, subtotal)
        val cleanDeliveryFee = if (orderType == OrderType.DELIVERY) deliveryFee.coerceAtLeast(0.0) else 0.0
        val taxPercent = if (applyTax && (settings?.taxEnabled == true)) settings.taxPercent else 0.0
        val tax = ((subtotal - cleanDiscount) * taxPercent / 100.0).coerceAtLeast(0.0)
        val total = (subtotal - cleanDiscount + cleanDeliveryFee + tax).coerceAtLeast(0.0)

        val validPay = initialPaymentAmount.coerceIn(0.0, total)
        val remaining = (total - validPay).coerceAtLeast(0.0)
        val paymentStatus = derivePaymentStatus(total, validPay, hasRefund = false)

        val order = OrderEntity(
            id = orderId,
            orderNumber = orderNumber,
            customerId = customer.id,
            customerNameSnapshot = customer.name,
            customerWhatsappSnapshot = customer.whatsapp,
            orderType = orderType.name,
            orderDate = now,
            scheduledDate = scheduledDate,
            scheduledTime = scheduledTime,
            subtotal = subtotal,
            discount = cleanDiscount,
            deliveryFee = cleanDeliveryFee,
            tax = tax,
            total = total,
            paidAmount = validPay,
            remainingAmount = remaining,
            paymentStatus = paymentStatus.name,
            orderStatus = initialStatus.name,
            customerNotes = customerNotes.trim(),
            kitchenNotes = kitchenNotes.trim(),
            deliveryNotes = deliveryInput?.notes?.trim() ?: "",
            cashierId = actor.userId,
            cashierNameSnapshot = actor.name,
            isUrgent = isUrgent,
            isLocked = paymentStatus == PaymentStatus.LUNAS,
            deviceId = "${Build.MANUFACTURER}-${Build.MODEL}",
            syncStatus = "PENDING",
            version = 1,
            createdAt = now,
            updatedAt = now
        )

        val orderItems = items.map { input ->
            OrderItemEntity(
                id = UUID.randomUUID().toString(),
                orderId = orderId,
                productId = input.product.id,
                productNameSnapshot = input.product.name,
                unitPriceSnapshot = input.product.sellingPrice,
                costPriceSnapshot = input.product.costPrice,
                unitSnapshot = input.product.unit,
                quantity = input.quantity,
                subtotal = input.product.sellingPrice * input.quantity,
                notes = input.notes.trim()
            )
        }

        val deliveryDetail = if (orderType == OrderType.DELIVERY) {
            val d = deliveryInput ?: DeliveryFormInput(
                recipientName = customer.name,
                whatsapp = customer.whatsapp,
                address = customer.address
            )
            DeliveryDetailEntity(
                id = UUID.randomUUID().toString(),
                orderId = orderId,
                recipientName = d.recipientName.ifBlank { customer.name },
                whatsapp = Formatters.normalizeWhatsAppNumber(d.whatsapp.ifBlank { customer.whatsapp }),
                address = d.address.ifBlank { customer.address },
                subdistrict = d.subdistrict.ifBlank { customer.subdistrict },
                district = d.district.ifBlank { customer.district },
                city = d.city.ifBlank { customer.city },
                landmark = d.landmark.ifBlank { customer.landmark },
                deliveryFee = cleanDeliveryFee,
                scheduledDate = scheduledDate,
                scheduledTime = scheduledTime,
                deliveryStatus = DeliveryStatus.MENUNGGU_PENGIRIMAN.name,
                notes = d.notes.trim()
            )
        } else null

        val pickupDetail = if (orderType == OrderType.PICKUP) {
            val p = pickupInput ?: PickupFormInput(customer.name, customer.whatsapp)
            PickupDetailEntity(
                id = UUID.randomUUID().toString(),
                orderId = orderId,
                pickupName = p.pickupName.ifBlank { customer.name },
                whatsapp = Formatters.normalizeWhatsAppNumber(p.whatsapp.ifBlank { customer.whatsapp }),
                scheduledDate = scheduledDate,
                scheduledTime = scheduledTime,
                pickupStatus = PickupStatus.MENUNGGU_PRODUKSI.name,
                notes = p.notes.trim()
            )
        } else null

        val initialPayment = if (validPay > 0.0) {
            val actualType = if (validPay >= total) PaymentType.PELUNASAN else initialPaymentType
            PaymentEntity(
                id = UUID.randomUUID().toString(),
                orderId = orderId,
                paymentMethod = initialPaymentMethod.name,
                amount = validPay,
                paymentType = actualType.name,
                paymentStatus = paymentStatus.name,
                paymentDate = now,
                recordedBy = actor.userId,
                recordedByName = actor.name,
                notes = "Pembayaran awal saat pembuatan pesanan"
            )
        } else null

        val history = OrderStatusHistoryEntity(
            id = UUID.randomUUID().toString(),
            orderId = orderId,
            oldStatus = "DRAFT",
            newStatus = initialStatus.name,
            changedBy = actor.userId,
            changedByName = actor.name,
            changedAt = now,
            notes = "Pesanan dibuat oleh ${actor.name}"
        )

        orderDao.saveFullOrderAtomic(
            order = order,
            items = orderItems,
            delivery = deliveryDetail,
            pickup = pickupDetail,
            initialPayment = initialPayment,
            initialHistory = history
        )

        enqueueSync("ORDER", orderId, "UPSERT", json.encodeToString(order))
        if (initialPayment != null) {
            enqueueSync("PAYMENT", initialPayment.id, "PAYMENT_APPEND", json.encodeToString(initialPayment))
        }
        authRepo.logAudit(
            actor.userId,
            actor.name,
            "CREATE_ORDER",
            AppModule.ORDERS.name,
            orderId,
            "${order.orderNumber} (${Formatters.formatRupiah(order.total)})"
        )
        orderDao.getOrderWithDetailsOnce(orderId) ?: error("Gagal memuat pesanan baru.")
    }

    suspend fun transitionOrderStatus(
        actor: UserSession,
        orderId: String,
        newStatus: OrderStatus,
        notes: String = ""
    ): Result<Unit> = runCatching {
        val canUpdate = actor.hasPermission(AppModule.ORDERS, PermissionAction.EDIT) ||
            actor.hasPermission(AppModule.KITCHEN, PermissionAction.EDIT) ||
            actor.hasPermission(AppModule.DELIVERY, PermissionAction.EDIT) ||
            (newStatus == OrderStatus.DIBATALKAN && actor.hasPermission(AppModule.ORDERS, PermissionAction.CANCEL))
        require(canUpdate) { "Anda tidak memiliki izin mengubah status pesanan." }

        val details = orderDao.getOrderWithDetailsOnce(orderId) ?: error("Pesanan tidak ditemukan.")
        val order = details.order
        if (newStatus == OrderStatus.DIBATALKAN && order.paymentStatus == PaymentStatus.LUNAS.name && !actor.isOwner) {
            require(actor.hasPermission(AppModule.ORDERS, PermissionAction.CANCEL)) {
                "Pesanan lunas hanya dapat dibatalkan dengan izin khusus."
            }
        }

        val now = System.currentTimeMillis()
        val updatedOrder = order.copy(
            orderStatus = newStatus.name,
            isLocked = order.isLocked || newStatus == OrderStatus.SELESAI,
            version = order.version + 1,
            syncStatus = "PENDING",
            updatedAt = now
        )
        orderDao.updateOrder(updatedOrder)
        orderDao.insertStatusHistory(
            OrderStatusHistoryEntity(
                id = UUID.randomUUID().toString(),
                orderId = orderId,
                oldStatus = order.orderStatus,
                newStatus = newStatus.name,
                changedBy = actor.userId,
                changedByName = actor.name,
                changedAt = now,
                notes = notes.ifBlank { "Status diubah ke ${newStatus.label}" }
            )
        )

        // Sync Delivery/Pickup detail sub-status automatically
        details.delivery?.let { d ->
            val mapped = when (newStatus) {
                OrderStatus.SIAP -> DeliveryStatus.SIAP_DIKIRIM.name
                OrderStatus.DALAM_PENGIRIMAN -> DeliveryStatus.DALAM_PENGIRIMAN.name
                OrderStatus.SELESAI -> DeliveryStatus.TERKIRIM.name
                else -> d.deliveryStatus
            }
            if (mapped != d.deliveryStatus) {
                orderDao.upsertDeliveryDetail(
                    d.copy(
                        deliveryStatus = mapped,
                        deliveredAt = if (newStatus == OrderStatus.SELESAI) now else d.deliveredAt
                    )
                )
            }
        }
        details.pickup?.let { p ->
            val mapped = when (newStatus) {
                OrderStatus.MENUNGGU_PRODUKSI -> PickupStatus.MENUNGGU_PRODUKSI.name
                OrderStatus.SEDANG_DIPROSES -> PickupStatus.SEDANG_DIPROSES.name
                OrderStatus.SIAP -> PickupStatus.SIAP_DIAMBIL.name
                OrderStatus.SELESAI -> PickupStatus.SUDAH_DIAMBIL.name
                else -> p.pickupStatus
            }
            if (mapped != p.pickupStatus) {
                orderDao.upsertPickupDetail(
                    p.copy(
                        pickupStatus = mapped,
                        pickedUpAt = if (newStatus == OrderStatus.SELESAI) now else p.pickedUpAt
                    )
                )
            }
        }

        // Optional BOM stock deduction ONLY if enabled and recipes are registered
        if (newStatus == OrderStatus.SEDANG_DIPROSES &&
            order.orderStatus != OrderStatus.SEDANG_DIPROSES.name
        ) {
            val settings = authDao.getBusinessSettingsOnce()
            if (settings?.inventoryModuleEnabled == true && settings.autoDeductStockOnProduction) {
                deductBomInventoryForOrder(details, actor, now)
            }
        }

        enqueueSync("ORDER", orderId, "STATUS_UPDATE", json.encodeToString(updatedOrder))
        authRepo.logAudit(
            actor.userId,
            actor.name,
            "ORDER_STATUS",
            AppModule.ORDERS.name,
            orderId,
            "${order.orderNumber}: ${order.orderStatus} -> ${newStatus.name}"
        )
    }

    private suspend fun deductBomInventoryForOrder(
        details: OrderWithDetails,
        actor: UserSession,
        now: Long
    ) {
        details.items.forEach { item ->
            val recipes = opsDao.getRecipesForProduct(item.productId)
            recipes.forEach { recipe ->
                val inv = opsDao.getInventoryById(recipe.inventoryId) ?: return@forEach
                val deductQty = recipe.quantityPerUnit * item.quantity
                val newQty = (inv.quantity - deductQty).coerceAtLeast(0.0)
                opsDao.upsertInventory(inv.copy(quantity = newQty, updatedAt = now))
                opsDao.insertStockMovement(
                    StockMovementEntity(
                        id = UUID.randomUUID().toString(),
                        inventoryId = inv.id,
                        movementType = "PRODUCTION",
                        quantity = -deductQty,
                        referenceId = details.order.orderNumber,
                        notes = "Produksi ${item.productNameSnapshot} x${item.quantity}",
                        createdAt = now,
                        createdBy = actor.name
                    )
                )
            }
        }
    }

    suspend fun updateOrderSchedule(
        actor: UserSession,
        orderId: String,
        newDate: String,
        newTime: String
    ): Result<Unit> = runCatching {
        require(
            actor.hasPermission(AppModule.ORDERS, PermissionAction.EDIT) ||
                actor.hasPermission(AppModule.CALENDAR, PermissionAction.EDIT)
        ) { "Tidak memiliki izin mengubah jadwal pesanan." }
        val details = orderDao.getOrderWithDetailsOnce(orderId) ?: error("Pesanan tidak ditemukan.")
        val now = System.currentTimeMillis()
        orderDao.updateOrder(
            details.order.copy(
                scheduledDate = newDate,
                scheduledTime = newTime,
                version = details.order.version + 1,
                updatedAt = now
            )
        )
        details.delivery?.let {
            orderDao.upsertDeliveryDetail(it.copy(scheduledDate = newDate, scheduledTime = newTime))
        }
        details.pickup?.let {
            orderDao.upsertPickupDetail(it.copy(scheduledDate = newDate, scheduledTime = newTime))
        }
        authRepo.logAudit(
            actor.userId,
            actor.name,
            "RESCHEDULE_ORDER",
            AppModule.CALENDAR.name,
            orderId,
            "${details.order.orderNumber} -> $newDate $newTime"
        )
    }

    suspend fun recordPayment(
        actor: UserSession,
        orderId: String,
        amount: Double,
        method: PaymentMethod,
        type: PaymentType,
        referenceNumber: String,
        notes: String,
        proofUri: String? = null
    ): Result<PaymentEntity> = runCatching {
        val reqAction = if (type == PaymentType.REFUND) PermissionAction.REFUND else PermissionAction.CREATE
        require(actor.hasPermission(AppModule.PAYMENTS, reqAction)) {
            "Anda tidak memiliki izin untuk mencatat ${type.label}."
        }
        require(amount > 0.0) { "Nominal pembayaran harus > 0." }
        val order = orderDao.getOrderById(orderId) ?: error("Pesanan tidak ditemukan.")
        val existingPayments = orderDao.getPaymentsForOrder(orderId).filter { it.isValid }
        val currentPaid = existingPayments.sumOf { it.amount }

        val signedAmount = when (type) {
            PaymentType.REFUND -> {
                require(amount <= currentPaid) { "Refund tidak boleh melebihi total pembayaran masuk." }
                -amount
            }
            PaymentType.ADJUSTMENT -> -amount // Reversal/koreksi ledger
            else -> amount
        }

        val newPaid = (currentPaid + signedAmount).coerceAtLeast(0.0)
        val newRemaining = (order.total - newPaid).coerceAtLeast(0.0)
        val hasRefund = type == PaymentType.REFUND || existingPayments.any { it.paymentType == PaymentType.REFUND.name }
        val newPayStatus = derivePaymentStatus(order.total, newPaid, hasRefund)
        val now = System.currentTimeMillis()

        val payment = PaymentEntity(
            id = UUID.randomUUID().toString(),
            orderId = orderId,
            paymentMethod = method.name,
            amount = signedAmount,
            paymentType = type.name,
            paymentStatus = newPayStatus.name,
            paymentDate = now,
            recordedBy = actor.userId,
            recordedByName = actor.name,
            referenceNumber = referenceNumber.trim(),
            proofUri = proofUri,
            notes = notes.trim(),
            isValid = true
        )
        orderDao.insertPayment(payment)
        val updatedOrder = order.copy(
            paidAmount = newPaid,
            remainingAmount = newRemaining,
            paymentStatus = newPayStatus.name,
            isLocked = newPayStatus == PaymentStatus.LUNAS || order.isLocked,
            orderStatus = if (type == PaymentType.REFUND && newPayStatus == PaymentStatus.REFUND_PENUH) {
                OrderStatus.REFUND.name
            } else order.orderStatus,
            version = order.version + 1,
            syncStatus = "PENDING",
            updatedAt = now
        )
        orderDao.updateOrder(updatedOrder)

        enqueueSync("PAYMENT", payment.id, "PAYMENT_APPEND", json.encodeToString(payment))
        authRepo.logAudit(
            actor.userId,
            actor.name,
            "RECORD_PAYMENT",
            AppModule.PAYMENTS.name,
            payment.id,
            "${order.orderNumber} ${type.label} ${Formatters.formatRupiah(signedAmount)}"
        )
        payment
    }

    private fun derivePaymentStatus(
        total: Double,
        paid: Double,
        hasRefund: Boolean
    ): PaymentStatus {
        return when {
            hasRefund && paid <= 0.0 -> PaymentStatus.REFUND_PENUH
            hasRefund && paid < total -> PaymentStatus.REFUND_SEBAGIAN
            paid <= 0.0 -> PaymentStatus.BELUM_DIBAYAR
            paid + 0.01 >= total -> PaymentStatus.LUNAS
            paid > 0.0 && paid < total * 0.5 -> PaymentStatus.DP
            else -> PaymentStatus.DIBAYAR_SEBAGIAN
        }
    }

    private suspend fun enqueueSync(entityType: String, entityId: String, operation: String, payload: String) {
        val now = System.currentTimeMillis()
        opsDao.upsertSyncQueueItem(
            SyncQueueEntity(
                id = UUID.randomUUID().toString(),
                entityType = entityType,
                entityId = entityId,
                operation = operation,
                payloadJson = payload,
                status = "PENDING",
                retryCount = 0,
                createdAt = now,
                updatedAt = now
            )
        )
    }
}
