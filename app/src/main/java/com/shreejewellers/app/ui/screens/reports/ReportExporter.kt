package com.shreejewellers.app.ui.screens.reports

import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.shreejewellers.app.data.dao.LedgerReportRow
import java.io.OutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object ReportExporter {
    private val dateTimeFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.ROOT)

    fun writeCsv(
        output: OutputStream,
        startDate: LocalDate,
        endDate: LocalDate,
        rows: List<LedgerReportRow>,
        summary: LedgerReportSummary,
    ) {
        output.bufferedWriter(Charsets.UTF_8).use { writer ->
            writer.appendLine("Report period,${csvField("$startDate through $endDate")}")
            writer.appendLine()
            writer.appendLine("Date,Customer,Loan,Type,Amount,Method,Receipt,Remarks")
            rows.forEach { row ->
                writer.appendLine(
                    listOf(
                        dateTime(row.paymentDateEpoch),
                        row.customerName,
                        row.loanCode,
                        row.type,
                        amount(row.amountDecimal),
                        row.method,
                        row.receiptNumber,
                        row.remarks.orEmpty(),
                    ).joinToString(",") { csvField(it) },
                )
            }
            writer.appendLine()
            writer.appendLine("Reconciliation,Amount")
            writer.appendLine("Disbursed,${amount(summary.disbursed.toDouble())}")
            writer.appendLine("Principal collected (net of reversals),${amount(summary.principalCollected.toDouble())}")
            writer.appendLine("Interest collected (net of reversals),${amount(summary.interestCollected.toDouble())}")
        }
    }

    fun writePdf(
        output: OutputStream,
        startDate: LocalDate,
        endDate: LocalDate,
        rows: List<LedgerReportRow>,
        summary: LedgerReportSummary,
        businessName: String,
    ) {
        val document = PdfDocument()
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 10f
        }
        val titlePaint = TextPaint(bodyPaint).apply {
            textSize = 16f
            isFakeBoldText = true
        }
        val sectionPaint = TextPaint(bodyPaint).apply { isFakeBoldText = true }
        var pageNumber = 0
        var page: PdfDocument.Page? = null
        var canvas: android.graphics.Canvas? = null
        var y = 40f

        fun finishPage() {
            page?.let(document::finishPage)
            page = null
            canvas = null
        }

        fun startPage() {
            pageNumber += 1
            page = document.startPage(
                PdfDocument.PageInfo.Builder(595, 842, pageNumber).create(),
            )
            canvas = page?.canvas
            y = 40f
        }

        fun addLine(text: String, paint: TextPaint) {
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, 515)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .build()
            if (page == null || y + layout.height > 800f) {
                finishPage()
                startPage()
            }
            val currentCanvas = checkNotNull(canvas)
            currentCanvas.save()
            currentCanvas.translate(40f, y)
            layout.draw(currentCanvas)
            currentCanvas.restore()
            y += layout.height + 7f
        }

        try {
            addLine("$businessName - Ledger report", titlePaint)
            addLine("Period: $startDate to $endDate", bodyPaint)
            addLine("Disbursed: ${amount(summary.disbursed.toDouble())}", bodyPaint)
            addLine("Principal collected, net: ${amount(summary.principalCollected.toDouble())}", bodyPaint)
            addLine("Interest collected, net: ${amount(summary.interestCollected.toDouble())}", bodyPaint)
            addLine("Operational summary only; verify totals. Not an accounting or statutory report.", bodyPaint)
            addLine("Transactions", sectionPaint)
            rows.forEach { row ->
                val type = if (row.type == "REVERSAL") {
                    "REVERSAL of ${row.reversalTargetType ?: "unknown entry"}"
                } else {
                    row.type
                }
                addLine(
                    "${dateTime(row.paymentDateEpoch)} | ${row.customerName} | ${row.loanCode} | " +
                        "$type | ${amount(row.amountDecimal)} | ${row.receiptNumber}",
                    bodyPaint,
                )
            }
            finishPage()
            document.writeTo(output)
        } finally {
            finishPage()
            document.close()
        }
    }

    private fun dateTime(epochMillis: Long): String =
        Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(dateTimeFormat)

    private fun amount(value: Double): String = String.format(Locale.ROOT, "%.2f", value)

    private fun amount(value: java.math.BigDecimal): String = value.setScale(2).toPlainString()

    private fun csvField(value: String): String =
        "\"" + value.replace("\"", "\"\"") + "\""
}
