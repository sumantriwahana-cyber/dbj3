package com.example.feature.inventory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.common.AppModule
import com.example.core.common.Formatters
import com.example.core.common.PermissionAction
import com.example.core.common.UserSession
import com.example.core.database.BusinessSettingsEntity
import com.example.core.database.InventoryEntity
import com.example.core.database.StockMovementEntity
import com.example.core.designsystem.DbjCard
import com.example.core.designsystem.EmptyStateView
import com.example.core.designsystem.StatusGreen
import com.example.core.designsystem.StatusOrange
import com.example.core.designsystem.StatusPill
import com.example.core.designsystem.StatusRed

@Composable
fun InventoryScreen(
    session: UserSession,
    settings: BusinessSettingsEntity,
    inventory: List<InventoryEntity>,
    movements: List<StockMovementEntity>,
    onToggleModule: (enabled: Boolean, autoDeduct: Boolean) -> Unit,
    onSaveInventory: (
        existingId: String?, name: String, category: String, qty: Double,
        unit: String, minStock: Double, costPrice: Double, supplier: String, expDate: String
    ) -> Unit,
    onRecordMovement: (inventoryId: String, type: String, qty: Double, notes: String) -> Unit,
    onExportInventory: (headers: List<String>, rows: List<List<String>>) -> Unit
) {
    val canCreate = session.hasPermission(AppModule.INVENTORY, PermissionAction.CREATE)
    val canEdit = session.hasPermission(AppModule.INVENTORY, PermissionAction.EDIT)
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<InventoryEntity?>(null) }
    var movementTarget by remember { mutableStateOf<InventoryEntity?>(null) }

    val lowStockItems = remember(inventory) { inventory.filter { it.quantity <= it.minimumStock } }

    Scaffold(
        floatingActionButton = {
            if (settings.inventoryModuleEnabled && canCreate) {
                FloatingActionButton(
                    onClick = { editingItem = null; showAddDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary
                ) {
                    Icon(Icons.Outlined.Add, "Tambah Bahan")
                }
            }
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            if (session.isOwner || session.hasPermission(AppModule.SETTINGS, PermissionAction.EDIT)) {
                DbjCard(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp), contentPadding = PaddingValues(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Aktifkan Modul Inventory", style = MaterialTheme.typography.titleSmall)
                        Switch(
                            checked = settings.inventoryModuleEnabled,
                            onCheckedChange = { onToggleModule(it, settings.autoDeductStockOnProduction) }
                        )
                    }
                    if (settings.inventoryModuleEnabled) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Kurangi Stok Otomatis via BOM Resep", style = MaterialTheme.typography.bodySmall)
                            Switch(
                                checked = settings.autoDeductStockOnProduction,
                                onCheckedChange = { onToggleModule(settings.inventoryModuleEnabled, it) }
                            )
                        }
                    }
                }
            }

            if (!settings.inventoryModuleEnabled) {
                EmptyStateView(
                    title = "Modul Inventory Dinonaktifkan",
                    message = "Aktifkan modul Inventory di atas untuk melacak stok bahan baku, pembelian, dan stock opname.",
                    icon = Icons.Outlined.Inventory2,
                    modifier = Modifier.weight(1f)
                )
                return@Scaffold
            }

            if (lowStockItems.isNotEmpty()) {
                DbjCard(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    containerColor = StatusRed.copy(alpha = 0.08f),
                    contentPadding = PaddingValues(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.WarningAmber, null, tint = StatusRed)
                        Text(
                            "Peringatan Stok Menipis: ${lowStockItems.joinToString { "${it.ingredientName} (${Formatters.formatNumber(it.quantity)} ${it.unit})" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusRed
                        )
                    }
                }
            }

            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Stok Bahan (${inventory.size})") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Mutasi Stok (${movements.size})") })
            }

            if (selectedTab == 0) {
                if (inventory.isEmpty()) {
                    EmptyStateView(
                        title = "Belum Ada Bahan Baku",
                        message = "Tambahkan bahan baku (ayam, bumbu, beras, kemasan, dll) beserta batas minimum stok.",
                        icon = Icons.Outlined.Inventory2,
                        actionLabel = if (canCreate) "Tambah Bahan" else null,
                        onAction = { editingItem = null; showAddDialog = true },
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        OutlinedButton(
                            onClick = {
                                val headers = listOf("Bahan", "Kategori", "Stok", "Min Stok", "Satuan", "Harga Modal", "Supplier", "Expired")
                                val rows = inventory.map {
                                    listOf(it.ingredientName, it.category, it.quantity.toString(), it.minimumStock.toString(), it.unit, it.costPrice.toLong().toString(), it.supplier, it.expirationDate)
                                }
                                onExportInventory(headers, rows)
                            },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Outlined.Download, null)
                            Spacer(Modifier.width(4.dp))
                            Text("Export Laporan Stok")
                        }
                    }
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(inventory, key = { it.id }) { item ->
                            val isLow = item.quantity <= item.minimumStock
                            DbjCard(
                                onClick = { if (canEdit) { editingItem = item; showAddDialog = true } }
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.ingredientName, style = MaterialTheme.typography.titleMedium)
                                        Text("${item.category} • Supplier: ${item.supplier.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    StatusPill(
                                        label = "${Formatters.formatNumber(item.quantity)} ${item.unit}",
                                        color = if (isLow) StatusRed else StatusGreen
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "Min: ${Formatters.formatNumber(item.minimumStock)} ${item.unit} • Modal: ${Formatters.formatRupiah(item.costPrice)}" +
                                            if (item.expirationDate.isNotBlank()) " • Exp: ${item.expirationDate}" else "",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    if (canEdit) {
                                        OutlinedButton(
                                            onClick = { movementTarget = item },
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Icon(Icons.Outlined.SwapVert, null)
                                            Spacer(Modifier.width(4.dp))
                                            Text("Mutasi")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(movements, key = { it.id }) { mv ->
                        val invName = inventory.find { it.id == mv.inventoryId }?.ingredientName ?: mv.inventoryId
                        DbjCard(contentPadding = PaddingValues(12.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("$invName (${mv.movementType})", fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = (if (mv.quantity >= 0) "+" else "") + Formatters.formatNumber(mv.quantity),
                                    color = if (mv.quantity >= 0) StatusGreen else StatusRed,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                "${Formatters.formatDateTime(mv.createdAt)} • ${mv.createdBy} ${if (mv.notes.isNotBlank()) "• ${mv.notes}" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf(editingItem?.ingredientName ?: "") }
        var category by remember { mutableStateOf(editingItem?.category ?: "Bahan Pokok") }
        var qty by remember { mutableStateOf(editingItem?.quantity?.toString() ?: "0") }
        var unit by remember { mutableStateOf(editingItem?.unit ?: "kg") }
        var minStock by remember { mutableStateOf(editingItem?.minimumStock?.toString() ?: "2") }
        var cost by remember { mutableStateOf(editingItem?.costPrice?.toLong()?.toString() ?: "0") }
        var supplier by remember { mutableStateOf(editingItem?.supplier ?: "") }
        var exp by remember { mutableStateOf(editingItem?.expirationDate ?: "") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(if (editingItem == null) "Tambah Bahan Baku" else "Edit Bahan Baku") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama Bahan *") }, singleLine = true)
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Kategori") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = qty, onValueChange = { qty = it }, label = { Text("Stok Awal") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Satuan") }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = minStock, onValueChange = { minStock = it }, label = { Text("Minimum Stok") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = cost, onValueChange = { cost = it.filter { c -> c.isDigit() } }, label = { Text("Harga Modal") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                    }
                    OutlinedTextField(value = supplier, onValueChange = { supplier = it }, label = { Text("Supplier") }, singleLine = true)
                    OutlinedTextField(value = exp, onValueChange = { exp = it }, label = { Text("Tanggal Kadaluarsa (opsional)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveInventory(
                        editingItem?.id, name, category,
                        qty.toDoubleOrNull() ?: 0.0, unit,
                        minStock.toDoubleOrNull() ?: 0.0,
                        cost.toDoubleOrNull() ?: 0.0, supplier, exp
                    )
                    showAddDialog = false
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Batal") } }
        )
    }

    movementTarget?.let { item ->
        var mvType by remember { mutableStateOf("IN") }
        var qtyText by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { movementTarget = null },
            title = { Text("Mutasi Stok: ${item.ingredientName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Stok saat ini: ${Formatters.formatNumber(item.quantity)} ${item.unit}", fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("IN" to "Masuk", "OUT" to "Keluar", "OPNAME" to "Opname").forEach { (k, l) ->
                            FilterChip(selected = mvType == k, onClick = { mvType = k }, label = { Text(l) })
                        }
                    }
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it },
                        label = { Text(if (mvType == "OPNAME") "Stok Fisik Aktual (${item.unit})" else "Jumlah (${item.unit})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Catatan / Referensi Pembelian") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    val q = qtyText.toDoubleOrNull() ?: 0.0
                    onRecordMovement(item.id, mvType, q, notes)
                    movementTarget = null
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { movementTarget = null }) { Text("Batal") } }
        )
    }
}
