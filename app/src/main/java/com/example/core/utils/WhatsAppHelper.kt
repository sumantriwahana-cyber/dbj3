package com.example.core.utils

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.core.common.Formatters
import com.example.core.common.OrderStatus
import com.example.core.common.OrderType
import com.example.core.database.BusinessSettingsEntity
import com.example.core.database.OrderEntity
import com.example.core.database.OrderWithDetails
import java.net.URLEncoder

object WhatsAppHelper {

    fun buildOrderConfirmMessage(
        orderWithDetails: OrderWithDetails,
        settings: BusinessSettingsEntity
    ): String {
        val order = orderWithDetails.order
        val itemsText = orderWithDetails.items.joinToString("\n") { item ->
            "- ${item.productNameSnapshot} x${item.quantity} = ${Formatters.formatRupiah(item.subtotal)}" +
                if (item.notes.isNotBlank()) " (${item.notes})" else ""
        }
        val orderTypeLabel = runCatching { OrderType.valueOf(order.orderType).label }.getOrDefault(order.orderType)
        val statusLabel = runCatching { OrderStatus.valueOf(order.orderStatus).label }.getOrDefault(order.orderStatus)

        return settings.waTemplateConfirm
            .replace("[Nama Pelanggan]", order.customerNameSnapshot)
            .replace("[Nama Usaha]", settings.businessName)
            .replace("[Alamat Usaha]", settings.address)
            .replace("[WhatsApp Usaha]", settings.whatsapp)
            .replace("[Nomor Pesanan]", order.orderNumber)
            .replace("[Tanggal]", Formatters.isoToDisplayDate(order.scheduledDate))
            .replace("[Jam]", order.scheduledTime)
            .replace("[Jenis Pesanan]", orderTypeLabel)
            .replace("[Delivery/Pickup]", orderTypeLabel)
            .replace("[Daftar Menu]", itemsText)
            .replace("Rp[Total]", Formatters.formatRupiah(order.total))
            .replace("[Total]", Formatters.formatRupiah(order.total))
            .replace("Rp[DP]", Formatters.formatRupiah(order.paidAmount))
            .replace("[DP]", Formatters.formatRupiah(order.paidAmount))
            .replace("Rp[Sisa]", Formatters.formatRupiah(order.remainingAmount))
            .replace("[Sisa]", Formatters.formatRupiah(order.remainingAmount))
            .replace("[Status Pesanan]", statusLabel)
    }

    fun buildPaymentReminderMessage(
        order: OrderEntity,
        settings: BusinessSettingsEntity
    ): String {
        return settings.waTemplatePayment
            .replace("[Nama Pelanggan]", order.customerNameSnapshot)
            .replace("[Nomor Pesanan]", order.orderNumber)
            .replace("Rp[Sisa Pembayaran]", Formatters.formatRupiah(order.remainingAmount))
            .replace("[Sisa Pembayaran]", Formatters.formatRupiah(order.remainingAmount))
            .replace("[Nama Usaha]", settings.businessName)
            .replace("[WhatsApp Usaha]", settings.whatsapp)
    }

    fun buildScheduleReminderMessage(
        order: OrderEntity,
        settings: BusinessSettingsEntity
    ): String {
        val orderTypeLabel = runCatching { OrderType.valueOf(order.orderType).label }.getOrDefault(order.orderType)
        return settings.waTemplateSchedule
            .replace("[Nama Pelanggan]", order.customerNameSnapshot)
            .replace("[Nama Usaha]", settings.businessName)
            .replace("[Tanggal]", Formatters.isoToDisplayDate(order.scheduledDate))
            .replace("[Jam]", order.scheduledTime)
            .replace("[Jenis Pesanan]", orderTypeLabel)
            .replace("[Delivery/Pickup]", orderTypeLabel)
            .replace("[Nomor Pesanan]", order.orderNumber)
    }

    fun openWhatsAppChat(context: Context, rawPhone: String, message: String): Result<Unit> {
        return try {
            val normalized = Formatters.normalizeWhatsAppNumber(rawPhone)
            if (normalized.isBlank()) {
                return Result.failure(IllegalArgumentException("Nomor WhatsApp pelanggan kosong atau tidak valid."))
            }
            val encodedMsg = URLEncoder.encode(message, "UTF-8")
            val uri = Uri.parse("https://wa.me/$normalized?text=$encodedMsg")
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
