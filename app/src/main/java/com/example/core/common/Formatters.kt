package com.example.core.common

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object Formatters {
    private val idLocale = Locale("id", "ID")
    val jakartaTimeZone: TimeZone = TimeZone.getTimeZone("Asia/Jakarta")

    fun formatRupiah(amount: Double): String {
        val nf = NumberFormat.getNumberInstance(idLocale).apply {
            maximumFractionDigits = 0
            minimumFractionDigits = 0
        }
        val sign = if (amount < 0) "-" else ""
        return "${sign}Rp${nf.format(kotlin.math.abs(amount.toLong()))}"
    }

    fun formatRupiah(amount: Long): String = formatRupiah(amount.toDouble())

    fun formatNumber(value: Double): String {
        val nf = NumberFormat.getNumberInstance(idLocale).apply {
            maximumFractionDigits = 2
            minimumFractionDigits = 0
        }
        return nf.format(value)
    }

    fun formatDateDdMmYyyy(millis: Long): String {
        val sdf = SimpleDateFormat("dd-MM-yyyy", idLocale).apply {
            timeZone = jakartaTimeZone
        }
        return sdf.format(Date(millis))
    }

    fun formatIsoDate(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = jakartaTimeZone
        }
        return sdf.format(Date(millis))
    }

    fun formatTime24(millis: Long): String {
        val sdf = SimpleDateFormat("HH:mm", idLocale).apply {
            timeZone = jakartaTimeZone
        }
        return sdf.format(Date(millis))
    }

    fun formatDateTime(millis: Long): String {
        val sdf = SimpleDateFormat("dd-MM-yyyy HH:mm", idLocale).apply {
            timeZone = jakartaTimeZone
        }
        return sdf.format(Date(millis))
    }

    fun todayIsoDate(): String = formatIsoDate(System.currentTimeMillis())

    fun tomorrowIsoDate(): String {
        val cal = Calendar.getInstance(jakartaTimeZone).apply {
            add(Calendar.DAY_OF_YEAR, 1)
        }
        return formatIsoDate(cal.timeInMillis)
    }

    fun isoToDisplayDate(isoDate: String): String {
        return try {
            val parts = isoDate.split("-")
            if (parts.size == 3) "${parts[2]}-${parts[1]}-${parts[0]}" else isoDate
        } catch (_: Exception) {
            isoDate
        }
    }

    fun startOfDayMillis(isoDate: String): Long {
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = jakartaTimeZone
            }
            sdf.parse(isoDate)?.time ?: 0L
        } catch (_: Exception) {
            0L
        }
    }

    fun endOfDayMillis(isoDate: String): Long {
        val start = startOfDayMillis(isoDate)
        return if (start > 0L) start + 86_399_999L else Long.MAX_VALUE
    }

    fun normalizeWhatsAppNumber(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return when {
            digits.startsWith("62") -> digits
            digits.startsWith("0") -> "62" + digits.drop(1)
            digits.startsWith("8") -> "62$digits"
            else -> digits
        }
    }

    fun orderDateStamp(millis: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyyMMdd", Locale.US).apply {
            timeZone = jakartaTimeZone
        }
        return sdf.format(Date(millis))
    }
}
