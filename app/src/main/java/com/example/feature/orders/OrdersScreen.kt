package com.example.feature.orders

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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.common.AppModule
import com.example.core.common.Formatters
import com.example.core.common.OrderStatus
import com.example.core.common.OrderType
import com.example.core.common.PaymentStatus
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
fun OrdersScreen(
    session: UserSession,
    orders: List<OrderWithDetails>,
    onOpenOrderDetail: (String) -> Unit,
    onCreateNewOrder: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<OrderStatus?>(null) }
    var typeFilter by remember { mutableStateOf<OrderType?>(null) }

    val filtered = remember(orders, query, statusFilter, typeFilter) {
        orders.filter { ow ->
            val o = ow.order
            (statusFilter == null || o.orderStatus == statusFilter?.name) &&
                (typeFilter == null || o.orderType == typeFilter?.name) &&
                (query.isBlank() ||
                    o.orderNumber.contains(query, true) ||
                    o.customerNameSnapshot.contains(query, true) ||
                    o.customerWhatsappSnapshot.contains(query, true))
        }
    }

    Scaffold(
        floatingActionButton = {
            if (session.hasPermission(AppModule.ORDERS, PermissionAction.CREATE)) {
                FloatingActionButton(
                    onClick = onCreateNewOrder,
                    containerColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("orders_fab_new")
                ) {
                    Icon(Icons.Outlined.Add, "Buat Pesanan Baru")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Cari nomor order, pelanggan, atau WA...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("orders_search_input")
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = typeFilter == null && statusFilter == null,
                            onClick = { typeFilter = null; statusFilter = null },
                            label = { Text("Semua (${orders.size})") }
                        )
                    }
                    items(OrderType.entries) { t ->
                        FilterChip(
                            selected = typeFilter == t,
                            onClick = { typeFilter = if (typeFilter == t) null else t },
                            label = { Text(t.label) }
                        )
                    }
                    items(OrderStatus.entries) { st ->
                        FilterChip(
                            selected = statusFilter == st,
                            onClick = { statusFilter = if (statusFilter == st) null else st },
                            label = { Text(st.label) }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                EmptyStateView(
                    title = "Belum Ada Pesanan",
                    message = "Pesanan yang masuk dari POS Kasir akan tampil di sini.",
                    icon = Icons.Outlined.ReceiptLong,
                    actionLabel = if (session.hasPermission(AppModule.ORDERS, PermissionAction.CREATE)) "Buka POS Kasir" else null,
                    onAction = onCreateNewOrder,
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.order.id }) { ow ->
                        OrderSummaryCard(ow = ow, onClick = { onOpenOrderDetail(ow.order.id) })
                    }
                }
            }
        }
    }
}

@Composable
fun OrderSummaryCard(ow: OrderWithDetails, onClick: () -> Unit) {
    val o = ow.order
    val status = runCatching { OrderStatus.valueOf(o.orderStatus) }.getOrDefault(OrderStatus.BARU)
    val payStatus = runCatching { PaymentStatus.valueOf(o.paymentStatus) }.getOrDefault(PaymentStatus.BELUM_DIBAYAR)
    val orderType = runCatching { OrderType.valueOf(o.orderType) }.getOrDefault(OrderType.DELIVERY)

    val statusColor = when (status) {
        OrderStatus.SELESAI -> StatusGreen
        OrderStatus.DIBATALKAN, OrderStatus.REFUND -> StatusRed
        OrderStatus.BARU, OrderStatus.DIKONFIRMASI -> StatusBlue
        else -> StatusOrange
    }
    val payColor = when (payStatus) {
        PaymentStatus.LUNAS -> StatusGreen
        PaymentStatus.BELUM_DIBAYAR, PaymentStatus.REFUND_PENUH -> StatusRed
        else -> StatusOrange
    }

    DbjCard(onClick = onClick, modifier = Modifier.fillMaxWidth().testTag("order_card_${o.id}")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = o.orderNumber,
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            StatusPill(label = status.label, color = statusColor)
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = o.customerNameSnapshot,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = Formatters.formatRupiah(o.total),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "${orderType.label} • Jadwal: ${Formatters.isoToDisplayDate(o.scheduledDate)} ${o.scheduledTime} • ${ow.items.sumOf { it.quantity }} item",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusPill(label = payStatus.label, color = payColor)
            if (o.remainingAmount > 0.0) {
                Text(
                    text = "Sisa: ${Formatters.formatRupiah(o.remainingAmount)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = StatusRed
                )
            }
        }
    }
}
