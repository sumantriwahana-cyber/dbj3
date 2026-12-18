package com.example.feature.pos

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.AddShoppingCart
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeliveryDining
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ShoppingCartCheckout
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.common.Formatters
import com.example.core.common.OrderStatus
import com.example.core.common.OrderType
import com.example.core.common.PaymentMethod
import com.example.core.common.PaymentType
import com.example.core.common.ReceiptFormat
import com.example.core.common.ScheduleConflictLevel
import com.example.core.common.UserSession
import com.example.core.database.BusinessSettingsEntity
import com.example.core.database.CustomerEntity
import com.example.core.database.MenuCategoryEntity
import com.example.core.database.OrderWithDetails
import com.example.core.database.ProductEntity
import com.example.core.designsystem.DbjCard
import com.example.core.designsystem.EmptyStateView
import com.example.core.designsystem.StatusBlue
import com.example.core.designsystem.StatusGreen
import com.example.core.designsystem.StatusOrange
import com.example.core.designsystem.StatusRed
import com.example.data.repository.DeliveryFormInput
import com.example.data.repository.OrderItemInput
import com.example.data.repository.PickupFormInput
import com.example.data.repository.ScheduleAnalysis
import java.io.File
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosScreen(
    session: UserSession,
    settings: BusinessSettingsEntity,
    categories: List<MenuCategoryEntity>,
    products: List<ProductEntity>,
    customers: List<CustomerEntity>,
    scheduleAnalysis: ScheduleAnalysis?,
    onEvaluateSchedule: (String, String) -> Unit,
    onQuickAddCustomer: (name: String, wa: String, addr: String, onSaved: (CustomerEntity) -> Unit) -> Unit,
    onCreateOrder: (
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
        initialPayAmount: Double,
        initialPayMethod: PaymentMethod,
        initialPayType: PaymentType,
        initialStatus: OrderStatus,
        isUrgent: Boolean,
        onCreated: (OrderWithDetails) -> Unit
    ) -> Unit,
    onPrintOrder: (Activity?, OrderWithDetails, ReceiptFormat) -> Unit,
    onWhatsAppOrder: (OrderWithDetails) -> Unit,
    onGoToMenu: () -> Unit,
    onOrderCreatedNavigate: (String) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategoryId by remember { mutableStateOf<String?>(null) }
    val cart = remember { mutableStateListOf<OrderItemInput>() }
    var showCheckoutSheet by remember { mutableStateOf(false) }
    var showQuickCustomerDialog by remember { mutableStateOf(false) }

    // Checkout form state
    var selectedCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var orderType by remember { mutableStateOf(OrderType.DELIVERY) }
    var scheduledDate by remember { mutableStateOf(Formatters.todayIsoDate()) }
    var scheduledTime by remember { mutableStateOf("12:00") }
    var discountText by remember { mutableStateOf("") }
    var deliveryFeeText by remember { mutableStateOf("") }
    var applyTax by remember { mutableStateOf(settings.taxEnabled) }
    var customerNotes by remember { mutableStateOf("") }
    var kitchenNotes by remember { mutableStateOf("") }
    var recipientName by remember { mutableStateOf("") }
    var recipientWa by remember { mutableStateOf("") }
    var deliveryAddress by remember { mutableStateOf("") }
    var district by remember { mutableStateOf("") }
    var subdistrict by remember { mutableStateOf("") }
    var landmark by remember { mutableStateOf("") }
    var deliveryNotes by remember { mutableStateOf("") }
    var initialPayText by remember { mutableStateOf("") }
    var initialPayMethod by remember { mutableStateOf(PaymentMethod.TUNAI) }
    var initialPayType by remember { mutableStateOf(PaymentType.DP) }
    var isUrgent by remember { mutableStateOf(false) }

    val activeProducts = remember(products, searchQuery, selectedCategoryId) {
        products.filter { p ->
            p.isActive &&
                (selectedCategoryId == null || p.categoryId == selectedCategoryId) &&
                (searchQuery.isBlank() || p.name.contains(searchQuery, true) || p.sku.contains(searchQuery, true))
        }
    }

    val totalCartItems = cart.sumOf { it.quantity }
    val subtotal = cart.sumOf { it.product.sellingPrice * it.quantity }

    LaunchedEffect(scheduledDate, scheduledTime, showCheckoutSheet) {
        if (showCheckoutSheet) {
            onEvaluateSchedule(scheduledDate, scheduledTime)
        }
    }

    fun resetPos() {
        cart.clear()
        discountText = ""
        deliveryFeeText = ""
        customerNotes = ""
        kitchenNotes = ""
        initialPayText = ""
        isUrgent = false
        showCheckoutSheet = false
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Search + Category Filter
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Cari nama menu atau SKU...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("pos_search_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedCategoryId == null,
                            onClick = { selectedCategoryId = null },
                            label = { Text("Semua") }
                        )
                    }
                    items(categories.filter { it.isActive }, key = { it.id }) { cat ->
                        FilterChip(
                            selected = selectedCategoryId == cat.id,
                            onClick = { selectedCategoryId = if (selectedCategoryId == cat.id) null else cat.id },
                            label = { Text(cat.name) }
                        )
                    }
                }
            }

            if (activeProducts.isEmpty()) {
                EmptyStateView(
                    title = if (products.isEmpty()) "Menu Belum Diisi" else "Menu Tidak Ditemukan",
                    message = if (products.isEmpty()) {
                        "Tambahkan menu pertama Anda melalui modul Manajemen Menu sebelum membuat pesanan."
                    } else {
                        "Coba ubah kata kunci pencarian atau filter kategori."
                    },
                    icon = Icons.Outlined.AddShoppingCart,
                    actionLabel = if (products.isEmpty()) "Kelola Menu" else null,
                    onAction = onGoToMenu,
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(activeProducts, key = { it.id }) { product ->
                        val inCart = cart.find { it.product.id == product.id }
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
                                        modifier = Modifier.size(62.dp).clip(RoundedCornerShape(12.dp))
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(62.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = product.name.take(2).uppercase(),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = product.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${Formatters.formatRupiah(product.sellingPrice)} / ${product.unit}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (!product.isAvailable) {
                                        Text(
                                            text = "Stok Habis",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = StatusRed
                                        )
                                    }
                                }

                                if (inCart == null) {
                                    Button(
                                        onClick = { cart.add(OrderItemInput(product, 1)) },
                                        enabled = product.isAvailable,
                                        modifier = Modifier.height(48.dp).testTag("pos_add_${product.id}")
                                    ) {
                                        Icon(Icons.Outlined.Add, null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Tambah")
                                    }
                                } else {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                val idx = cart.indexOfFirst { it.product.id == product.id }
                                                if (idx >= 0) {
                                                    if (inCart.quantity <= 1) cart.removeAt(idx)
                                                    else cart[idx] = inCart.copy(quantity = inCart.quantity - 1)
                                                }
                                            }
                                        ) {
                                            Icon(Icons.Outlined.Remove, "Kurangi")
                                        }
                                        Text(
                                            text = inCart.quantity.toString(),
                                            style = MaterialTheme.typography.titleMedium,
                                            modifier = Modifier.padding(horizontal = 6.dp)
                                        )
                                        IconButton(
                                            onClick = {
                                                val idx = cart.indexOfFirst { it.product.id == product.id }
                                                if (idx >= 0) cart[idx] = inCart.copy(quantity = inCart.quantity + 1)
                                            }
                                        ) {
                                            Icon(Icons.Outlined.Add, "Tambah")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Checkout FAB
        if (cart.isNotEmpty()) {
            ExtendedFloatingActionButton(
                onClick = { showCheckoutSheet = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("pos_checkout_fab"),
                icon = {
                    BadgedBox(badge = { Badge { Text(totalCartItems.toString()) } }) {
                        Icon(Icons.Outlined.ShoppingCartCheckout, "Buka Keranjang")
                    }
                },
                text = { Text("Proses • ${Formatters.formatRupiah(subtotal)}") }
            )
        }
    }

    // Checkout Bottom Sheet
    if (showCheckoutSheet) {
        var showDatePicker by remember { mutableStateOf(false) }
        var showTimePicker by remember { mutableStateOf(false) }

        val discount = discountText.toDoubleOrNull() ?: 0.0
        val deliveryFee = if (orderType == OrderType.DELIVERY) (deliveryFeeText.toDoubleOrNull() ?: 0.0) else 0.0
        val taxAmount = if (applyTax && settings.taxEnabled) ((subtotal - discount).coerceAtLeast(0.0) * settings.taxPercent / 100.0) else 0.0
        val grandTotal = (subtotal - discount + deliveryFee + taxAmount).coerceAtLeast(0.0)

        ModalBottomSheet(onDismissRequest = { showCheckoutSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Ringkasan Pesanan POS", style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = { showCheckoutSheet = false }) {
                        Icon(Icons.Outlined.Close, "Tutup")
                    }
                }

                // Cart items + editable notes
                cart.forEachIndexed { idx, item ->
                    DbjCard(contentPadding = PaddingValues(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.product.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${item.quantity} x ${Formatters.formatRupiah(item.product.sellingPrice)} = ${Formatters.formatRupiah(item.quantity * item.product.sellingPrice)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(onClick = {
                                if (item.quantity > 1) cart[idx] = item.copy(quantity = item.quantity - 1)
                                else cart.removeAt(idx)
                            }) { Icon(Icons.Outlined.Remove, "Kurangi") }
                            Text("${item.quantity}")
                            IconButton(onClick = {
                                cart[idx] = item.copy(quantity = item.quantity + 1)
                            }) { Icon(Icons.Outlined.Add, "Tambah") }
                            IconButton(onClick = { cart.removeAt(idx) }) {
                                Icon(Icons.Outlined.DeleteOutline, "Hapus Item", tint = StatusRed)
                            }
                        }
                        OutlinedTextField(
                            value = item.notes,
                            onValueChange = { cart[idx] = item.copy(notes = it) },
                            label = { Text("Catatan item (pedas, tanpa sambal, dll)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Customer Selector
                Text("Pelanggan", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    var custMenuExpanded by remember { mutableStateOf(false) }
                    Box(modifier = Modifier.weight(1f)) {
                        OutlinedButton(
                            onClick = { custMenuExpanded = true },
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pos_select_customer_btn")
                        ) {
                            Text(
                                text = selectedCustomer?.let { "${it.name} (${it.whatsapp})" } ?: "Pilih Pelanggan...",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        androidx.compose.material3.DropdownMenu(
                            expanded = custMenuExpanded,
                            onDismissRequest = { custMenuExpanded = false }
                        ) {
                            customers.forEach { c ->
                                androidx.compose.material3.DropdownMenuItem(
                                    text = { Text("${c.name} • ${c.whatsapp}") },
                                    onClick = {
                                        selectedCustomer = c
                                        recipientName = c.name
                                        recipientWa = c.whatsapp
                                        deliveryAddress = c.address
                                        district = c.district
                                        subdistrict = c.subdistrict
                                        landmark = c.landmark
                                        custMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = { showQuickCustomerDialog = true },
                        modifier = Modifier.height(48.dp).testTag("pos_quick_add_customer_btn")
                    ) {
                        Icon(Icons.Outlined.PersonAdd, "Tambah Pelanggan")
                    }
                }

                // Order Type
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    OrderType.entries.forEachIndexed { index, type ->
                        SegmentedButton(
                            selected = orderType == type,
                            onClick = { orderType = type },
                            shape = SegmentedButtonDefaults.itemShape(index, OrderType.entries.size),
                            icon = {
                                Icon(
                                    if (type == OrderType.DELIVERY) Icons.Outlined.DeliveryDining else Icons.Outlined.Storefront,
                                    null
                                )
                            }
                        ) {
                            Text(type.label)
                        }
                    }
                }

                // Schedule Date & Time
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Outlined.Schedule, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(Formatters.isoToDisplayDate(scheduledDate))
                    }
                    OutlinedButton(
                        onClick = { showTimePicker = true },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Jam: $scheduledTime")
                    }
                }

                // Quick Today / Tomorrow chips
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(
                        selected = scheduledDate == Formatters.todayIsoDate(),
                        onClick = { scheduledDate = Formatters.todayIsoDate() },
                        label = { Text("Hari Ini") }
                    )
                    FilterChip(
                        selected = scheduledDate == Formatters.tomorrowIsoDate(),
                        onClick = { scheduledDate = Formatters.tomorrowIsoDate() },
                        label = { Text("Besok") }
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isUrgent, onCheckedChange = { isUrgent = it })
                        Text("Mendesak", style = MaterialTheme.typography.bodySmall)
                    }
                }

                scheduleAnalysis?.let { analysis ->
                    val badgeColor = when (analysis.level) {
                        ScheduleConflictLevel.NORMAL -> StatusGreen
                        ScheduleConflictLevel.PADAT -> StatusOrange
                        ScheduleConflictLevel.POTENSI_BENTROK, ScheduleConflictLevel.MENDESAK -> StatusRed
                    }
                    Surface(
                        color = badgeColor.copy(alpha = 0.12f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.WarningAmber, null, tint = badgeColor, modifier = Modifier.size(18.dp))
                            Text(analysis.message, style = MaterialTheme.typography.bodySmall, color = badgeColor)
                        }
                    }
                }

                // Delivery or Pickup detail inputs
                if (orderType == OrderType.DELIVERY) {
                    OutlinedTextField(
                        value = recipientName,
                        onValueChange = { recipientName = it },
                        label = { Text("Nama Penerima") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = recipientWa,
                        onValueChange = { recipientWa = it },
                        label = { Text("WhatsApp Penerima") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = deliveryAddress,
                        onValueChange = { deliveryAddress = it },
                        label = { Text("Alamat Lengkap Pengiriman") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = district,
                            onValueChange = { district = it },
                            label = { Text("Kecamatan") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = subdistrict,
                            onValueChange = { subdistrict = it },
                            label = { Text("Kelurahan") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                    OutlinedTextField(
                        value = landmark,
                        onValueChange = { landmark = it },
                        label = { Text("Patokan Lokasi") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = deliveryFeeText,
                        onValueChange = { deliveryFeeText = it.filter { c -> c.isDigit() } },
                        label = { Text("Biaya Pengiriman (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = deliveryNotes,
                        onValueChange = { deliveryNotes = it },
                        label = { Text("Catatan Delivery") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    OutlinedTextField(
                        value = recipientName,
                        onValueChange = { recipientName = it },
                        label = { Text("Nama Pengambil") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = recipientWa,
                        onValueChange = { recipientWa = it },
                        label = { Text("WhatsApp Pengambil") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = discountText,
                    onValueChange = { discountText = it.filter { c -> c.isDigit() } },
                    label = { Text("Diskon (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (settings.taxEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Terapkan Pajak (${settings.taxPercent}%)", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = applyTax, onCheckedChange = { applyTax = it })
                    }
                }
                OutlinedTextField(
                    value = kitchenNotes,
                    onValueChange = { kitchenNotes = it },
                    label = { Text("Catatan Khusus Dapur") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = customerNotes,
                    onValueChange = { customerNotes = it },
                    label = { Text("Catatan Pelanggan") },
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider()
                Text("Pembayaran Awal (Opsional)", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = initialPayText,
                    onValueChange = { initialPayText = it.filter { c -> c.isDigit() } },
                    label = { Text("Nominal Dibayar Sekarang (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PaymentMethod.entries) { m ->
                        FilterChip(
                            selected = initialPayMethod == m,
                            onClick = { initialPayMethod = m },
                            label = { Text(m.label) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = initialPayType == PaymentType.DP,
                        onClick = { initialPayType = PaymentType.DP },
                        label = { Text("DP") }
                    )
                    FilterChip(
                        selected = initialPayType == PaymentType.PELUNASAN,
                        onClick = {
                            initialPayType = PaymentType.PELUNASAN
                            initialPayText = grandTotal.toLong().toString()
                        },
                        label = { Text("Lunas Penuh") }
                    )
                }

                // Totals Box
                DbjCard(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
                    SummaryLine("Subtotal", Formatters.formatRupiah(subtotal))
                    if (discount > 0) SummaryLine("Diskon", "-${Formatters.formatRupiah(discount)}")
                    if (deliveryFee > 0) SummaryLine("Biaya Delivery", Formatters.formatRupiah(deliveryFee))
                    if (taxAmount > 0) SummaryLine("Pajak", Formatters.formatRupiah(taxAmount))
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    SummaryLine("TOTAL TAGIHAN", Formatters.formatRupiah(grandTotal), bold = true)
                }

                // 5 Required POS Buttons
                val cust = selectedCustomer
                fun submitWith(status: OrderStatus, postAction: (OrderWithDetails) -> Unit) {
                    if (cust == null) {
                        showQuickCustomerDialog = true
                        return
                    }
                    val payAmt = initialPayText.toDoubleOrNull() ?: 0.0
                    onCreateOrder(
                        cust,
                        orderType,
                        scheduledDate,
                        scheduledTime,
                        cart.toList(),
                        discount,
                        deliveryFee,
                        applyTax,
                        customerNotes,
                        kitchenNotes,
                        if (orderType == OrderType.DELIVERY) {
                            DeliveryFormInput(
                                recipientName.ifBlank { cust.name },
                                recipientWa.ifBlank { cust.whatsapp },
                                deliveryAddress.ifBlank { cust.address },
                                subdistrict,
                                district,
                                cust.city,
                                landmark,
                                deliveryNotes
                            )
                        } else null,
                        if (orderType == OrderType.PICKUP) {
                            PickupFormInput(
                                recipientName.ifBlank { cust.name },
                                recipientWa.ifBlank { cust.whatsapp },
                                customerNotes
                            )
                        } else null,
                        payAmt,
                        initialPayMethod,
                        initialPayType,
                        status,
                        isUrgent
                    ) { created ->
                        resetPos()
                        postAction(created)
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { submitWith(OrderStatus.BARU) { onOrderCreatedNavigate(it.order.id) } },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("pos_save_draft_btn")
                    ) {
                        Icon(Icons.Outlined.Save, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Simpan Draft", maxLines = 1)
                    }
                    Button(
                        onClick = { submitWith(OrderStatus.DIKONFIRMASI) { onOrderCreatedNavigate(it.order.id) } },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("pos_confirm_order_btn")
                    ) {
                        Icon(Icons.Outlined.CheckCircle, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Konfirmasi", maxLines = 1)
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            submitWith(OrderStatus.DIKONFIRMASI) { created ->
                                onPrintOrder(activity, created, ReceiptFormat.THERMAL_80)
                                onOrderCreatedNavigate(created.order.id)
                            }
                        },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Outlined.Print, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Simpan & Cetak", maxLines = 1)
                    }
                    Button(
                        onClick = {
                            submitWith(OrderStatus.DIKONFIRMASI) { created ->
                                onWhatsAppOrder(created)
                                onOrderCreatedNavigate(created.order.id)
                            }
                        },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Outlined.Chat, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Simpan & WA", maxLines = 1)
                    }
                }
                TextButton(
                    onClick = { resetPos() },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Batalkan & Kosongkan Keranjang", color = StatusRed)
                }
                Spacer(Modifier.height(24.dp))
            }
        }

        if (showDatePicker) {
            val datePickerState = rememberDatePickerState()
            DatePickerDialog(
                onDismissRequest = { showDatePicker = false },
                confirmButton = {
                    TextButton(onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            scheduledDate = Formatters.formatIsoDate(millis)
                        }
                        showDatePicker = false
                    }) { Text("Pilih") }
                },
                dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Batal") } }
            ) {
                DatePicker(state = datePickerState)
            }
        }

        if (showTimePicker) {
            val timeState = rememberTimePickerState(initialHour = 12, initialMinute = 0, is24Hour = true)
            AlertDialog(
                onDismissRequest = { showTimePicker = false },
                title = { Text("Pilih Jam Jadwal") },
                text = { TimePicker(state = timeState) },
                confirmButton = {
                    TextButton(onClick = {
                        scheduledTime = String.format(Locale.US, "%02d:%02d", timeState.hour, timeState.minute)
                        showTimePicker = false
                    }) { Text("Pilih") }
                },
                dismissButton = { TextButton(onClick = { showTimePicker = false }) { Text("Batal") } }
            )
        }
    }

    if (showQuickCustomerDialog) {
        var cName by remember { mutableStateOf("") }
        var cWa by remember { mutableStateOf("") }
        var cAddr by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showQuickCustomerDialog = false },
            title = { Text("Tambah Pelanggan Baru") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = cName, onValueChange = { cName = it }, label = { Text("Nama Lengkap") }, singleLine = true)
                    OutlinedTextField(
                        value = cWa,
                        onValueChange = { cWa = it },
                        label = { Text("Nomor WhatsApp") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true
                    )
                    OutlinedTextField(value = cAddr, onValueChange = { cAddr = it }, label = { Text("Alamat") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    onQuickAddCustomer(cName, cWa, cAddr) { saved ->
                        selectedCustomer = saved
                        recipientName = saved.name
                        recipientWa = saved.whatsapp
                        deliveryAddress = saved.address
                        showQuickCustomerDialog = false
                    }
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showQuickCustomerDialog = false }) { Text("Batal") } }
        )
    }
}

@Composable
private fun SummaryLine(label: String, value: String, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
        )
        Text(
            text = value,
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
            color = if (bold) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}
