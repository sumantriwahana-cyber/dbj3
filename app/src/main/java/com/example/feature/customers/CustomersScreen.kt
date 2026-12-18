package com.example.feature.customers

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.common.AppModule
import com.example.core.common.CustomerTier
import com.example.core.common.Formatters
import com.example.core.common.PermissionAction
import com.example.core.common.UserSession
import com.example.core.database.CustomerEntity
import com.example.core.database.OrderWithDetails
import com.example.core.designsystem.DbjCard
import com.example.core.designsystem.EmptyStateView
import com.example.core.designsystem.StatusBlue
import com.example.core.designsystem.StatusGreen
import com.example.core.designsystem.StatusOrange
import com.example.core.designsystem.StatusPill
import com.example.data.repository.CustomerWithStats

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomersScreen(
    session: UserSession,
    customerStats: List<CustomerWithStats>,
    orders: List<OrderWithDetails>,
    onSaveCustomer: (
        existingId: String?, name: String, wa: String, addr: String,
        subdistrict: String, district: String, city: String, postal: String,
        landmark: String, notes: String
    ) -> Unit,
    onOpenOrderDetail: (String) -> Unit,
    onOpenWhatsApp: (phone: String, msg: String) -> Unit,
    onExportCustomers: (type: String, headers: List<String>, rows: List<List<String>>) -> Unit
) {
    val canCreate = session.hasPermission(AppModule.CUSTOMERS, PermissionAction.CREATE)
    val canEdit = session.hasPermission(AppModule.CUSTOMERS, PermissionAction.EDIT)
    val canExport = session.hasPermission(AppModule.CUSTOMERS, PermissionAction.EXPORT)

    var query by remember { mutableStateOf("") }
    var tierFilter by remember { mutableStateOf<CustomerTier?>(null) }
    var editingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var showFormDialog by remember { mutableStateOf(false) }
    var detailCustomer by remember { mutableStateOf<CustomerWithStats?>(null) }

    val filtered = remember(customerStats, query, tierFilter) {
        customerStats.filter { cs ->
            (tierFilter == null || cs.tier == tierFilter) &&
                (query.isBlank() ||
                    cs.customer.name.contains(query, true) ||
                    cs.customer.whatsapp.contains(query, true) ||
                    cs.customer.address.contains(query, true))
        }
    }

    Scaffold(
        floatingActionButton = {
            if (canCreate) {
                FloatingActionButton(
                    onClick = { editingCustomer = null; showFormDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("customers_fab_add")
                ) {
                    Icon(Icons.Outlined.PersonAdd, "Tambah Pelanggan")
                }
            }
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Cari nama atau nomor WhatsApp...") },
                        leadingIcon = { Icon(Icons.Outlined.Search, null) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    if (canExport && customerStats.isNotEmpty()) {
                        OutlinedButton(
                            onClick = {
                                val headers = listOf("Nama", "WhatsApp", "Alamat", "Kota", "Total Order", "Total Nilai", "Tier")
                                val rows = filtered.map { cs ->
                                    listOf(
                                        cs.customer.name,
                                        cs.customer.whatsapp,
                                        cs.customer.address,
                                        cs.customer.city,
                                        cs.totalOrders.toString(),
                                        cs.totalSpent.toLong().toString(),
                                        cs.tier.label
                                    )
                                }
                                onExportCustomers("XLSX", headers, rows)
                            },
                            modifier = Modifier.height(54.dp)
                        ) {
                            Icon(Icons.Outlined.Download, "Export Excel Pelanggan")
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = tierFilter == null,
                            onClick = { tierFilter = null },
                            label = { Text("Semua (${customerStats.size})") }
                        )
                    }
                    items(CustomerTier.entries) { t ->
                        FilterChip(
                            selected = tierFilter == t,
                            onClick = { tierFilter = if (tierFilter == t) null else t },
                            label = { Text(t.label) }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                EmptyStateView(
                    title = "Belum Ada Data Pelanggan",
                    message = "Daftarkan pelanggan untuk melacak riwayat pesanan dan memudahkan komunikasi WhatsApp.",
                    icon = Icons.Outlined.Group,
                    actionLabel = if (canCreate) "Tambah Pelanggan" else null,
                    onAction = { editingCustomer = null; showFormDialog = true },
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.customer.id }) { cs ->
                        val c = cs.customer
                        val tierColor = when (cs.tier) {
                            CustomerTier.LOYAL -> StatusGreen
                            CustomerTier.AKTIF -> StatusBlue
                            CustomerTier.BARU -> StatusOrange
                        }
                        DbjCard(
                            onClick = { detailCustomer = cs },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(c.name, style = MaterialTheme.typography.titleMedium)
                                    Text("WA: ${c.whatsapp}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                }
                                StatusPill(label = cs.tier.label, color = tierColor)
                            }
                            if (c.address.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text("${c.address} ${c.district} ${c.city}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${cs.totalOrders} transaksi • ${Formatters.formatRupiah(cs.totalSpent)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Row {
                                    IconButton(onClick = {
                                        onOpenWhatsApp(c.whatsapp, "Halo ${c.name}, terima kasih telah menjadi pelanggan Dapur Bumbu Jawa.")
                                    }) {
                                        Icon(Icons.Outlined.Chat, "WhatsApp Pelanggan", tint = StatusGreen)
                                    }
                                    if (canEdit) {
                                        IconButton(onClick = { editingCustomer = c; showFormDialog = true }) {
                                            Icon(Icons.Outlined.Edit, "Edit Pelanggan")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFormDialog) {
        CustomerEditorDialog(
            existing = editingCustomer,
            onDismiss = { showFormDialog = false },
            onSave = { name, wa, addr, sub, dist, city, postal, landmark, notes ->
                onSaveCustomer(editingCustomer?.id, name, wa, addr, sub, dist, city, postal, landmark, notes)
                showFormDialog = false
            }
        )
    }

    detailCustomer?.let { cs ->
        val custOrders = remember(orders, cs.customer.id) {
            orders.filter { it.order.customerId == cs.customer.id }
        }
        ModalBottomSheet(onDismissRequest = { detailCustomer = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(cs.customer.name, style = MaterialTheme.typography.titleLarge)
                Text("WA: ${cs.customer.whatsapp} • Terdaftar: ${Formatters.formatDateDdMmYyyy(cs.customer.createdAt)}", style = MaterialTheme.typography.bodySmall)
                if (cs.customer.address.isNotBlank()) Text("Alamat: ${cs.customer.address}, ${cs.customer.subdistrict}, ${cs.customer.district}, ${cs.customer.city} ${cs.customer.postalCode}")
                if (cs.customer.landmark.isNotBlank()) Text("Patokan: ${cs.customer.landmark}")
                if (cs.customer.notes.isNotBlank()) Text("Catatan: ${cs.customer.notes}")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onOpenWhatsApp(cs.customer.whatsapp, "Halo ${cs.customer.name}, salam dari Dapur Bumbu Jawa.") },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Outlined.Chat, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Hubungi WhatsApp")
                    }
                    if (canEdit) {
                        OutlinedButton(
                            onClick = {
                                editingCustomer = cs.customer
                                detailCustomer = null
                                showFormDialog = true
                            },
                            modifier = Modifier.height(48.dp)
                        ) { Text("Edit Data") }
                    }
                }
                HorizontalDivider()
                Text("Riwayat Pesanan (${custOrders.size})", style = MaterialTheme.typography.titleMedium)
                if (custOrders.isEmpty()) {
                    Text("Belum ada pesanan dari pelanggan ini.", style = MaterialTheme.typography.bodySmall)
                } else {
                    custOrders.forEach { ow ->
                        DbjCard(
                            onClick = { detailCustomer = null; onOpenOrderDetail(ow.order.id) },
                            contentPadding = PaddingValues(12.dp)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(ow.order.orderNumber, fontWeight = FontWeight.Bold)
                                Text(Formatters.formatRupiah(ow.order.total), color = MaterialTheme.colorScheme.primary)
                            }
                            Text("${Formatters.isoToDisplayDate(ow.order.scheduledDate)} • ${ow.order.orderStatus}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun CustomerEditorDialog(
    existing: CustomerEntity?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var wa by remember { mutableStateOf(existing?.whatsapp ?: "") }
    var addr by remember { mutableStateOf(existing?.address ?: "") }
    var sub by remember { mutableStateOf(existing?.subdistrict ?: "") }
    var dist by remember { mutableStateOf(existing?.district ?: "") }
    var city by remember { mutableStateOf(existing?.city ?: "Gresik") }
    var postal by remember { mutableStateOf(existing?.postalCode ?: "") }
    var landmark by remember { mutableStateOf(existing?.landmark ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Tambah Pelanggan" else "Edit Pelanggan") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama Lengkap *") }, singleLine = true)
                OutlinedTextField(
                    value = wa,
                    onValueChange = { wa = it },
                    label = { Text("Nomor WhatsApp *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true
                )
                OutlinedTextField(value = addr, onValueChange = { addr = it }, label = { Text("Alamat Lengkap") })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = sub, onValueChange = { sub = it }, label = { Text("Kelurahan") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = dist, onValueChange = { dist = it }, label = { Text("Kecamatan") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("Kota") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = postal, onValueChange = { postal = it }, label = { Text("Kode Pos") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                OutlinedTextField(value = landmark, onValueChange = { landmark = it }, label = { Text("Patokan Lokasi") }, singleLine = true)
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Catatan Pelanggan") })
            }
        },
        confirmButton = {
            Button(onClick = { onSave(name, wa, addr, sub, dist, city, postal, landmark, notes) }) {
                Text("Simpan")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}
