package com.example.feature.orders

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.common.AppModule
import com.example.core.common.Formatters
import com.example.core.common.OrderStatus
import com.example.core.common.PaymentMethod
import com.example.core.common.PaymentStatus
import com.example.core.common.PaymentType
import com.example.core.common.PermissionAction
import com.example.core.common.ReceiptFormat
import com.example.core.common.UserSession
import com.example.core.database.OrderWithDetails
import com.example.core.designsystem.DbjCard
import com.example.core.designsystem.EmptyStateView
import com.example.core.designsystem.MonoFontFamily
import com.example.core.designsystem.StatusBlue
import com.example.core.designsystem.StatusGreen
import com.example.core.designsystem.StatusOrange
import com.example.core.designsystem.StatusPill
import com.example.core.designsystem.StatusRed

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderDetailScreen(
    session: UserSession,
    orderWithDetails: OrderWithDetails?,
    onBack: () -> Unit,
    onTransitionStatus: (OrderStatus, String) -> Unit,
    onRecordPayment: (amount: Double, method: PaymentMethod, type: PaymentType, ref: String, notes: String) -> Unit,
    onPrintReceipt: (Activity?, ReceiptFormat, Boolean) -> Unit,
    onShareThermalText: (Int) -> Unit,
    onWhatsAppConfirm: () -> Unit,
    onWhatsAppPaymentReminder: () -> Unit,
    onOpenMaps: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val activity = context as? Activity

    var showPaymentDialog by remember { mutableStateOf(false) }
    var showPrintDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = orderWithDetails?.order?.orderNumber ?: "Detail Pesanan",
                        fontFamily = MonoFontFamily
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Kembali")
                    }
                }
            )
        }
    ) { innerPadding ->
        if (orderWithDetails == null) {
            EmptyStateView(
                title = "Pesanan Tidak Ditemukan",
                message = "Data pesanan tidak tersedia.",
                modifier = Modifier.padding(innerPadding)
            )
            return@Scaffold
        }

        val o = orderWithDetails.order
        val curStatus = runCatching { OrderStatus.valueOf(o.orderStatus) }.getOrDefault(OrderStatus.BARU)
        val payStatus = runCatching { PaymentStatus.valueOf(o.paymentStatus) }.getOrDefault(PaymentStatus.BELUM_DIBAYAR)

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header & Quick Actions
            item {
                DbjCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(label = curStatus.label, color = StatusBlue)
                        StatusPill(
                            label = payStatus.label,
                            color = if (payStatus == PaymentStatus.LUNAS) StatusGreen else StatusOrange
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(o.customerNameSnapshot, style = MaterialTheme.typography.titleLarge)
                    Text(
                        "WA: ${o.customerWhatsappSnapshot} • Kasir: ${o.cashierNameSnapshot}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Jadwal: ${Formatters.isoToDisplayDate(o.scheduledDate)} jam ${o.scheduledTime}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(Modifier.height(12.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            Button(onClick = onWhatsAppConfirm, modifier = Modifier.height(48.dp)) {
                                Icon(Icons.Outlined.Chat, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("WA Konfirmasi")
                            }
                        }
                        if (o.remainingAmount > 0.0) {
                            item {
                                OutlinedButton(onClick = onWhatsAppPaymentReminder, modifier = Modifier.height(48.dp)) {
                                    Text("WA Tagih Sisa")
                                }
                            }
                        }
                        if (session.hasPermission(AppModule.ORDERS, PermissionAction.PRINT)) {
                            item {
                                OutlinedButton(
                                    onClick = { showPrintDialog = true },
                                    modifier = Modifier.height(48.dp).testTag("detail_print_btn")
                                ) {
                                    Icon(Icons.Outlined.Print, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Nota / PDF")
                                }
                            }
                        }
                        if (session.hasPermission(AppModule.PAYMENTS, PermissionAction.CREATE)) {
                            item {
                                Button(
                                    onClick = { showPaymentDialog = true },
                                    modifier = Modifier.height(48.dp).testTag("detail_add_payment_btn")
                                ) {
                                    Icon(Icons.Outlined.Payments, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Catat Bayar")
                                }
                            }
                        }
                    }
                }
            }

            // Status Transition Buttons
            if (session.hasPermission(AppModule.ORDERS, PermissionAction.EDIT) ||
                session.hasPermission(AppModule.KITCHEN, PermissionAction.EDIT)
            ) {
                item {
                    DbjCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Alur Status Pesanan", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(OrderStatus.entries) { st ->
                                val isCancelOrRefund = st == OrderStatus.DIBATALKAN || st == OrderStatus.REFUND
                                val allowed = !isCancelOrRefund || session.hasPermission(AppModule.ORDERS, PermissionAction.CANCEL)
                                if (allowed) {
                                    FilterChip(
                                        selected = curStatus == st,
                                        onClick = { onTransitionStatus(st, "Diubah dari Detail Pesanan") },
                                        label = { Text(st.label) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Delivery / Pickup info
            orderWithDetails.delivery?.let { d ->
                item {
                    DbjCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Detail Pengiriman (Delivery)", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(6.dp))
                        Text("Penerima: ${d.recipientName} (${d.whatsapp})")
                        Text("Alamat: ${d.address} ${d.subdistrict} ${d.district} ${d.city}")
                        if (d.landmark.isNotBlank()) Text("Patokan: ${d.landmark}")
                        if (d.courierName.isNotBlank()) Text("Kurir: ${d.courierName}", fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { onOpenMaps("${d.address} ${d.district} ${d.city}") },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Outlined.LocationOn, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Buka Google Maps")
                        }
                    }
                }
            }
            orderWithDetails.pickup?.let { p ->
                item {
                    DbjCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Detail Pengambilan (Pickup)", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(6.dp))
                        Text("Pengambil: ${p.pickupName} (${p.whatsapp})")
                        Text("Status Pickup: ${p.pickupStatus}")
                    }
                }
            }

            // Items & Financial Totals
            item {
                DbjCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Rincian Menu", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    orderWithDetails.items.forEach { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${item.productNameSnapshot} x${item.quantity}", fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${Formatters.formatRupiah(item.unitPriceSnapshot)} / ${item.unitSnapshot}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (item.notes.isNotBlank()) {
                                    Text("Catatan: ${item.notes}", style = MaterialTheme.typography.bodySmall, color = StatusOrange)
                                }
                            }
                            Text(Formatters.formatRupiah(item.subtotal), fontWeight = FontWeight.SemiBold)
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    DetailPriceRow("Subtotal", o.subtotal)
                    if (o.discount > 0) DetailPriceRow("Diskon", -o.discount)
                    if (o.deliveryFee > 0) DetailPriceRow("Biaya Delivery", o.deliveryFee)
                    if (o.tax > 0) DetailPriceRow("Pajak", o.tax)
                    DetailPriceRow("TOTAL TAGIHAN", o.total, bold = true)
                    DetailPriceRow("Total Pembayaran", o.paidAmount)
                    DetailPriceRow("Sisa Pembayaran", o.remainingAmount, bold = true, highlightRed = o.remainingAmount > 0)
                }
            }

            // Payment Ledger
            item {
                DbjCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Ledger Pembayaran (${orderWithDetails.payments.size})", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    if (orderWithDetails.payments.isEmpty()) {
                        Text("Belum ada catatan pembayaran.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        orderWithDetails.payments.forEach { p ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${p.paymentType} • ${p.paymentMethod}", fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "${Formatters.formatDateTime(p.paymentDate)} • ${p.recordedByName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = Formatters.formatRupiah(p.amount),
                                    fontWeight = FontWeight.Bold,
                                    color = if (p.amount >= 0) StatusGreen else StatusRed
                                )
                            }
                        }
                    }
                }
            }

            // Status History
            item {
                DbjCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Histori Perubahan Status", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    orderWithDetails.statusHistory.forEach { h ->
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            Text("${h.oldStatus} → ${h.newStatus}", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                            Text(
                                "${Formatters.formatDateTime(h.changedAt)} oleh ${h.changedByName} • ${h.notes}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPaymentDialog && orderWithDetails != null) {
        var amountText by remember {
            mutableStateOf(orderWithDetails.order.remainingAmount.toLong().coerceAtLeast(0L).toString())
        }
        var method by remember { mutableStateOf(PaymentMethod.TUNAI) }
        var type by remember { mutableStateOf(PaymentType.PELUNASAN) }
        var ref by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showPaymentDialog = false },
            title = { Text("Catat Pembayaran / Refund") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it.filter { c -> c.isDigit() } },
                        label = { Text("Nominal (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(PaymentType.entries) { pt ->
                            val allowed = pt != PaymentType.REFUND || session.hasPermission(AppModule.PAYMENTS, PermissionAction.REFUND)
                            if (allowed) {
                                FilterChip(selected = type == pt, onClick = { type = pt }, label = { Text(pt.label) })
                            }
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(PaymentMethod.entries) { pm ->
                            FilterChip(selected = method == pm, onClick = { method = pm }, label = { Text(pm.label) })
                        }
                    }
                    OutlinedTextField(value = ref, onValueChange = { ref = it }, label = { Text("Nomor Referensi (opsional)") }, singleLine = true)
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Catatan") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amountText.toDoubleOrNull() ?: 0.0
                    onRecordPayment(amt, method, type, ref, notes)
                    showPaymentDialog = false
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showPaymentDialog = false }) { Text("Batal") } }
        )
    }

    if (showPrintDialog) {
        var selectedFormat by remember { mutableStateOf(ReceiptFormat.THERMAL_80) }
        AlertDialog(
            onDismissRequest = { showPrintDialog = false },
            title = { Text("Cetak & Bagikan Nota") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Pilih format kertas nota:", style = MaterialTheme.typography.bodyMedium)
                    ReceiptFormat.entries.forEach { fmt ->
                        FilterChip(
                            selected = selectedFormat == fmt,
                            onClick = { selectedFormat = fmt },
                            label = { Text(fmt.label) }
                        )
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        onPrintReceipt(activity, selectedFormat, false)
                        showPrintDialog = false
                    }) {
                        Icon(Icons.Outlined.Share, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Share PDF")
                    }
                    Button(onClick = {
                        onPrintReceipt(activity, selectedFormat, true)
                        showPrintDialog = false
                    }) {
                        Icon(Icons.Outlined.Print, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Cetak")
                    }
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        onShareThermalText(if (selectedFormat == ReceiptFormat.THERMAL_58) 32 else 48)
                        showPrintDialog = false
                    }) { Text("ESC/POS Teks") }
                    TextButton(onClick = { showPrintDialog = false }) { Text("Tutup") }
                }
            }
        )
    }
}

@Composable
private fun DetailPriceRow(label: String, value: Double, bold: Boolean = false, highlightRed: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
        )
        Text(
            Formatters.formatRupiah(value),
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
            color = if (highlightRed) StatusRed else MaterialTheme.colorScheme.onSurface
        )
    }
}
