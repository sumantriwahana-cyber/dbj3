package com.example.feature.menu

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.common.AppModule
import com.example.core.common.Formatters
import com.example.core.common.PermissionAction
import com.example.core.common.UserSession
import com.example.core.database.InventoryEntity
import com.example.core.database.MenuCategoryEntity
import com.example.core.database.ProductEntity
import com.example.core.database.ProductRecipeEntity
import com.example.core.designsystem.DbjCard
import com.example.core.designsystem.EmptyStateView
import com.example.core.designsystem.StatusBlue
import com.example.core.designsystem.StatusGreen
import com.example.core.designsystem.StatusOrange
import com.example.core.designsystem.StatusPill
import com.example.core.designsystem.StatusRed
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

@Composable
fun MenuScreen(
    session: UserSession,
    categories: List<MenuCategoryEntity>,
    products: List<ProductEntity>,
    inventory: List<InventoryEntity>,
    recipes: List<ProductRecipeEntity>,
    onSaveCategory: (id: String?, name: String, desc: String, active: Boolean) -> Unit,
    onSaveProduct: (
        existingId: String?, sku: String, name: String, categoryId: String, desc: String,
        imageUrl: String?, sellingPrice: Double, costPrice: Double, unit: String,
        isActive: Boolean, isAvailable: Boolean, isSeasonal: Boolean, isPackage: Boolean,
        isCustom: Boolean, prepMins: Int, trackStock: Boolean, stockQty: Double, notes: String
    ) -> Unit,
    onDuplicateProduct: (ProductEntity) -> Unit,
    onDeleteProduct: (String) -> Unit,
    onSaveRecipeItem: (productId: String, inventoryId: String, qty: Double) -> Unit,
    onDeleteRecipeItem: (String) -> Unit
) {
    val canCreate = session.hasPermission(AppModule.MENU, PermissionAction.CREATE)
    val canEdit = session.hasPermission(AppModule.MENU, PermissionAction.EDIT)
    val canDelete = session.hasPermission(AppModule.MENU, PermissionAction.DELETE)

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategoryId by remember { mutableStateOf<String?>(null) }
    var sortByPriceAsc by remember { mutableStateOf<Boolean?>(null) }

    var editingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var showProductDialog by remember { mutableStateOf(false) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var recipeTargetProduct by remember { mutableStateOf<ProductEntity?>(null) }

    val filtered = remember(products, searchQuery, selectedCategoryId, sortByPriceAsc) {
        val base = products.filter { p ->
            (selectedCategoryId == null || p.categoryId == selectedCategoryId) &&
                (searchQuery.isBlank() || p.name.contains(searchQuery, true) || p.sku.contains(searchQuery, true))
        }
        when (sortByPriceAsc) {
            true -> base.sortedBy { it.sellingPrice }
            false -> base.sortedByDescending { it.sellingPrice }
            null -> base
        }
    }

    Scaffold(
        floatingActionButton = {
            if (canCreate) {
                FloatingActionButton(
                    onClick = { editingProduct = null; showProductDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("menu_fab_add")
                ) {
                    Icon(Icons.Outlined.Add, "Tambah Menu")
                }
            }
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Cari menu atau SKU...") },
                        leadingIcon = { Icon(Icons.Outlined.Search, null) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    if (canCreate || canEdit) {
                        OutlinedButton(
                            onClick = { showCategoryDialog = true },
                            modifier = Modifier.height(54.dp)
                        ) {
                            Icon(Icons.Outlined.Category, "Kategori")
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedCategoryId == null,
                            onClick = { selectedCategoryId = null },
                            label = { Text("Semua (${products.size})") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = sortByPriceAsc != null,
                            onClick = {
                                sortByPriceAsc = when (sortByPriceAsc) {
                                    null -> true
                                    true -> false
                                    false -> null
                                }
                            },
                            label = {
                                Text(
                                    when (sortByPriceAsc) {
                                        true -> "Harga ↑"
                                        false -> "Harga ↓"
                                        null -> "Urutkan"
                                    }
                                )
                            }
                        )
                    }
                    items(categories, key = { it.id }) { cat ->
                        FilterChip(
                            selected = selectedCategoryId == cat.id,
                            onClick = { selectedCategoryId = if (selectedCategoryId == cat.id) null else cat.id },
                            label = { Text(cat.name) }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                EmptyStateView(
                    title = "Belum Ada Daftar Menu",
                    message = "Tambahkan menu makanan, minuman, nasi box, atau paket catering sesuai katalog usaha Anda.",
                    icon = Icons.Outlined.RestaurantMenu,
                    actionLabel = if (canCreate) "Tambah Menu Pertama" else null,
                    onAction = { editingProduct = null; showProductDialog = true },
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { product ->
                        val catName = categories.find { it.id == product.categoryId }?.name ?: "-"
                        val bomCount = recipes.count { it.productId == product.id }
                        DbjCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (!product.imageUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = if (product.imageUrl.startsWith("/")) File(product.imageUrl) else product.imageUrl,
                                        contentDescription = product.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(12.dp))
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Outlined.RestaurantMenu, null, tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(product.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f, false))
                                        StatusPill(
                                            label = if (product.isActive && product.isAvailable) "Tersedia" else "Nonaktif/Habis",
                                            color = if (product.isActive && product.isAvailable) StatusGreen else StatusRed
                                        )
                                    }
                                    Text(
                                        "$catName • SKU: ${product.sku} • ${product.estimatedPrepMinutes} mnt",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        "Jual: ${Formatters.formatRupiah(product.sellingPrice)} / ${product.unit}" +
                                            if (product.costPrice > 0) " • Modal: ${Formatters.formatRupiah(product.costPrice)}" else "",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (product.isSeasonal || product.isPackage || product.isCustom || bomCount > 0) {
                                        Spacer(Modifier.height(4.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            if (product.isSeasonal) StatusPill("Musiman", StatusOrange)
                                            if (product.isPackage) StatusPill("Paket", StatusBlue)
                                            if (product.isCustom) StatusPill("Custom", StatusBlue)
                                            if (bomCount > 0) StatusPill("BOM: $bomCount bahan", StatusGreen)
                                        }
                                    }
                                }
                            }
                            if (canEdit || canCreate || canDelete) {
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                    if (canEdit) {
                                        IconButton(onClick = { recipeTargetProduct = product }) {
                                            Icon(Icons.Outlined.Science, "Resep BOM")
                                        }
                                        IconButton(onClick = { editingProduct = product; showProductDialog = true }) {
                                            Icon(Icons.Outlined.Edit, "Edit Menu")
                                        }
                                    }
                                    if (canCreate) {
                                        IconButton(onClick = { onDuplicateProduct(product) }) {
                                            Icon(Icons.Outlined.ContentCopy, "Duplikasi Menu")
                                        }
                                    }
                                    if (canDelete) {
                                        IconButton(onClick = { onDeleteProduct(product.id) }) {
                                            Icon(Icons.Outlined.DeleteOutline, "Hapus Menu", tint = StatusRed)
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

    if (showProductDialog) {
        ProductEditorDialog(
            existing = editingProduct,
            categories = categories,
            onDismiss = { showProductDialog = false },
            onSave = { sku, name, catId, desc, img, sell, cost, unit, active, avail, seasonal, pkg, custom, mins, track, stock, notes ->
                onSaveProduct(
                    editingProduct?.id, sku, name, catId, desc, img, sell, cost, unit,
                    active, avail, seasonal, pkg, custom, mins, track, stock, notes
                )
                showProductDialog = false
            }
        )
    }

    if (showCategoryDialog) {
        var catName by remember { mutableStateOf("") }
        var catDesc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCategoryDialog = false },
            title = { Text("Tambah Kategori Menu") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = catName, onValueChange = { catName = it }, label = { Text("Nama Kategori") }, singleLine = true)
                    OutlinedTextField(value = catDesc, onValueChange = { catDesc = it }, label = { Text("Deskripsi") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveCategory(null, catName, catDesc, true)
                    showCategoryDialog = false
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showCategoryDialog = false }) { Text("Batal") } }
        )
    }

    recipeTargetProduct?.let { prod ->
        RecipeBomDialog(
            product = prod,
            inventory = inventory,
            recipes = recipes.filter { it.productId == prod.id },
            onAddRecipe = { invId, qty -> onSaveRecipeItem(prod.id, invId, qty) },
            onDeleteRecipe = onDeleteRecipeItem,
            onDismiss = { recipeTargetProduct = null }
        )
    }
}

@Composable
private fun ProductEditorDialog(
    existing: ProductEntity?,
    categories: List<MenuCategoryEntity>,
    onDismiss: () -> Unit,
    onSave: (
        sku: String, name: String, categoryId: String, desc: String, img: String?,
        sell: Double, cost: Double, unit: String, active: Boolean, avail: Boolean,
        seasonal: Boolean, pkg: Boolean, custom: Boolean, mins: Int,
        track: Boolean, stock: Double, notes: String
    ) -> Unit
) {
    val context = LocalContext.current
    var sku by remember { mutableStateOf(existing?.sku ?: "") }
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var selectedCatId by remember { mutableStateOf(existing?.categoryId ?: categories.firstOrNull()?.id.orEmpty()) }
    var desc by remember { mutableStateOf(existing?.description ?: "") }
    var imagePath by remember { mutableStateOf(existing?.imageUrl) }
    var sellPrice by remember { mutableStateOf(existing?.sellingPrice?.toLong()?.toString() ?: "") }
    var costPrice by remember { mutableStateOf(existing?.costPrice?.toLong()?.toString() ?: "") }
    var unit by remember { mutableStateOf(existing?.unit ?: "Porsi") }
    var prepMins by remember { mutableStateOf(existing?.estimatedPrepMinutes?.toString() ?: "30") }
    var isActive by remember { mutableStateOf(existing?.isActive ?: true) }
    var isAvailable by remember { mutableStateOf(existing?.isAvailable ?: true) }
    var isSeasonal by remember { mutableStateOf(existing?.isSeasonal ?: false) }
    var isPackage by remember { mutableStateOf(existing?.isPackage ?: false) }
    var isCustom by remember { mutableStateOf(existing?.isCustom ?: false) }
    var trackStock by remember { mutableStateOf(existing?.stockTrackingEnabled ?: false) }
    var stockQty by remember { mutableStateOf(existing?.stockQty?.toString() ?: "0") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var catExpanded by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            val destDir = File(context.filesDir, "media").apply { mkdirs() }
            val destFile = File(destDir, "menu_${UUID.randomUUID()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output -> input.copyTo(output) }
            }
            imagePath = destFile.absolutePath
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Tambah Menu Baru" else "Edit Menu") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Outlined.Image, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (imagePath == null) "Pilih Foto Menu (Photo Picker)" else "Ganti Foto Menu")
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama Menu *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("menu_name_input"))
                OutlinedTextField(value = sku, onValueChange = { sku = it }, label = { Text("SKU / Kode Menu") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                Box {
                    val catName = categories.find { it.id == selectedCatId }?.name ?: "Pilih Kategori"
                    OutlinedButton(onClick = { catExpanded = true }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        Text("Kategori: $catName")
                    }
                    DropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                        categories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat.name) },
                                onClick = { selectedCatId = cat.id; catExpanded = false }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = sellPrice,
                        onValueChange = { sellPrice = it.filter { c -> c.isDigit() } },
                        label = { Text("Harga Jual (Rp) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("menu_price_input")
                    )
                    OutlinedTextField(
                        value = costPrice,
                        onValueChange = { costPrice = it.filter { c -> c.isDigit() } },
                        label = { Text("Harga Modal (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Satuan") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(
                        value = prepMins,
                        onValueChange = { prepMins = it.filter { c -> c.isDigit() } },
                        label = { Text("Est. Masak (mnt)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Deskripsi") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Catatan") }, modifier = Modifier.fillMaxWidth())

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Aktif di Katalog")
                    Switch(checked = isActive, onCheckedChange = { isActive = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Tersedia Hari Ini")
                    Switch(checked = isAvailable, onCheckedChange = { isAvailable = it })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isSeasonal, onCheckedChange = { isSeasonal = it })
                    Text("Musiman", style = MaterialTheme.typography.bodySmall)
                    Checkbox(checked = isPackage, onCheckedChange = { isPackage = it })
                    Text("Paket", style = MaterialTheme.typography.bodySmall)
                    Checkbox(checked = isCustom, onCheckedChange = { isCustom = it })
                    Text("Custom", style = MaterialTheme.typography.bodySmall)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Lacak Stok Porsi")
                    Switch(checked = trackStock, onCheckedChange = { trackStock = it })
                }
                if (trackStock) {
                    OutlinedTextField(
                        value = stockQty,
                        onValueChange = { stockQty = it },
                        label = { Text("Jumlah Stok Menu") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        sku, name, selectedCatId, desc, imagePath,
                        sellPrice.toDoubleOrNull() ?: 0.0,
                        costPrice.toDoubleOrNull() ?: 0.0,
                        unit, isActive, isAvailable, isSeasonal, isPackage, isCustom,
                        prepMins.toIntOrNull() ?: 30,
                        trackStock, stockQty.toDoubleOrNull() ?: 0.0, notes
                    )
                },
                modifier = Modifier.testTag("menu_save_btn")
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
private fun RecipeBomDialog(
    product: ProductEntity,
    inventory: List<InventoryEntity>,
    recipes: List<ProductRecipeEntity>,
    onAddRecipe: (inventoryId: String, qty: Double) -> Unit,
    onDeleteRecipe: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedInv by remember { mutableStateOf(inventory.firstOrNull()) }
    var qtyText by remember { mutableStateOf("1") }
    var invExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Resep / BOM: ${product.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Kaitkan bahan baku dari Inventory untuk perhitungan kebutuhan produksi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                recipes.forEach { r ->
                    val invName = inventory.find { it.id == r.inventoryId }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${invName?.ingredientName ?: r.inventoryId}: ${r.quantityPerUnit} ${invName?.unit.orEmpty()}")
                        IconButton(onClick = { onDeleteRecipe(r.id) }) {
                            Icon(Icons.Outlined.DeleteOutline, "Hapus Bahan", tint = StatusRed)
                        }
                    }
                }
                if (inventory.isEmpty()) {
                    Text("Belum ada bahan baku di modul Inventory.", color = StatusOrange, style = MaterialTheme.typography.bodySmall)
                } else {
                    Box {
                        OutlinedButton(onClick = { invExpanded = true }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                            Text(selectedInv?.let { "${it.ingredientName} (${it.unit})" } ?: "Pilih Bahan")
                        }
                        DropdownMenu(expanded = invExpanded, onDismissRequest = { invExpanded = false }) {
                            inventory.forEach { inv ->
                                DropdownMenuItem(
                                    text = { Text("${inv.ingredientName} (${inv.unit})") },
                                    onClick = { selectedInv = inv; invExpanded = false }
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = qtyText,
                            onValueChange = { qtyText = it },
                            label = { Text("Takaran per ${product.unit}") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        Button(
                            onClick = {
                                val inv = selectedInv ?: return@Button
                                val q = qtyText.toDoubleOrNull() ?: return@Button
                                onAddRecipe(inv.id, q)
                            },
                            modifier = Modifier.height(48.dp)
                        ) { Text("Tambah") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup") } }
    )
}
