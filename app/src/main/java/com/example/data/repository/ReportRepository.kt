package com.example.data.repository

import com.example.core.common.Formatters
import com.example.core.common.OrderStatus
import com.example.core.common.OrderType
import com.example.core.common.PaymentMethod
import com.example.core.common.PaymentType
import com.example.core.common.ReportBasis
import com.example.core.common.ReportPeriod
import com.example.core.database.ExpenseEntity
import com.example.core.database.OrderWithDetails
import com.example.core.database.PaymentEntity
import java.util.Calendar

data class ProductSalesRow(
    val productId: String,
    val productName: String,
    val quantitySold: Int,
    val revenue: Double,
    val costTotal: Double
)

data class CashierPerformanceRow(
    val cashierId: String,
    val cashierName: String,
    val orderCount: Int,
    val totalSales: Double,
    val paymentsRecorded: Double,
    val cancelCount: Int,
    val refundAmount: Double
)

data class DailyRevenuePoint(
    val label: String,
    val revenue: Double,
    val orderCount: Int
)

data class BusinessReportSummary(
    val startMillis: Long,
    val endMillis: Long,
    val totalOrders: Int,
    val totalItemsSold: Int,
    val omzetBruto: Double,
    val totalDiscount: Double,
    val totalDeliveryFee: Double,
    val totalTax: Double,
    val netRevenue: Double,      // Pendapatan Penjualan (setelah diskon, sebelum atau sesuai aturan bisnis)
    val cashIn: Double,          // Total Pembayaran Valid Masuk
    val totalPiutang: Double,    // Sisa tagihan yang belum terbayar pada pesanan aktif
    val canceledCount: Int,
    val refundedAmount: Double,
    val averageTransaction: Double,
    val hppCost: Double,
    val grossProfit: Double,     // Pendapatan - HPP
    val operatingExpense: Double,
    val netProfit: Double,       // Gross Profit - Biaya Operasional
    val deliveryCount: Int,
    val deliveryRevenue: Double,
    val pickupCount: Int,
    val pickupRevenue: Double,
    val lateOrFailedDeliveryCount: Int,
    val paymentByMethod: Map<String, Double>,
    val dpTotal: Double,
    val pelunasanTotal: Double,
    val topProducts: List<ProductSalesRow>,
    val slowProducts: List<ProductSalesRow>,
    val expenseByCategory: Map<String, Double>,
    val cashierRows: List<CashierPerformanceRow>,
    val newCustomerCount: Int,
    val repeatCustomerCount: Int,
    val revenueSeries: List<DailyRevenuePoint>
)

object ReportCalculator {

    fun computeDateRange(period: ReportPeriod, customStartIso: String = "", customEndIso: String = ""): Pair<Long, Long> {
        val cal = Calendar.getInstance(Formatters.jakartaTimeZone)
        cal.set(Calendar.HOUR_OF_DAY, 23)
        cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59)
        cal.set(Calendar.MILLISECOND, 999)
        val end = cal.timeInMillis

        val startCal = Calendar.getInstance(Formatters.jakartaTimeZone)
        startCal.set(Calendar.HOUR_OF_DAY, 0)
        startCal.set(Calendar.MINUTE, 0)
        startCal.set(Calendar.SECOND, 0)
        startCal.set(Calendar.MILLISECOND, 0)

        return when (period) {
            ReportPeriod.HARIAN -> startCal.timeInMillis to end
            ReportPeriod.MINGGUAN -> {
                startCal.add(Calendar.DAY_OF_YEAR, -6)
                startCal.timeInMillis to end
            }
            ReportPeriod.BULANAN -> {
                startCal.set(Calendar.DAY_OF_MONTH, 1)
                startCal.timeInMillis to end
            }
            ReportPeriod.TAHUNAN -> {
                startCal.set(Calendar.DAY_OF_YEAR, 1)
                startCal.timeInMillis to end
            }
            ReportPeriod.CUSTOM -> {
                val s = Formatters.startOfDayMillis(customStartIso).takeIf { it > 0 } ?: startCal.timeInMillis
                val e = Formatters.endOfDayMillis(customEndIso).takeIf { it < Long.MAX_VALUE } ?: end
                s to e
            }
        }
    }

    fun calculate(
        allOrders: List<OrderWithDetails>,
        allPayments: List<PaymentEntity>,
        allExpenses: List<ExpenseEntity>,
        startMillis: Long,
        endMillis: Long,
        basis: ReportBasis
    ): BusinessReportSummary {
        val periodOrders = allOrders.filter { it.order.orderDate in startMillis..endMillis }
        val canceledOrders = periodOrders.filter { it.order.orderStatus == OrderStatus.DIBATALKAN.name }

        val eligibleOrders = periodOrders.filter { o ->
            val st = o.order.orderStatus
            when (basis) {
                ReportBasis.SELESAI -> st == OrderStatus.SELESAI.name
                ReportBasis.DIKONFIRMASI -> st != OrderStatus.BARU.name &&
                    st != OrderStatus.DIBATALKAN.name &&
                    st != OrderStatus.REFUND.name
            }
        }

        val totalItems = eligibleOrders.sumOf { o -> o.items.sumOf { it.quantity } }
        val omzetBruto = eligibleOrders.sumOf { it.order.subtotal }
        val totalDiscount = eligibleOrders.sumOf { it.order.discount }
        val totalDeliveryFee = eligibleOrders.sumOf { it.order.deliveryFee }
        val totalTax = eligibleOrders.sumOf { it.order.tax }
        val netRevenue = eligibleOrders.sumOf { it.order.total }
        val totalPiutang = periodOrders
            .filter { it.order.orderStatus != OrderStatus.DIBATALKAN.name && it.order.orderStatus != OrderStatus.REFUND.name }
            .sumOf { it.order.remainingAmount }

        val periodPayments = allPayments.filter { it.isValid && it.paymentDate in startMillis..endMillis }
        val cashIn = periodPayments.filter { it.amount > 0 }.sumOf { it.amount }
        val refundedAmount = periodPayments.filter { it.paymentType == PaymentType.REFUND.name }.sumOf { kotlin.math.abs(it.amount) }

        val payByMethod = PaymentMethod.entries.associate { m ->
            m.label to periodPayments.filter { it.paymentMethod == m.name && it.amount > 0 }.sumOf { it.amount }
        }
        val dpTotal = periodPayments.filter { it.paymentType == PaymentType.DP.name }.sumOf { it.amount }
        val pelunasanTotal = periodPayments.filter { it.paymentType == PaymentType.PELUNASAN.name }.sumOf { it.amount }

        val hppCost = eligibleOrders.sumOf { o -> o.items.sumOf { it.costPriceSnapshot * it.quantity } }
        val grossProfit = netRevenue - hppCost

        val periodExpenses = allExpenses.filter {
            it.approvalStatus == "APPROVED" && it.expenseDate in startMillis..endMillis
        }
        val operatingExpense = periodExpenses.sumOf { it.amount }
        val netProfit = grossProfit - operatingExpense
        val expenseByCategory = periodExpenses.groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { it.amount } }

        val deliveryOrders = eligibleOrders.filter { it.order.orderType == OrderType.DELIVERY.name }
        val pickupOrders = eligibleOrders.filter { it.order.orderType == OrderType.PICKUP.name }
        val lateOrFailed = periodOrders.count {
            it.delivery?.deliveryStatus == "GAGAL_DIKIRIM" || it.pickup?.pickupStatus == "TERLAMBAT_DIAMBIL"
        }

        val productRows = eligibleOrders
            .flatMap { it.items }
            .groupBy { it.productId to it.productNameSnapshot }
            .map { (key, items) ->
                ProductSalesRow(
                    productId = key.first,
                    productName = key.second,
                    quantitySold = items.sumOf { it.quantity },
                    revenue = items.sumOf { it.subtotal },
                    costTotal = items.sumOf { it.costPriceSnapshot * it.quantity }
                )
            }
        val topProducts = productRows.sortedByDescending { it.quantitySold }
        val slowProducts = productRows.sortedBy { it.quantitySold }

        val cashierRows = periodOrders.groupBy { it.order.cashierId to it.order.cashierNameSnapshot }
            .map { (key, list) ->
                val cPayments = periodPayments.filter { it.recordedBy == key.first }
                CashierPerformanceRow(
                    cashierId = key.first,
                    cashierName = key.second,
                    orderCount = list.size,
                    totalSales = list.filter { it.order.orderStatus != OrderStatus.DIBATALKAN.name }.sumOf { it.order.total },
                    paymentsRecorded = cPayments.filter { it.amount > 0 }.sumOf { it.amount },
                    cancelCount = list.count { it.order.orderStatus == OrderStatus.DIBATALKAN.name },
                    refundAmount = cPayments.filter { it.paymentType == PaymentType.REFUND.name }.sumOf { kotlin.math.abs(it.amount) }
                )
            }

        val customerOrderCountsBefore = allOrders
            .filter { it.order.orderDate < startMillis && it.order.orderStatus != OrderStatus.DIBATALKAN.name }
            .map { it.order.customerId }
            .toSet()
        val periodCustomerIds = eligibleOrders.map { it.order.customerId }.toSet()
        val repeatCust = periodCustomerIds.count { it in customerOrderCountsBefore }
        val newCust = periodCustomerIds.size - repeatCust

        val series = eligibleOrders
            .groupBy { Formatters.formatDateDdMmYyyy(it.order.orderDate).take(5) } // dd-MM
            .map { (label, list) ->
                DailyRevenuePoint(
                    label = label,
                    revenue = list.sumOf { it.order.total },
                    orderCount = list.size
                )
            }

        val avgTx = if (eligibleOrders.isNotEmpty()) netRevenue / eligibleOrders.size else 0.0

        return BusinessReportSummary(
            startMillis = startMillis,
            endMillis = endMillis,
            totalOrders = eligibleOrders.size,
            totalItemsSold = totalItems,
            omzetBruto = omzetBruto,
            totalDiscount = totalDiscount,
            totalDeliveryFee = totalDeliveryFee,
            totalTax = totalTax,
            netRevenue = netRevenue,
            cashIn = cashIn,
            totalPiutang = totalPiutang,
            canceledCount = canceledOrders.size,
            refundedAmount = refundedAmount,
            averageTransaction = avgTx,
            hppCost = hppCost,
            grossProfit = grossProfit,
            operatingExpense = operatingExpense,
            netProfit = netProfit,
            deliveryCount = deliveryOrders.size,
            deliveryRevenue = deliveryOrders.sumOf { it.order.total },
            pickupCount = pickupOrders.size,
            pickupRevenue = pickupOrders.sumOf { it.order.total },
            lateOrFailedDeliveryCount = lateOrFailed,
            paymentByMethod = payByMethod,
            dpTotal = dpTotal,
            pelunasanTotal = pelunasanTotal,
            topProducts = topProducts,
            slowProducts = slowProducts,
            expenseByCategory = expenseByCategory,
            cashierRows = cashierRows,
            newCustomerCount = newCust,
            repeatCustomerCount = repeatCust,
            revenueSeries = series
        )
    }
}
