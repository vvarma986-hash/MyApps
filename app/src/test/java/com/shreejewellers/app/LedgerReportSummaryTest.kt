package com.shreejewellers.app

import com.shreejewellers.app.data.dao.LedgerReportRow
import com.shreejewellers.app.ui.screens.reports.ReportExporter
import com.shreejewellers.app.ui.screens.reports.LedgerReportSummary
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.time.LocalDate

class LedgerReportSummaryTest {
    @Test
    fun reconciliationNettingIncludesPaymentReversals() {
        val summary = LedgerReportSummary.from(
            listOf(
                row(type = "DISBURSEMENT", amount = 10_000.0),
                row(type = "PRINCIPAL_PAYMENT", amount = 1_000.0),
                row(type = "REVERSAL", amount = 250.0, reversalTargetType = "PRINCIPAL_PAYMENT"),
                row(type = "INTEREST_PAYMENT", amount = 120.0),
                row(type = "REVERSAL", amount = 20.0, reversalTargetType = "INTEREST_PAYMENT"),
            ),
        )

        assertEquals(BigDecimal("10000.00"), summary.disbursed)
        assertEquals(BigDecimal("750.00"), summary.principalCollected)
        assertEquals(BigDecimal("100.00"), summary.interestCollected)
    }

    @Test
    fun csvEscapesTextAndIncludesNetReconciliationTotals() {
        val output = ByteArrayOutputStream()
        val entry = row(type = "PRINCIPAL_PAYMENT", amount = 100.0).copy(
            customerName = "Customer, \"A\"",
            remarks = "First line, \"note\"",
        )
        val summary = LedgerReportSummary.from(listOf(entry))

        ReportExporter.writeCsv(
            output,
            LocalDate.parse("2025-01-01"),
            LocalDate.parse("2025-01-31"),
            listOf(entry),
            summary,
        )

        val csv = output.toString(Charsets.UTF_8.name())
        assertTrue(csv.contains("\"Customer, \"\"A\"\"\""))
        assertTrue(csv.contains("\"First line, \"\"note\"\"\""))
        assertTrue(csv.contains("Report period,\"2025-01-01 through 2025-01-31\""))
        assertTrue(csv.contains("Principal collected (net of reversals),100.00"))
    }

    private fun row(
        type: String,
        amount: Double,
        reversalTargetType: String? = null,
    ) = LedgerReportRow(
        transactionId = 1,
        loanId = 1,
        customerId = 1,
        customerName = "Customer",
        loanCode = "SJ-1",
        paymentDateEpoch = 0,
        amount = amount,
        type = type,
        method = "CASH",
        receiptNumber = "R-1",
        remarks = null,
        reversalOfTransactionId = null,
        reversalTargetType = reversalTargetType,
    )
}
