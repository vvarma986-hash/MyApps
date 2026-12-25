package com.shreejewellers.app.ui.screens.loans

import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.shreejewellers.app.data.entity.LoanTransactionEntity
import java.io.OutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object ReceiptExporter {
    fun writePdf(
        output: OutputStream,
        customerName: String,
        customerMobile: String,
        loanCode: String,
        transaction: LoanTransactionEntity,
        businessName: String,
    ) {
        val document = PdfDocument()
        try {
            val page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
            val canvas = page.canvas
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(7, 27, 46)
                textSize = 23f
                typeface = android.graphics.Typeface.create(
                    android.graphics.Typeface.DEFAULT,
                    android.graphics.Typeface.BOLD,
                )
            }
            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.DKGRAY
                textSize = 14f
            }
            val valuePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 16f
            }
            val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(180, 143, 63)
                strokeWidth = 2f
            }

            canvas.drawText(businessName.uppercase(Locale.ROOT), 48f, 64f, titlePaint)
            val isDisbursement = transaction.type == "DISBURSEMENT"
            canvas.drawText(
                if (isDisbursement) "LOAN DISBURSEMENT RECEIPT" else "PAYMENT RECEIPT",
                48f,
                105f,
                valuePaint,
            )
            canvas.drawLine(48f, 124f, 547f, 124f, goldPaint)

            var y = 164f
            fun field(label: String, value: String) {
                canvas.drawText(label, 48f, y, labelPaint)
                val layout = StaticLayout.Builder.obtain(value, 0, value.length, valuePaint, 290)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .build()
                canvas.save()
                canvas.translate(245f, y - 14f)
                layout.draw(canvas)
                canvas.restore()
                y += maxOf(42f, layout.height + 12f)
            }

            field("Receipt number", transaction.receiptNumber)
            field(
                "Date",
                Instant.ofEpochMilli(transaction.paymentDateEpoch)
                    .atZone(ZoneId.systemDefault())
                    .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.ROOT)),
            )
            field("Customer", customerName)
            field("Mobile", customerMobile)
            field("Loan number", loanCode)
            field("Payment type", transaction.type.replace('_', ' '))
            field("Payment method", transaction.method.replace('_', ' '))
            field(
                if (isDisbursement) "Amount disbursed" else "Amount received",
                "INR ${String.format(Locale.ROOT, "%,.2f", transaction.amountDecimal.toDouble())}",
            )
            canvas.drawLine(48f, y + 8f, 547f, y + 8f, goldPaint)
            canvas.drawText("Generated from $businessName Gold Loan Manager.", 48f, y + 42f, labelPaint)
            canvas.drawText("Keep this receipt with your business records.", 48f, y + 66f, labelPaint)

            document.finishPage(page)
            document.writeTo(output)
        } finally {
            document.close()
        }
    }
}
