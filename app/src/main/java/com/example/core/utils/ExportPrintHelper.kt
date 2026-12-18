package com.example.core.utils

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.R
import com.example.core.common.Formatters
import com.example.core.common.OrderStatus
import com.example.core.common.OrderType
import com.example.core.common.PaymentStatus
import com.example.core.common.ReceiptFormat
import com.example.core.database.BusinessSettingsEntity
import com.example.core.database.OrderWithDetails
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object ExportPrintHelper {

    private fun exportsDir(context: Context): File {
        return File(context.cacheDir, "exports").apply { mkdirs() }
    }

    fun generateReceiptPdf(
        context: Context,
        orderWithDetails: OrderWithDetails,
        settings: BusinessSettingsEntity,
        format: ReceiptFormat
    ): Result<File> = runCatching {
        val order = orderWithDetails.order
        val pageWidth = when (format) {
            ReceiptFormat.A4 -> 595
            ReceiptFormat.THERMAL_80 -> 226
            ReceiptFormat.THERMAL_58 -> 164
        }
        val estimatedLines = 24 + orderWithDetails.items.size * 2 + 8
        val pageHeight = when (format) {
            ReceiptFormat.A4 -> 842
            ReceiptFormat.THERMAL_80 -> maxOf(420, estimatedLines * 14 + 90)
            ReceiptFormat.THERMAL_58 -> maxOf(400, estimatedLines * 12 + 80)
        }
        val margin = if (format == ReceiptFormat.A4) 32f else 8f
        val baseFont = when (format) {
            ReceiptFormat.A4 -> 10.5f
            ReceiptFormat.THERMAL_80 -> 8f
            ReceiptFormat.THERMAL_58 -> 6.8f
        }

        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        val titlePaint = Paint().apply {
            color = Color.parseColor(settings.primaryColorHex.ifBlank { "#820E12" })
            textSize = baseFont + 4f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val boldPaint = Paint().apply {
            color = Color.BLACK
            textSize = baseFont
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val normalPaint = Paint().apply {
            color = Color.DKGRAY
            textSize = baseFont
        }
        val rightPaint = Paint().apply {
            color = Color.BLACK
            textSize = baseFont
            textAlign = Paint.Align.RIGHT
        }
        val linePaint = Paint().apply {
            color = Color.LTGRAY
            strokeWidth = 1f
        }

        var y = margin + 8f
        val centerX = pageWidth / 2f

        // Logo
        val logoSize = if (format == ReceiptFormat.A4) 48 else 32
        val bitmap = BitmapFactory.decodeResource(context.resources, R.drawable.brand_logo_dbj)
        if (bitmap != null) {
            val left = (centerX - logoSize / 2f).toInt()
            val top = y.toInt()
            canvas.drawBitmap(bitmap, null, Rect(left, top, left + logoSize, top + logoSize), null)
            y += logoSize + 10f
        }

        canvas.drawText(settings.businessName.uppercase(), centerX, y, titlePaint)
        y += baseFont + 4f
        normalPaint.textAlign = Paint.Align.CENTER
        canvas.drawText(settings.address, centerX, y, normalPaint)
        y += baseFont + 2f
        canvas.drawText("WhatsApp: ${settings.whatsapp}", centerX, y, normalPaint)
        normalPaint.textAlign = Paint.Align.LEFT
        y += 10f
        canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
        y += baseFont + 6f

        canvas.drawText("No: ${order.orderNumber}", margin, y, boldPaint)
        y += baseFont + 4f
        canvas.drawText("Tgl Pesan: ${Formatters.formatDateTime(order.orderDate)}", margin, y, normalPaint)
        y += baseFont + 3f
        canvas.drawText(
            "Jadwal: ${Formatters.isoToDisplayDate(order.scheduledDate)} ${order.scheduledTime}",
            margin,
            y,
            normalPaint
        )
        y += baseFont + 3f
        canvas.drawText("Pelanggan: ${order.customerNameSnapshot} (${order.customerWhatsappSnapshot})", margin, y, normalPaint)
        y += baseFont + 3f
        val typeLabel = runCatching { OrderType.valueOf(order.orderType).label }.getOrDefault(order.orderType)
        canvas.drawText("Jenis: $typeLabel | Kasir: ${order.cashierNameSnapshot}", margin, y, normalPaint)
        y += 8f
        canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
        y += baseFont + 6f

        orderWithDetails.items.forEach { item ->
            canvas.drawText("${item.productNameSnapshot} (${item.quantity} ${item.unitSnapshot})", margin, y, boldPaint)
            canvas.drawText(Formatters.formatRupiah(item.subtotal), pageWidth - margin, y, rightPaint)
            y += baseFont + 3f
            if (item.notes.isNotBlank()) {
                canvas.drawText("  Cat: ${item.notes}", margin, y, normalPaint)
                y += baseFont + 2f
            }
        }

        y += 4f
        canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
        y += baseFont + 6f

        fun drawSummaryRow(label: String, amount: Double, isBold: Boolean = false) {
            val p = if (isBold) boldPaint else normalPaint
            canvas.drawText(label, margin, y, p)
            rightPaint.typeface = if (isBold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            canvas.drawText(Formatters.formatRupiah(amount), pageWidth - margin, y, rightPaint)
            y += baseFont + 4f
        }

        drawSummaryRow("Subtotal", order.subtotal)
        if (order.discount > 0) drawSummaryRow("Diskon", -order.discount)
        if (order.deliveryFee > 0) drawSummaryRow("Biaya Delivery", order.deliveryFee)
        if (order.tax > 0) drawSummaryRow("Pajak", order.tax)
        drawSummaryRow("TOTAL TAGIHAN", order.total, isBold = true)
        drawSummaryRow("Total Dibayar", order.paidAmount)
        drawSummaryRow("Sisa Pembayaran", order.remainingAmount, isBold = true)

        val payStatus = runCatching { PaymentStatus.valueOf(order.paymentStatus).label }.getOrDefault(order.paymentStatus)
        val ordStatus = runCatching { OrderStatus.valueOf(order.orderStatus).label }.getOrDefault(order.orderStatus)
        y += 4f
        canvas.drawText("Status Bayar: $payStatus | Order: $ordStatus", margin, y, boldPaint)
        y += baseFont + 10f
        canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
        y += baseFont + 6f

        normalPaint.textAlign = Paint.Align.CENTER
        settings.receiptFooter.lines().forEach { line ->
            canvas.drawText(line, centerX, y, normalPaint)
            y += baseFont + 3f
        }

        doc.finishPage(page)
        val file = File(exportsDir(context), "Nota_${order.orderNumber}_${format.name}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        file
    }

    fun generateReportPdf(
        context: Context,
        fileName: String,
        title: String,
        lines: List<String>,
        settings: BusinessSettingsEntity
    ): Result<File> = runCatching {
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 36f
        val titlePaint = Paint().apply {
            color = Color.parseColor(settings.primaryColorHex.ifBlank { "#820E12" })
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
        }
        val bodyPaint = Paint().apply {
            color = Color.DKGRAY
            textSize = 10.5f
        }
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        var y = margin + 10f

        canvas.drawText("${settings.businessName} — $title", margin, y, titlePaint)
        y += 18f
        canvas.drawText("Dicetak: ${Formatters.formatDateTime(System.currentTimeMillis())}", margin, y, bodyPaint)
        y += 20f

        lines.forEach { line ->
            if (y > pageHeight - margin) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = margin + 10f
            }
            canvas.drawText(line, margin, y, bodyPaint)
            y += 15f
        }
        doc.finishPage(page)
        val outFile = File(exportsDir(context), "$fileName.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        outFile
    }

    fun generateCsvFile(
        context: Context,
        fileName: String,
        headers: List<String>,
        rows: List<List<String>>
    ): Result<File> = runCatching {
        val outFile = File(exportsDir(context), "$fileName.csv")
        fun esc(v: String): String = "\"${v.replace("\"", "\"\"")}\""
        val sb = StringBuilder()
        sb.appendLine(headers.joinToString(",") { esc(it) })
        rows.forEach { row ->
            sb.appendLine(row.joinToString(",") { esc(it) })
        }
        outFile.writeText(sb.toString(), Charsets.UTF_8)
        outFile
    }

    fun generateXlsxFile(
        context: Context,
        fileName: String,
        sheetName: String,
        headers: List<String>,
        rows: List<List<String>>
    ): Result<File> = runCatching {
        val outFile = File(exportsDir(context), "$fileName.xlsx")
        val allRows = listOf(headers) + rows
        fun xmlEsc(text: String): String = text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")

        fun colRef(index: Int): String {
            var i = index
            val sb = StringBuilder()
            while (i >= 0) {
                sb.insert(0, ('A' + (i % 26)))
                i = (i / 26) - 1
            }
            return sb.toString()
        }

        val sheetXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
            allRows.forEachIndexed { rIdx, row ->
                val rowNum = rIdx + 1
                append("""<row r="$rowNum">""")
                row.forEachIndexed { cIdx, cellVal ->
                    val ref = "${colRef(cIdx)}$rowNum"
                    val numeric = if (rIdx > 0) cellVal.toDoubleOrNull() else null
                    if (numeric != null && !cellVal.startsWith("0") && !cellVal.contains("-")) {
                        append("""<c r="$ref"><v>$numeric</v></c>""")
                    } else {
                        append("""<c r="$ref" t="inlineStr"><is><t>${xmlEsc(cellVal)}</t></is></c>""")
                    }
                }
                append("</row>")
            }
            append("</sheetData></worksheet>")
        }

        ZipOutputStream(FileOutputStream(outFile)).use { zos ->
            fun put(path: String, content: String) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            put(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""
            )
            put(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
            )
            put(
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets><sheet name="${xmlEsc(sheetName.take(30))}" sheetId="1" r:id="rId1"/></sheets>
</workbook>"""
            )
            put(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
</Relationships>"""
            )
            put("xl/worksheets/sheet1.xml", sheetXml)
        }
        outFile
    }

    fun buildEscPosTextReceipt(
        orderWithDetails: OrderWithDetails,
        settings: BusinessSettingsEntity,
        widthChars: Int = 32
    ): String {
        val order = orderWithDetails.order
        val line = "-".repeat(widthChars)
        return buildString {
            appendLine(settings.businessName.uppercase())
            appendLine(settings.address)
            appendLine("WA: ${settings.whatsapp}")
            appendLine(line)
            appendLine("No: ${order.orderNumber}")
            appendLine("Tgl: ${Formatters.formatDateTime(order.orderDate)}")
            appendLine("Jadwal: ${Formatters.isoToDisplayDate(order.scheduledDate)} ${order.scheduledTime}")
            appendLine("Plg: ${order.customerNameSnapshot}")
            appendLine(line)
            orderWithDetails.items.forEach { item ->
                appendLine("${item.productNameSnapshot}")
                appendLine("  ${item.quantity} x ${Formatters.formatRupiah(item.unitPriceSnapshot)} = ${Formatters.formatRupiah(item.subtotal)}")
            }
            appendLine(line)
            appendLine("Subtotal : ${Formatters.formatRupiah(order.subtotal)}")
            if (order.discount > 0) appendLine("Diskon   : -${Formatters.formatRupiah(order.discount)}")
            if (order.deliveryFee > 0) appendLine("Ongkir   : ${Formatters.formatRupiah(order.deliveryFee)}")
            if (order.tax > 0) appendLine("Pajak    : ${Formatters.formatRupiah(order.tax)}")
            appendLine("TOTAL    : ${Formatters.formatRupiah(order.total)}")
            appendLine("Dibayar  : ${Formatters.formatRupiah(order.paidAmount)}")
            appendLine("Sisa     : ${Formatters.formatRupiah(order.remainingAmount)}")
            appendLine(line)
            appendLine(settings.receiptFooter)
        }
    }

    fun printPdfFile(activity: Activity, pdfFile: File, jobName: String) {
        val printManager = activity.getSystemService(Context.PRINT_SERVICE) as PrintManager
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination?.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, PrintAttributes.Builder().build())
    }

    fun shareFile(context: Context, file: File, mimeType: String, title: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
