package com.shreejewellers.app.ui.screens.loans

import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import com.shreejewellers.app.data.entity.AuditLogEntity
import com.shreejewellers.app.data.entity.CustomerEntity
import com.shreejewellers.app.data.entity.JewelleryItemEntity
import com.shreejewellers.app.data.entity.LoanEntity
import com.shreejewellers.app.data.entity.LoanTransactionEntity
import com.shreejewellers.app.data.entity.RecordAttachmentEntity
import java.io.OutputStream
import java.time.Instant
import java.time.ZoneId

object CompleteLoanDossierExporter {
    fun writePdf(
        output: OutputStream,
        businessName: String,
        customer: CustomerEntity,
        loan: LoanEntity,
        jewelleryItems: List<JewelleryItemEntity>,
        transactions: List<LoanTransactionEntity>,
        auditHistory: List<AuditLogEntity>,
        customerAttachments: List<RecordAttachmentEntity>,
        jewelleryAttachments: Map<Long, List<RecordAttachmentEntity>>,
    ) {
        val document = PdfDocument()
        try {
            var y = 0f
            var pageNumber = 1
            var page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNumber).create())
            var canvas = page.canvas
            val title = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(20, 92, 69)
                textSize = 20f
                isFakeBoldText = true
            }
            val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.DKGRAY
                textSize = 12f
            }
            val value = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 13f
            }

            fun newPage() {
                document.finishPage(page)
                pageNumber++
                page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNumber).create())
                canvas = page.canvas
                y = 52f
            }

            fun ensure(lines: Int = 1) {
                if (y + lines * 18f > 790f) newPage()
            }

            fun line(text: String, paint: Paint = value) {
                ensure()
                canvas.drawText(text.take(110), 48f, y, paint)
                y += 18f
            }

            fun sectionHeading(text: String) {
                ensure(2)
                y += 8f
                canvas.drawLine(48f, y - 6f, 547f, y - 6f, title)
                line(text, title)
            }

            y = 62f
            line(businessName, title)
            line("COMPLETE LOAN DOSSIER", title)
            y += 8f
            sectionHeading("Organisation")
            line("Organisation: $businessName")
            sectionHeading("Loan")
            line("Loan reference: ${loan.loanCode}")
            line("Status: ${loan.status}")
            line("Registration: ${dateText(loan.registrationDateEpoch)}")
            line("Disbursement: ${dateText(loan.disbursementDateEpoch)}")
            line("Maturity: ${dateText(loan.maturityDateEpoch)}")
            line("Principal: INR ${loan.principalDecimal}")
            line("Interest rate: ${loan.interestRate}% per 30-day month")
            line("Term: ${loan.durationDays} days")

            sectionHeading("Customer")
            line("Customer ID: CUST-${customer.customerId}")
            line("Name: ${customer.fullName}")
            line("Mobile: ${customer.mobileNumber}")
            customer.alternateMobile?.let { line("Alternate mobile: $it") }
            line("Address: ${customer.address}")
            line("Village / city: ${customer.city}")

            sectionHeading("Jewellery")
            jewelleryItems.forEachIndexed { index, item ->
                ensure(5)
                line("Item ${index + 1}: ${item.description}", value)
                line("${item.metalType} · ${item.netGoldWeight} g net · ${item.purityPercentage ?: "legacy"}% purity")
                item.acceptedValuePaise?.let {
                    line("Original market value: INR ${it / 100}.${"%02d".format(it % 100)}")
                }
                val attachments = jewelleryAttachments[item.itemId].orEmpty()
                attachments.filter { it.mimeType.startsWith("image/") }.forEach { attachment ->
                    drawImage(canvas, attachment.content, y, 547f)
                    y += 150f
                    ensure()
                }
            }

            sectionHeading("Transactions")
            transactions.forEach { transaction ->
                ensure(3)
                line("${transaction.type} · ${transaction.receiptNumber}")
                line("INR ${transaction.amountDecimal} · ${transaction.method} · ${dateText(transaction.paymentDateEpoch)}")
            }

            sectionHeading("Customer documents")
            customerAttachments.forEach { attachment ->
                line("${attachment.displayName} · ${attachment.mimeType}")
                if (attachment.mimeType.startsWith("image/")) {
                    ensure()
                    drawImage(canvas, attachment.content, y, 547f)
                    y += 150f
                }
            }

            sectionHeading("Audit history")
            auditHistory.forEach { entry ->
                ensure(2)
                line("${entry.action} · ${dateText(entry.createdAtEpoch)}")
                line(entry.message, label)
            }

            document.finishPage(page)
            document.writeTo(output)
        } finally {
            document.close()
        }
    }

    private fun drawImage(canvas: android.graphics.Canvas, bytes: ByteArray, top: Float, right: Float) {
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return
        val maxWidth = (right - 48f).coerceAtMost(360f)
        val maxHeight = 140f
        val scale = minOf(maxWidth / bitmap.width, maxHeight / bitmap.height)
        val width = bitmap.width * scale
        val height = bitmap.height * scale
        val dest = Rect(48, top.toInt(), (48f + width).toInt(), (top + height).toInt())
        canvas.drawBitmap(bitmap, null, dest, null)
        bitmap.recycle()
    }

    private fun dateText(epoch: Long): String =
        Instant.ofEpochMilli(epoch).atZone(ZoneId.systemDefault()).toString()
}
