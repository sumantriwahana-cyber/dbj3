package com.example.feature.delivery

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.PersonPin
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.common.AppModule
import com.example.core.common.DeliveryStatus
import com.example.core.common.Formatters
import com.example.core.common.OrderStatus
import com.example.core.common.OrderType
import com.example.core.common.PaymentStatus
import com.example.core.common.PermissionAction
import com.example.core.common.PickupStatus
import com.example.core.common.UserSession
import com.example.core.database.OrderWithDetails
import com.example.core.database.UserEntity
import com.example.core.designsystem.DbjCard
import com.example.core.designsystem.EmptyStateView
import com.example.core.designsystem.MonoFontFamily
import com.example.core.designsystem.StatusBlue
import com.example.core.designsystem.StatusGreen
import com.example.core.designsystem.StatusOrange
import com.example.core.designsystem.StatusPill
import com.example.core.designsystem.StatusRed

@Composable
fun DeliveryPickupScreen(
    session: UserSession,
    orders: List<OrderWithDetails>,
    users: List<UserEntity>,
    onAssignCourier: (orderId: String, courierId: String, courierName: String) -> Unit,
    onUpdateDeliveryStatus: (orderId: String, status: DeliveryStatus, notes: String) -> Unit,
    onUpdatePickupStatus: (orderId: String, status: PickupStatus) -> Unit,
    onOpenMaps: (String) -> Unit,
    onOpenWhatsApp: (phone: String, message: String) -> Unit,
    onOpenScheduleReminder: (OrderWithDetails) -> Unit,
    onOpenOrderDetail: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val canEdit = session.hasPermission(AppModule.DELIVERY, PermissionAction.EDIT)
    var assignTargetOrderId by remember { mutableStateOf<String?>(null) }

    val deliveryOrders = remember(orders) {
        orders.filter { it.order.orderType == OrderType.DELIVERY.name && it.delivery != null }
    }
    val pickupOrders = remember(orders) {
        orders.filter { it.order.orderType == OrderType.PICKUP.name && it.pickup != null }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Delivery (${deliveryOrders.size})") },
                icon = { Icon(Icons.Outlined.LocalShipping, null) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Pickup (${pickupOrders.size})") },
                icon = { Icon(Icons.Outlined.Storefront, null) }
            )
        }

        if (selectedTab == 0) {
            if (deliveryOrders.isEmpty()) {
                EmptyStateView(
                    title = "Belum Ada Pengiriman",
                    message = "Pesanan jenis Delivery akan muncul di sini untuk penugasan kurir dan pelacakan status.",
                    icon = Icons.Outlined.LocalShipping,
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(deliveryOrders, key = { it.order.id }) { ow ->
                        val d = ow.delivery ?: return@items
                        val st = runCatching { DeliveryStatus.valueOf(d.deliveryStatus) }.getOrDefault(DeliveryStatus.MENUNGGU_PENGIRIMAN)
                        val stColor = when (st) {
                            DeliveryStatus.TERKIRIM -> StatusGreen
                            DeliveryStatus.GAGAL_DIKIRIM -> StatusRed
                            DeliveryStatus.DALAM_PENGIRIMAN, DeliveryStatus.SIAP_DIKIRIM -> StatusOrange
                            else -> StatusBlue
                        }
                        DbjCard(onClick = { onOpenOrderDetail(ow.order.id) }) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(ow.order.orderNumber, fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold)
                                StatusPill(label = st.label, color = stColor)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text("${d.recipientName} • ${d.whatsapp}", style = MaterialTheme.typography.titleMedium)
                            Text("${d.address} ${d.subdistrict} ${d.district} ${d.city}", style = MaterialTheme.typography.bodySmall)
                            if (d.landmark.isNotBlank()) Text("Patokan: ${d.landmark}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Jadwal: ${Formatters.isoToDisplayDate(d.scheduledDate)} ${d.scheduledTime} • Ongkir: ${Formatters.formatRupiah(d.deliveryFee)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                "Kurir: ${d.courierName.ifBlank { "Belum ditugaskan" }}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )

                            Spacer(Modifier.height(10.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    OutlinedButton(
                                        onClick = { onOpenMaps("${d.address} ${d.district} ${d.city}") },
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Icon(Icons.Outlined.LocationOn, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Maps")
                                    }
                                }
                                item {
                                    OutlinedButton(
                                        onClick = {
                                            onOpenWhatsApp(
                                                d.whatsapp,
                                                "Halo ${d.recipientName}, pesanan Dapur Bumbu Jawa (${ow.order.orderNumber}) sedang dalam penanganan pengiriman."
                                            )
                                        },
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Icon(Icons.Outlined.Chat, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("WhatsApp")
                                    }
                                }
                                if (canEdit) {
                                    item {
                                        OutlinedButton(
                                            onClick = { assignTargetOrderId = ow.order.id },
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Icon(Icons.Outlined.PersonPin, null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Assign Kurir")
                                        }
                                    }
                                    if (st != DeliveryStatus.TERKIRIM) {
                                        item {
                                            Button(
                                                onClick = { onUpdateDeliveryStatus(ow.order.id, DeliveryStatus.TERKIRIM, "Diterima pelanggan") },
                                                modifier = Modifier.height(48.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = StatusGreen)
                                            ) { Text("Tandai Terkirim") }
                                        }
                                    }
                                }
                            }
                            if (canEdit) {
                                Spacer(Modifier.height(6.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(DeliveryStatus.entries) { ds ->
                                        FilterChip(
                                            selected = st == ds,
                                            onClick = { onUpdateDeliveryStatus(ow.order.id, ds, "") },
                                            label = { Text(ds.label) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (pickupOrders.isEmpty()) {
                EmptyStateView(
                    title = "Belum Ada Jadwal Pickup",
                    message = "Pesanan ambil di tempat (Pickup) akan muncul di sini.",
                    icon = Icons.Outlined.Storefront,
                    modifier = Modifier.weight(1f)
                )
            } else {
                val todayIso = remember { Formatters.todayIsoDate() }
                val nowTime = remember { Formatters.formatTime24(System.currentTimeMillis()) }
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(pickupOrders, key = { it.order.id }) { ow ->
                        val p = ow.pickup ?: return@items
                        val st = runCatching { PickupStatus.valueOf(p.pickupStatus) }.getOrDefault(PickupStatus.MENUNGGU_PRODUKSI)
                        val prodSt = runCatching { OrderStatus.valueOf(ow.order.orderStatus) }.getOrDefault(OrderStatus.BARU)
                        val paySt = runCatching { PaymentStatus.valueOf(ow.order.paymentStatus) }.getOrDefault(PaymentStatus.BELUM_DIBAYAR)
                        val isLate = st != PickupStatus.SUDAH_DIAMBIL &&
                            (p.scheduledDate < todayIso || (p.scheduledDate == todayIso && p.scheduledTime < nowTime))

                        DbjCard(onClick = { onOpenOrderDetail(ow.order.id) }) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(ow.order.orderNumber, fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (isLate) StatusPill("Terlambat Ambil", StatusRed)
                                    StatusPill(
                                        label = st.label,
                                        color = if (st == PickupStatus.SUDAH_DIAMBIL) StatusGreen else StatusOrange
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text("${p.pickupName} • ${p.whatsapp}", style = MaterialTheme.typography.titleMedium)
                            Text("Jadwal Ambil: ${Formatters.isoToDisplayDate(p.scheduledDate)} ${p.scheduledTime}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            Text("Produksi: ${prodSt.label} • Pembayaran: ${paySt.label}", style = MaterialTheme.typography.bodySmall)
                            Text(
                                "Menu: " + ow.items.joinToString { "${it.productNameSnapshot} (${it.quantity})" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { onOpenScheduleReminder(ow) },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Outlined.Chat, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("WA Pengingat")
                                }
                                if (canEdit && st != PickupStatus.SUDAH_DIAMBIL) {
                                    Button(
                                        onClick = { onUpdatePickupStatus(ow.order.id, PickupStatus.SUDAH_DIAMBIL) },
                                        modifier = Modifier.height(48.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = StatusGreen)
                                    ) { Text("Sudah Diambil") }
                                }
                            }
                            if (canEdit) {
                                Spacer(Modifier.height(6.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(PickupStatus.entries) { ps ->
                                        FilterChip(
                                            selected = st == ps,
                                            onClick = { onUpdatePickupStatus(ow.order.id, ps) },
                                            label = { Text(ps.label) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    assignTargetOrderId?.let { orderId ->
        val activeUsers = users.filter { it.isActive }
        AlertDialog(
            onDismissRequest = { assignTargetOrderId = null },
            title = { Text("Tugaskan Kurir") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    activeUsers.forEach { u ->
                        OutlinedButton(
                            onClick = {
                                onAssignCourier(orderId, u.id, u.name)
                                assignTargetOrderId = null
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("${u.name} (${u.username})")
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { assignTargetOrderId = null }) { Text("Tutup") } }
        )
    }
}
