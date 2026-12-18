package com.example.feature.finance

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
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import com.example.core.common.ExpenseCategory
import com.example.core.common.Formatters
import com.example.core.common.OrderStatus
import com.example.core.common.PaymentMethod
import com.example.core.common.PermissionAction
import com.example.core.common.ReportBasis
import com.example.core.common.ReportPeriod
import com.example.core.common.UserSession
import com.example.core.database.ExpenseEntity
import com.example.core.database.OrderWithDetails
import com.example.core.database.PaymentEntity
import com.example.core.designsystem.DbjCard
import com.example.core.designsystem.EmptyStateView
import com.example.core.designsystem.MonoFontFamily
import com.example.core.designsystem.StatusBlue
import com.example.core.designsystem.StatusGreen
import com.example.core.designsystem.StatusOrange
import com.example.core.designsystem.StatusPill
import com.example.core.designsystem.StatusRed
import com.example.data.repository.BusinessReportSummary

@Composable
fun FinanceScreen(
    session: UserSession,
    orders: List<OrderWithDetails>,
    payments: List<PaymentEntity>,
    expenses: List<ExpenseEntity>,
    computeReport: (ReportPeriod, ReportBasis, String, String) -> BusinessReportSummary,
    onOpenOrderDetail: (String) -> Unit,
    onWhatsAppTagih: (OrderWithDetails) -> Unit,
    onSaveExpense: (id: String?, cat: ExpenseCategory, desc: String, amount: Double, method: PaymentMethod, notes: String) -> Unit,
    onApproveExpense: (ExpenseEntity, Boolean) -> Unit,
    onExportReport: (type: String, title: String, headers: List<String>, rows: List<List<String>>, summaryLines: List<String>) -> Unit
) {
    val canViewPayments = session.hasPermission(AppModule.PAYMENTS, PermissionAction.VIEW)
    val canViewExpenses = session.hasPermission(AppModule.EXPENSES, PermissionAction.VIEW)
    val canCreateExpense = session.hasPermission(AppModule.EXPENSES, PermissionAction.CREATE)
    val canApproveExpense = session.isOwner || session.hasPermission(AppModule.EXPENSES, PermissionAction.APPROVE)
    val canViewReports = session.hasPermission(AppModule.REPORTS, PermissionAction.VIEW)
    val canViewProfit = session.hasPermission(AppModule.PROFIT, PermissionAction.VIEW)
    val canExport = session.hasPermission(AppModule.REPORTS, PermissionAction.EXPORT) ||
        session.hasPermission(AppModule.EXPENSES, PermissionAction.EXPORT)

    var selectedTab by remember { mutableIntStateOf(0) }
    var showExpenseDialog by remember { mutableStateOf(false) }

    val tabs = buildList {
        if (canViewPayments) add("PAYMENTS" to "Pembayaran")
        if (canViewExpenses) add("EXPENSES" to "Pengeluaran")
        if (canViewReports) add("REPORTS" to "Laporan Bisnis")
    }

    if (tabs.isEmpty()) {
        EmptyStateView(
            title = "Akses Keuangan Dibatasi",
            message = "Role Anda (${session.roleName}) tidak memiliki izin membuka modul keuangan.",
            icon = Icons.Outlined.Payments
        )
        return
    }

    val safeIndex = selectedTab.coerceIn(0, tabs.lastIndex)
    val activeTabKey = tabs[safeIndex].first

    Scaffold(
        floatingActionButton = {
            if (activeTabKey == "EXPENSES" && canCreateExpense) {
                FloatingActionButton(
                    onClick = { showExpenseDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary
                ) {
                    Icon(Icons.Outlined.Add, "Tambah Pengeluaran")
                }
            }
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            TabRow(selectedTabIndex = safeIndex) {
                tabs.forEachIndexed { idx, (_, title) ->
                    Tab(selected = safeIndex == idx, onClick = { selectedTab = idx }, text = { Text(title) })
                }
            }

            when (activeTabKey) {
                "PAYMENTS" -> PaymentsLedgerTab(orders, payments, onOpenOrderDetail, onWhatsAppTagih)
                "EXPENSES" -> ExpensesTab(
                    expenses = expenses,
                    canApprove = canApproveExpense,
                    canExport = canExport,
                    onApprove = onApproveExpense,
                    onExport = {
                        val headers = listOf("Tanggal", "Kategori", "Deskripsi", "Nominal", "Metode", "Status", "Petugas")
                        val rows = expenses.map {
                            listOf(Formatters.formatDateTime(it.expenseDate), it.category, it.description, it.amount.toLong().toString(), it.paymentMethod, it.approvalStatus, it.recordedByName)
                        }
                        onExportReport("XLSX", "Laporan_Pengeluaran", headers, rows, rows.map { it.joinToString(" | ") })
                    }
                )
                "REPORTS" -> BusinessReportsTab(
                    canViewProfit = canViewProfit,
                    canExport = canExport,
                    computeReport = computeReport,
                    onExportReport = onExportReport
                )
            }
        }
    }

    if (showExpenseDialog) {
        var cat by remember { mutableStateOf(ExpenseCategory.BAHAN_BAKU) }
        var desc by remember { mutableStateOf("") }
        var amountText by remember { mutableStateOf("") }
        var method by remember { mutableStateOf(PaymentMethod.TUNAI) }
        var notes by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showExpenseDialog = false },
            title = { Text("Catat Pengeluaran") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Kategori:", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(ExpenseCategory.entries) { c ->
                            FilterChip(selected = cat == c, onClick = { cat = c }, label = { Text(c.label) })
                        }
                    }
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Deskripsi Pengeluaran *") })
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it.filter { c -> c.isDigit() } },
                        label = { Text("Nominal (Rp) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(PaymentMethod.entries) { m ->
                            FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m.label) })
                        }
                    }
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Catatan") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveExpense(null, cat, desc, amountText.toDoubleOrNull() ?: 0.0, method, notes)
                    showExpenseDialog = false
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showExpenseDialog = false }) { Text("Batal") } }
        )
    }
}

@Composable
private fun PaymentsLedgerTab(
    orders: List<OrderWithDetails>,
    payments: List<PaymentEntity>,
    onOpenOrderDetail: (String) -> Unit,
    onWhatsAppTagih: (OrderWithDetails) -> Unit
) {
    val receivableOrders = remember(orders) {
        orders.filter {
            it.order.remainingAmount > 0.0 &&
                it.order.orderStatus != OrderStatus.DIBATALKAN.name &&
                it.order.orderStatus != OrderStatus.REFUND.name
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            val totalReceivable = receivableOrders.sumOf { it.order.remainingAmount }
            DbjCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)) {
                Text("Total Piutang Aktif", style = MaterialTheme.typography.labelMedium)
                Text(Formatters.formatRupiah(totalReceivable), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Text("${receivableOrders.size} pesanan menunggu pelunasan", style = MaterialTheme.typography.bodySmall)
            }
        }

        if (receivableOrders.isNotEmpty()) {
            item { Text("Daftar Piutang Pelanggan", style = MaterialTheme.typography.titleMedium) }
            items(receivableOrders, key = { "rec_${it.order.id}" }) { ow ->
                DbjCard(onClick = { onOpenOrderDetail(ow.order.id) }) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${ow.order.orderNumber} • ${ow.order.customerNameSnapshot}", fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold)
                            Text("Total: ${Formatters.formatRupiah(ow.order.total)} • Masuk: ${Formatters.formatRupiah(ow.order.paidAmount)}", style = MaterialTheme.typography.bodySmall)
                        }
                        Text("Sisa ${Formatters.formatRupiah(ow.order.remainingAmount)}", color = StatusRed, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onOpenOrderDetail(ow.order.id) }, modifier = Modifier.height(48.dp)) {
                            Text("Catat Pelunasan")
                        }
                        OutlinedButton(onClick = { onWhatsAppTagih(ow) }, modifier = Modifier.height(48.dp)) {
                            Text("WA Pengingat DP")
                        }
                    }
                }
            }
        }

        item { Text("Riwayat Transaksi Ledger (${payments.size})", style = MaterialTheme.typography.titleMedium) }
        if (payments.isEmpty()) {
            item {
                EmptyStateView(
                    title = "Belum Ada Transaksi Pembayaran",
                    message = "Pembayaran DP, pelunasan, dan refund akan tercatat permanen di sini.",
                    icon = Icons.Outlined.Payments
                )
            }
        } else {
            items(payments, key = { it.id }) { p ->
                DbjCard(contentPadding = PaddingValues(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${p.paymentType} • ${p.paymentMethod}", fontWeight = FontWeight.SemiBold)
                            Text("${Formatters.formatDateTime(p.paymentDate)} • ${p.recordedByName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            Formatters.formatRupiah(p.amount),
                            fontWeight = FontWeight.Bold,
                            color = if (p.amount >= 0) StatusGreen else StatusRed
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpensesTab(
    expenses: List<ExpenseEntity>,
    canApprove: Boolean,
    canExport: Boolean,
    onApprove: (ExpenseEntity, Boolean) -> Unit,
    onExport: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (canExport && expenses.isNotEmpty()) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    OutlinedButton(onClick = onExport, modifier = Modifier.height(48.dp)) {
                        Icon(Icons.Outlined.Download, null)
                        Spacer(Modifier.width(4.dp))
                        Text("Export Pengeluaran")
                    }
                }
            }
        }
        if (expenses.isEmpty()) {
            item {
                EmptyStateView(
                    title = "Belum Ada Pengeluaran",
                    message = "Catat pembelian bahan, gas, listrik, kemasan, transportasi, atau gaji staff.",
                    icon = Icons.Outlined.AccountBalanceWallet
                )
            }
        } else {
            items(expenses, key = { it.id }) { exp ->
                val catLabel = runCatching { ExpenseCategory.valueOf(exp.category).label }.getOrDefault(exp.category)
                val stColor = when (exp.approvalStatus) {
                    "APPROVED" -> StatusGreen
                    "REJECTED" -> StatusRed
                    else -> StatusOrange
                }
                DbjCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(exp.description, style = MaterialTheme.typography.titleMedium)
                            Text("$catLabel • ${exp.paymentMethod} • ${exp.recordedByName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusPill(exp.approvalStatus, stColor)
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(Formatters.formatRupiah(exp.amount), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        if (canApprove && exp.approvalStatus == "PENDING") {
                            Row {
                                IconButton(onClick = { onApprove(exp, true) }) {
                                    Icon(Icons.Outlined.Check, "Setujui", tint = StatusGreen)
                                }
                                IconButton(onClick = { onApprove(exp, false) }) {
                                    Icon(Icons.Outlined.Close, "Tolak", tint = StatusRed)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BusinessReportsTab(
    canViewProfit: Boolean,
    canExport: Boolean,
    computeReport: (ReportPeriod, ReportBasis, String, String) -> BusinessReportSummary,
    onExportReport: (type: String, title: String, headers: List<String>, rows: List<List<String>>, summaryLines: List<String>) -> Unit
) {
    var period by remember { mutableStateOf(ReportPeriod.BULANAN) }
    var basis by remember { mutableStateOf(ReportBasis.DIKONFIRMASI) }
    var customStart by remember { mutableStateOf(Formatters.todayIsoDate()) }
    var customEnd by remember { mutableStateOf(Formatters.todayIsoDate()) }

    val report = remember(period, basis, customStart, customEnd) {
        computeReport(period, basis, customStart, customEnd)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ReportPeriod.entries) { p ->
                    FilterChip(selected = period == p, onClick = { period = p }, label = { Text(p.label) })
                }
            }
            if (period == ReportPeriod.CUSTOM) {
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = customStart, onValueChange = { customStart = it }, label = { Text("Mulai (YYYY-MM-DD)") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = customEnd, onValueChange = { customEnd = it }, label = { Text("Selesai (YYYY-MM-DD)") }, modifier = Modifier.weight(1f), singleLine = true)
                }
            }
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ReportBasis.entries) { b ->
                    FilterChip(selected = basis == b, onClick = { basis = b }, label = { Text("Basis: ${b.label}") })
                }
            }
        }

        if (canExport) {
            item {
                val headers = listOf("Metrik", "Nilai")
                val rows = buildList {
                    add(listOf("Total Order", report.totalOrders.toString()))
                    add(listOf("Total Item Terjual", report.totalItemsSold.toString()))
                    add(listOf("Omzet Bruto", report.omzetBruto.toLong().toString()))
                    add(listOf("Diskon", report.totalDiscount.toLong().toString()))
                    add(listOf("Biaya Delivery", report.totalDeliveryFee.toLong().toString()))
                    add(listOf("Pendapatan Penjualan", report.netRevenue.toLong().toString()))
                    add(listOf("Cash Masuk", report.cashIn.toLong().toString()))
                    add(listOf("Piutang", report.totalPiutang.toLong().toString()))
                    if (canViewProfit) {
                        add(listOf("HPP", report.hppCost.toLong().toString()))
                        add(listOf("Gross Profit", report.grossProfit.toLong().toString()))
                        add(listOf("Biaya Operasional", report.operatingExpense.toLong().toString()))
                        add(listOf("Net Profit", report.netProfit.toLong().toString()))
                    }
                }
                val lines = rows.map { "${it[0]}: ${it[1]}" }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onExportReport("PDF", "Laporan_${period.label}", headers, rows, lines) }, modifier = Modifier.weight(1f).height(48.dp)) {
                        Text("PDF")
                    }
                    OutlinedButton(onClick = { onExportReport("XLSX", "Laporan_${period.label}", headers, rows, lines) }, modifier = Modifier.weight(1f).height(48.dp)) {
                        Text("Excel XLSX")
                    }
                    OutlinedButton(onClick = { onExportReport("CSV", "Laporan_${period.label}", headers, rows, lines) }, modifier = Modifier.weight(1f).height(48.dp)) {
                        Text("CSV")
                    }
                }
            }
        }

        // Sales Report Card
        item {
            DbjCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.Assessment, null, tint = MaterialTheme.colorScheme.primary)
                    Text("Laporan Penjualan (${period.label})", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(8.dp))
                ReportRow("Total Order", "${report.totalOrders} pesanan (${report.totalItemsSold} item)")
                ReportRow("Omzet Bruto (Subtotal)", Formatters.formatRupiah(report.omzetBruto))
                ReportRow("Total Diskon", "-${Formatters.formatRupiah(report.totalDiscount)}")
                ReportRow("Biaya Delivery", Formatters.formatRupiah(report.totalDeliveryFee))
                ReportRow("Pajak", Formatters.formatRupiah(report.totalTax))
                ReportRow("Pendapatan Penjualan (Net Tagihan)", Formatters.formatRupiah(report.netRevenue), bold = true)
                ReportRow("Cash In (Pembayaran Masuk)", Formatters.formatRupiah(report.cashIn), color = StatusGreen)
                ReportRow("Total Piutang", Formatters.formatRupiah(report.totalPiutang), color = StatusOrange)
                ReportRow("Rata-rata Transaksi", Formatters.formatRupiah(report.averageTransaction))
                ReportRow("Pembatalan / Refund", "${report.canceledCount} batal / ${Formatters.formatRupiah(report.refundedAmount)}", color = StatusRed)
            }
        }

        // Profit & Loss (Gated by PROFIT permission)
        if (canViewProfit) {
            item {
                DbjCard {
                    Text("Laporan Laba & Biaya", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    ReportRow("Pendapatan Penjualan", Formatters.formatRupiah(report.netRevenue))
                    ReportRow("Harga Pokok Penjualan (HPP)", "-${Formatters.formatRupiah(report.hppCost)}")
                    ReportRow("Gross Profit (Laba Kotor)", Formatters.formatRupiah(report.grossProfit), bold = true, color = StatusBlue)
                    ReportRow("Biaya Operasional (Disetujui)", "-${Formatters.formatRupiah(report.operatingExpense)}")
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    ReportRow(
                        "Net Profit (Estimasi Laba Bersih)",
                        Formatters.formatRupiah(report.netProfit),
                        bold = true,
                        color = if (report.netProfit >= 0) StatusGreen else StatusRed
                    )
                }
            }
        }

        // Payment Methods
        item {
            DbjCard {
                Text("Laporan Metode Pembayaran", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                report.paymentByMethod.forEach { (method, amt) ->
                    ReportRow(method, Formatters.formatRupiah(amt))
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                ReportRow("Total DP", Formatters.formatRupiah(report.dpTotal))
                ReportRow("Total Pelunasan", Formatters.formatRupiah(report.pelunasanTotal))
            }
        }

        // Delivery & Pickup + Customers
        item {
            DbjCard {
                Text("Delivery, Pickup & Pelanggan", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                ReportRow("Delivery", "${report.deliveryCount} (${Formatters.formatRupiah(report.deliveryRevenue)})")
                ReportRow("Pickup", "${report.pickupCount} (${Formatters.formatRupiah(report.pickupRevenue)})")
                ReportRow("Keterlambatan / Gagal Kirim", "${report.lateOrFailedDeliveryCount}")
                ReportRow("Pelanggan Baru / Berulang", "${report.newCustomerCount} baru / ${report.repeatCustomerCount} berulang")
            }
        }

        // Cashier Performance
        if (report.cashierRows.isNotEmpty()) {
            item {
                DbjCard {
                    Text("Laporan Kinerja Kasir", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    report.cashierRows.forEach { row ->
                        ReportRow(
                            "${row.cashierName} (${row.orderCount} order, ${row.cancelCount} batal)",
                            Formatters.formatRupiah(row.totalSales)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportRow(
    label: String,
    value: String,
    bold: Boolean = false,
    color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Text(
            value,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
            color = color
        )
    }
}
