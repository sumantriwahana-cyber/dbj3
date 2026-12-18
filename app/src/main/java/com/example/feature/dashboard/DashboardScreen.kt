package com.example.feature.dashboard

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AddShoppingCart
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DeliveryDining
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.Kitchen
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.MonetizationOn
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.common.AppModule
import com.example.core.common.Formatters
import com.example.core.common.OrderStatus
import com.example.core.common.PermissionAction
import com.example.core.common.ReportBasis
import com.example.core.common.ReportPeriod
import com.example.core.common.UserSession
import com.example.core.database.BusinessSettingsEntity
import com.example.core.database.OrderWithDetails
import com.example.core.designsystem.BrandLogoImage
import com.example.core.designsystem.DbjCard
import com.example.core.designsystem.EmptyStateView
import com.example.core.designsystem.KpiStatCard
import com.example.core.designsystem.StatusBlue
import com.example.core.designsystem.StatusGreen
import com.example.core.designsystem.StatusOrange
import com.example.core.designsystem.StatusRed
import com.example.data.repository.BusinessReportSummary

@Composable
fun DashboardScreen(
    session: UserSession,
    settings: BusinessSettingsEntity,
    orders: List<OrderWithDetails>,
    pendingSyncCount: Int,
    computeReport: (ReportPeriod, ReportBasis) -> BusinessReportSummary,
    onNavigatePos: () -> Unit,
    onNavigateOrders: () -> Unit,
    onNavigateMenu: () -> Unit,
    onNavigateCustomers: () -> Unit,
    onNavigateKitchen: () -> Unit,
    onNavigateCalendar: () -> Unit,
    onNavigateFinance: () -> Unit,
    onNavigateUsers: () -> Unit
) {
    var selectedChartPeriod by remember { mutableStateOf(ReportPeriod.MINGGUAN) }
    val todayIso = remember { Formatters.todayIsoDate() }
    val todayOrders = remember(orders, todayIso) {
        orders.filter {
            Formatters.formatIsoDate(it.order.orderDate) == todayIso || it.order.scheduledDate == todayIso
        }
    }

    val dailyReport = remember(orders, selectedChartPeriod) {
        computeReport(ReportPeriod.HARIAN, ReportBasis.DIKONFIRMASI)
    }
    val chartReport = remember(orders, selectedChartPeriod) {
        computeReport(selectedChartPeriod, ReportBasis.DIKONFIRMASI)
    }

    val canViewFinancial = session.hasPermission(AppModule.REPORTS, PermissionAction.VIEW) ||
        session.hasPermission(AppModule.PAYMENTS, PermissionAction.VIEW)
    val canViewProfit = session.hasPermission(AppModule.PROFIT, PermissionAction.VIEW)

    val baruCount = todayOrders.count { it.order.orderStatus == OrderStatus.BARU.name }
    val confirmCount = todayOrders.count { it.order.orderStatus == OrderStatus.DIKONFIRMASI.name }
    val processCount = todayOrders.count {
        it.order.orderStatus == OrderStatus.MENUNGGU_PRODUKSI.name ||
            it.order.orderStatus == OrderStatus.SEDANG_DIPROSES.name
    }
    val readyCount = todayOrders.count { it.order.orderStatus == OrderStatus.SIAP.name }
    val shippingCount = todayOrders.count { it.order.orderStatus == OrderStatus.DALAM_PENGIRIMAN.name }
    val doneCount = todayOrders.count { it.order.orderStatus == OrderStatus.SELESAI.name }
    val cancelCount = todayOrders.count { it.order.orderStatus == OrderStatus.DIBATALKAN.name }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Header Card
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.8f)
                                )
                            )
                        )
                        .padding(18.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        BrandLogoImage(logoUri = settings.logoUrl, size = 60.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = settings.businessName,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Halo, ${session.name} (${session.roleName})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.92f)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${Formatters.formatDateDdMmYyyy(System.currentTimeMillis())} • Sync antrean: $pendingSyncCount",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.82f)
                            )
                        }
                    }
                }
            }
        }

        // Quick Actions Row
        item {
            Text("Aksi Cepat", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (session.hasPermission(AppModule.ORDERS, PermissionAction.CREATE)) {
                    item {
                        QuickActionButton("POS Kasir", Icons.Outlined.AddShoppingCart, true, onNavigatePos, "qa_pos")
                    }
                }
                if (session.hasPermission(AppModule.CUSTOMERS, PermissionAction.CREATE)) {
                    item {
                        QuickActionButton("Pelanggan", Icons.Outlined.GroupAdd, false, onNavigateCustomers, "qa_customer")
                    }
                }
                if (session.hasPermission(AppModule.MENU, PermissionAction.CREATE)) {
                    item {
                        QuickActionButton("Menu", Icons.Outlined.RestaurantMenu, false, onNavigateMenu, "qa_menu")
                    }
                }
                if (session.canViewModule(AppModule.KITCHEN)) {
                    item {
                        QuickActionButton("Dapur KDS", Icons.Outlined.Kitchen, false, onNavigateKitchen, "qa_kitchen")
                    }
                }
                if (session.canViewModule(AppModule.CALENDAR)) {
                    item {
                        QuickActionButton("Jadwal Besok", Icons.Outlined.CalendarMonth, false, onNavigateCalendar, "qa_calendar")
                    }
                }
                if (canViewFinancial) {
                    item {
                        QuickActionButton("Laporan", Icons.Outlined.Assessment, false, onNavigateFinance, "qa_reports")
                    }
                }
                if (session.canViewModule(AppModule.USERS)) {
                    item {
                        QuickActionButton("Kelola Staff", Icons.Outlined.ShoppingBag, false, onNavigateUsers, "qa_users")
                    }
                }
            }
        }

        // Operational Order Summary Grid
        item {
            Text("Ringkasan Pesanan Hari Ini", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiStatCard(
                    title = "Total Order",
                    value = todayOrders.size.toString(),
                    subtitle = "$baruCount Baru • $confirmCount Konfirm",
                    icon = Icons.Outlined.ReceiptLong,
                    accentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                    onClick = onNavigateOrders
                )
                KpiStatCard(
                    title = "Produksi & Siap",
                    value = "${processCount + readyCount}",
                    subtitle = "$processCount Proses • $readyCount Siap",
                    icon = Icons.Outlined.Kitchen,
                    accentColor = StatusOrange,
                    modifier = Modifier.weight(1f),
                    onClick = onNavigateKitchen
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiStatCard(
                    title = "Pengiriman & Selesai",
                    value = "${shippingCount + doneCount}",
                    subtitle = "$shippingCount Kirim • $doneCount Selesai",
                    icon = Icons.Outlined.LocalShipping,
                    accentColor = StatusGreen,
                    modifier = Modifier.weight(1f),
                    onClick = onNavigateOrders
                )
                KpiStatCard(
                    title = "Dibatalkan",
                    value = cancelCount.toString(),
                    subtitle = "Hari ini",
                    icon = Icons.Outlined.DeliveryDining,
                    accentColor = StatusRed,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Financial KPIs (Role-Gated!)
        if (canViewFinancial) {
            item {
                Text("Ringkasan Keuangan Hari Ini", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiStatCard(
                        title = "Omzet Hari Ini",
                        value = Formatters.formatRupiah(dailyReport.omzetBruto),
                        subtitle = "${dailyReport.totalOrders} transaksi aktif",
                        icon = Icons.Outlined.TrendingUp,
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateFinance
                    )
                    KpiStatCard(
                        title = "Cash Masuk",
                        value = Formatters.formatRupiah(dailyReport.cashIn),
                        subtitle = "Piutang: ${Formatters.formatRupiah(dailyReport.totalPiutang)}",
                        icon = Icons.Outlined.Payments,
                        accentColor = StatusGreen,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateFinance
                    )
                }
                if (canViewProfit) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KpiStatCard(
                            title = "Pengeluaran",
                            value = Formatters.formatRupiah(dailyReport.operatingExpense),
                            subtitle = "Biaya operasional disetujui",
                            icon = Icons.Outlined.AccountBalanceWallet,
                            accentColor = StatusOrange,
                            modifier = Modifier.weight(1f),
                            onClick = onNavigateFinance
                        )
                        KpiStatCard(
                            title = "Estimasi Laba Bersih",
                            value = Formatters.formatRupiah(dailyReport.netProfit),
                            subtitle = "Gross: ${Formatters.formatRupiah(dailyReport.grossProfit)}",
                            icon = Icons.Outlined.MonetizationOn,
                            accentColor = if (dailyReport.netProfit >= 0) StatusGreen else StatusRed,
                            modifier = Modifier.weight(1f),
                            onClick = onNavigateFinance
                        )
                    }
                }
            }

            // Revenue Chart
            item {
                DbjCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Grafik Omzet", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(
                            listOf(
                                ReportPeriod.HARIAN,
                                ReportPeriod.MINGGUAN,
                                ReportPeriod.BULANAN,
                                ReportPeriod.TAHUNAN
                            )
                        ) { p ->
                            FilterChip(
                                selected = selectedChartPeriod == p,
                                onClick = { selectedChartPeriod = p },
                                label = { Text(p.label) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    if (chartReport.revenueSeries.isEmpty()) {
                        EmptyStateView(
                            title = "Belum ada data grafik",
                            message = "Catat pesanan pertama melalui POS Kasir untuk melihat tren omzet.",
                            actionLabel = if (session.hasPermission(AppModule.ORDERS, PermissionAction.CREATE)) "Buat Pesanan" else null,
                            onAction = onNavigatePos
                        )
                    } else {
                        val barColor = MaterialTheme.colorScheme.primary
                        val trackColor = MaterialTheme.colorScheme.surfaceVariant
                        val points = chartReport.revenueSeries.takeLast(10)
                        val maxVal = (points.maxOfOrNull { it.revenue } ?: 1.0).coerceAtLeast(1.0)
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                        ) {
                            val barWidth = (size.width / (points.size * 1.6f)).coerceAtMost(44f)
                            val spacing = (size.width - barWidth * points.size) / (points.size + 1)
                            points.forEachIndexed { idx, pt ->
                                val x = spacing + idx * (barWidth + spacing)
                                val h = ((pt.revenue / maxVal) * (size.height - 16f)).toFloat()
                                drawRoundRect(
                                    color = trackColor,
                                    topLeft = Offset(x, 0f),
                                    size = Size(barWidth, size.height - 8f),
                                    cornerRadius = CornerRadius(8f, 8f)
                                )
                                drawRoundRect(
                                    color = barColor,
                                    topLeft = Offset(x, size.height - 8f - h),
                                    size = Size(barWidth, h),
                                    cornerRadius = CornerRadius(8f, 8f)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            points.forEach {
                                Text(
                                    text = it.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Delivery vs Pickup & Top Menu
            item {
                DbjCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Perbandingan Delivery vs Pickup", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(10.dp))
                    val totalTypeCount = (chartReport.deliveryCount + chartReport.pickupCount).coerceAtLeast(1)
                    val deliveryRatio = chartReport.deliveryCount.toFloat() / totalTypeCount
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Delivery: ${chartReport.deliveryCount} (${Formatters.formatRupiah(chartReport.deliveryRevenue)})",
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusBlue
                        )
                        Text(
                            "Pickup: ${chartReport.pickupCount} (${Formatters.formatRupiah(chartReport.pickupRevenue)})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f))
                    ) {
                        if (deliveryRatio > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(deliveryRatio)
                                    .height(10.dp)
                                    .background(StatusBlue)
                            )
                        }
                    }

                    if (chartReport.topProducts.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("Menu Paling Laris", style = MaterialTheme.typography.titleSmall)
                        Spacer(modifier = Modifier.height(6.dp))
                        chartReport.topProducts.take(5).forEach { prod ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${prod.productName} (${prod.quantitySold}x)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = Formatters.formatRupiah(prod.revenue),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionButton(
    label: String,
    icon: ImageVector,
    primary: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    if (primary) {
        Button(
            onClick = onClick,
            modifier = Modifier.height(48.dp).testTag(tag),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
        ) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(label)
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            modifier = Modifier.height(48.dp).testTag(tag)
        ) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(label)
        }
    }
}
