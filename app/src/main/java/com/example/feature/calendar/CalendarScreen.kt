package com.example.feature.calendar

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
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import com.example.core.database.BusinessSettingsEntity
import com.example.core.database.OrderWithDetails
import com.example.core.designsystem.DbjCard
import com.example.core.designsystem.EmptyStateView
import com.example.core.designsystem.MonoFontFamily
import com.example.core.designsystem.StatusBlue
import com.example.core.designsystem.StatusGreen
import com.example.core.designsystem.StatusOrange
import com.example.core.designsystem.StatusPill
import com.example.core.designsystem.StatusRed
import java.util.Calendar

enum class CalendarViewMode(val label: String) {
    HARIAN("Harian"),
    MINGGUAN("Mingguan"),
    BULANAN("Bulanan")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    session: UserSession,
    settings: BusinessSettingsEntity,
    orders: List<OrderWithDetails>,
    onRescheduleOrder: (orderId: String, newDate: String, newTime: String) -> Unit,
    onOpenOrderDetail: (String) -> Unit
) {
    val canEditSchedule = session.hasPermission(AppModule.CALENDAR, PermissionAction.EDIT)
    var viewMode by remember { mutableStateOf(CalendarViewMode.HARIAN) }
    var anchorIsoDate by remember { mutableStateOf(Formatters.todayIsoDate()) }
    var typeFilter by remember { mutableStateOf<OrderType?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var rescheduleTarget by remember { mutableStateOf<OrderWithDetails?>(null) }

    val visibleDatePrefixSet = remember(anchorIsoDate, viewMode) {
        when (viewMode) {
            CalendarViewMode.HARIAN -> setOf(anchorIsoDate)
            CalendarViewMode.MINGGUAN -> {
                val start = Formatters.startOfDayMillis(anchorIsoDate)
                val cal = Calendar.getInstance(Formatters.jakartaTimeZone).apply { timeInMillis = start }
                (0..6).map {
                    val iso = Formatters.formatIsoDate(cal.timeInMillis)
                    cal.add(Calendar.DAY_OF_YEAR, 1)
                    iso
                }.toSet()
            }
            CalendarViewMode.BULANAN -> emptySet()
        }
    }

    val scheduledOrders = remember(orders, anchorIsoDate, viewMode, typeFilter, visibleDatePrefixSet) {
        orders.filter { ow ->
            val o = ow.order
            val dateMatch = when (viewMode) {
                CalendarViewMode.HARIAN, CalendarViewMode.MINGGUAN -> o.scheduledDate in visibleDatePrefixSet
                CalendarViewMode.BULANAN -> o.scheduledDate.take(7) == anchorIsoDate.take(7)
            }
            val typeMatch = typeFilter == null || o.orderType == typeFilter?.name
            dateMatch && typeMatch
        }.sortedWith(compareBy<OrderWithDetails> { it.order.scheduledDate }.thenBy { it.order.scheduledTime })
    }

    val todayIso = remember { Formatters.todayIsoDate() }
    val nowTime = remember { Formatters.formatTime24(System.currentTimeMillis()) }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Outlined.CalendarMonth, null)
                    Text("  ${Formatters.isoToDisplayDate(anchorIsoDate)}")
                }
                Text(
                    "Jam Op: ${settings.operatingHours}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(CalendarViewMode.entries) { m ->
                    FilterChip(selected = viewMode == m, onClick = { viewMode = m }, label = { Text(m.label) })
                }
                items(OrderType.entries) { t ->
                    FilterChip(
                        selected = typeFilter == t,
                        onClick = { typeFilter = if (typeFilter == t) null else t },
                        label = { Text(t.label) }
                    )
                }
            }
        }

        // Capacity Banner
        val hourBuckets = scheduledOrders
            .filter { it.order.orderStatus != OrderStatus.DIBATALKAN.name }
            .groupBy { "${it.order.scheduledDate} ${it.order.scheduledTime.take(2)}:00" }
        val conflictSlots = hourBuckets.filter { it.value.size >= settings.maxHourlyOrders }

        if (conflictSlots.isNotEmpty()) {
            DbjCard(
                modifier = Modifier.padding(horizontal = 16.dp),
                containerColor = StatusRed.copy(alpha = 0.08f)
            ) {
                Text(
                    "Peringatan Kapasitas: ${conflictSlots.size} slot waktu melebihi batas ${settings.maxHourlyOrders} pesanan/jam.",
                    style = MaterialTheme.typography.bodySmall,
                    color = StatusRed,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.height(8.dp))
        }

        if (scheduledOrders.isEmpty()) {
            EmptyStateView(
                title = "Tidak Ada Jadwal Pesanan",
                message = "Tidak ada pesanan terjadwal pada periode ${viewMode.label.lowercase()} ini.",
                icon = Icons.Outlined.CalendarMonth,
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(scheduledOrders, key = { it.order.id }) { ow ->
                    val o = ow.order
                    val st = runCatching { OrderStatus.valueOf(o.orderStatus) }.getOrDefault(OrderStatus.BARU)
                    val slotCount = hourBuckets["${o.scheduledDate} ${o.scheduledTime.take(2)}:00"]?.size ?: 1
                    val isLate = !st.isTerminal && (o.scheduledDate < todayIso || (o.scheduledDate == todayIso && o.scheduledTime < nowTime))

                    DbjCard(onClick = { onOpenOrderDetail(o.id) }) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${Formatters.isoToDisplayDate(o.scheduledDate)} • ${o.scheduledTime}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (slotCount >= settings.maxHourlyOrders) {
                                    StatusPill("Bentrok ($slotCount)", StatusRed)
                                } else if (slotCount >= 2) {
                                    StatusPill("Padat ($slotCount)", StatusOrange)
                                }
                                if (isLate) StatusPill("Terlambat", StatusRed)
                                StatusPill(st.label, if (st == OrderStatus.SELESAI) StatusGreen else StatusBlue)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${o.orderNumber} • ${o.customerNameSnapshot}", fontFamily = MonoFontFamily, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text("${o.orderType} • ${ow.items.sumOf { it.quantity }} item", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (canEditSchedule) {
                                IconButton(onClick = { rescheduleTarget = ow }) {
                                    Icon(Icons.Outlined.EditCalendar, "Ubah Jadwal")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val state = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { anchorIsoDate = Formatters.formatIsoDate(it) }
                    showDatePicker = false
                }) { Text("Pilih") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Batal") } }
        ) { DatePicker(state = state) }
    }

    rescheduleTarget?.let { ow ->
        var newDate by remember { mutableStateOf(ow.order.scheduledDate) }
        var newTime by remember { mutableStateOf(ow.order.scheduledTime) }
        AlertDialog(
            onDismissRequest = { rescheduleTarget = null },
            title = { Text("Ubah Jadwal ${ow.order.orderNumber}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = newDate, onValueChange = { newDate = it }, label = { Text("Tanggal (YYYY-MM-DD)") }, singleLine = true)
                    OutlinedTextField(value = newTime, onValueChange = { newTime = it }, label = { Text("Jam (HH:mm)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onRescheduleOrder(ow.order.id, newDate, newTime)
                    rescheduleTarget = null
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { rescheduleTarget = null }) { Text("Batal") } }
        )
    }
}
