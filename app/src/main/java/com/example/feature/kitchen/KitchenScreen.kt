package com.example.feature.kitchen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Kitchen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.common.AppModule
import com.example.core.common.Formatters
import com.example.core.common.OrderStatus
import com.example.core.common.OrderType
import com.example.core.common.PermissionAction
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

@Composable
fun KitchenScreen(
    session: UserSession,
    orders: List<OrderWithDetails>,
    onTransitionStatus: (orderId: String, newStatus: OrderStatus) -> Unit,
    onOpenOrderDetail: (String) -> Unit
) {
    val canEditKitchen = session.hasPermission(AppModule.KITCHEN, PermissionAction.EDIT)
    var filterTab by remember { mutableStateOf("AKTIF") }
    var dateFilter by remember { mutableStateOf("SEMUA") }

    val todayIso = remember { Formatters.todayIsoDate() }
    val tomorrowIso = remember { Formatters.tomorrowIsoDate() }
    val nowTime = remember { Formatters.formatTime24(System.currentTimeMillis()) }

    val kitchenOrders = remember(orders, filterTab, dateFilter, todayIso, tomorrowIso, nowTime) {
        orders.filter { ow ->
            val o = ow.order
            val status = runCatching { OrderStatus.valueOf(o.orderStatus) }.getOrDefault(OrderStatus.BARU)
            val isNotCanceled = status != OrderStatus.DIBATALKAN && status != OrderStatus.REFUND && status != OrderStatus.SELESAI && status != OrderStatus.DALAM_PENGIRIMAN
            val dateMatches = when (dateFilter) {
                "HARI_INI" -> o.scheduledDate == todayIso
                "BESOK" -> o.scheduledDate == tomorrowIso
                else -> true
            }
            val isOverdue = o.scheduledDate < todayIso || (o.scheduledDate == todayIso && o.scheduledTime < nowTime && status != OrderStatus.SIAP)
            val tabMatches = when (filterTab) {
                "BARU" -> status == OrderStatus.BARU || status == OrderStatus.DIKONFIRMASI || status == OrderStatus.MENUNGGU_PRODUKSI
                "PROSES" -> status == OrderStatus.SEDANG_DIPROSES
                "SIAP" -> status == OrderStatus.SIAP
                "PRIORITAS" -> o.isUrgent || isOverdue
                else -> isNotCanceled
            }
            dateMatches && tabMatches
        }.sortedWith(compareByDescending<OrderWithDetails> { it.order.isUrgent }.thenBy { it.order.scheduledDate }.thenBy { it.order.scheduledTime })
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val tabs = listOf(
                    "AKTIF" to "Semua Aktif",
                    "BARU" to "Antrean Baru",
                    "PROSES" to "Sedang Dimasak",
                    "SIAP" to "Siap",
                    "PRIORITAS" to "Mendesak / Terlambat"
                )
                items(tabs) { (key, label) ->
                    FilterChip(
                        selected = filterTab == key,
                        onClick = { filterTab = key },
                        label = { Text(label) }
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val dates = listOf("SEMUA" to "Semua Tanggal", "HARI_INI" to "Hari Ini", "BESOK" to "Besok")
                items(dates) { (key, label) ->
                    FilterChip(
                        selected = dateFilter == key,
                        onClick = { dateFilter = key },
                        label = { Text(label) }
                    )
                }
            }
        }

        if (kitchenOrders.isEmpty()) {
            EmptyStateView(
                title = "Antrean Dapur Kosong",
                message = "Pesanan yang perlu diproduksi dapur akan tampil otomatis di sini.",
                icon = Icons.Outlined.Kitchen,
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(kitchenOrders, key = { it.order.id }) { ow ->
                    val o = ow.order
                    val status = runCatching { OrderStatus.valueOf(o.orderStatus) }.getOrDefault(OrderStatus.BARU)
                    val type = runCatching { OrderType.valueOf(o.orderType) }.getOrDefault(OrderType.DELIVERY)
                    val isOverdue = o.scheduledDate < todayIso || (o.scheduledDate == todayIso && o.scheduledTime < nowTime && status != OrderStatus.SIAP)

                    DbjCard(
                        onClick = { onOpenOrderDetail(o.id) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(o.orderNumber, fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold)
                                Text(
                                    "${o.customerNameSnapshot} • ${type.label}",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                StatusPill(
                                    label = status.label,
                                    color = when (status) {
                                        OrderStatus.SIAP -> StatusGreen
                                        OrderStatus.SEDANG_DIPROSES -> StatusOrange
                                        else -> StatusBlue
                                    }
                                )
                                if (o.isUrgent || isOverdue) {
                                    StatusPill(
                                        label = if (isOverdue) "Terlambat" else "Mendesak",
                                        color = StatusRed
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Jadwal Kirim/Ambil: ${Formatters.isoToDisplayDate(o.scheduledDate)} jam ${o.scheduledTime}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                        // Production Items (Quantity & Notes only — no sensitive financial figures)
                        ow.items.forEach { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("• ${item.productNameSnapshot}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                Text("${item.quantity} ${item.unitSnapshot}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            if (item.notes.isNotBlank()) {
                                Text("   Cat. Item: ${item.notes}", style = MaterialTheme.typography.bodySmall, color = StatusOrange)
                            }
                        }

                        if (o.kitchenNotes.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Surface(color = StatusOrange.copy(alpha = 0.12f), shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    "Catatan Dapur: ${o.kitchenNotes}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StatusOrange,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }

                        if (canEditKitchen) {
                            Spacer(Modifier.height(10.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (status != OrderStatus.MENUNGGU_PRODUKSI && status != OrderStatus.SEDANG_DIPROSES && status != OrderStatus.SIAP) {
                                    OutlinedButton(
                                        onClick = { onTransitionStatus(o.id, OrderStatus.MENUNGGU_PRODUKSI) },
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) { Text("Antre Dapur", maxLines = 1) }
                                }
                                if (status != OrderStatus.SEDANG_DIPROSES && status != OrderStatus.SIAP) {
                                    Button(
                                        onClick = { onTransitionStatus(o.id, OrderStatus.SEDANG_DIPROSES) },
                                        modifier = Modifier.weight(1f).height(48.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = StatusOrange)
                                    ) { Text("Mulai Masak", maxLines = 1) }
                                }
                                if (status != OrderStatus.SIAP) {
                                    Button(
                                        onClick = { onTransitionStatus(o.id, OrderStatus.SIAP) },
                                        modifier = Modifier.weight(1f).height(48.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = StatusGreen)
                                    ) { Text("Tandai Siap", maxLines = 1) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
