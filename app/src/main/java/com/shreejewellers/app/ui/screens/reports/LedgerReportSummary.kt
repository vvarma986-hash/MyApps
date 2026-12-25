package com.shreejewellers.app.ui.screens.reports

import com.shreejewellers.app.data.dao.LedgerReportRow
import java.math.BigDecimal
import java.math.RoundingMode

data class LedgerReportSummary(
    val disbursed: BigDecimal,
    val principalCollected: BigDecimal,
    val interestCollected: BigDecimal,
) {
    companion object {
        fun from(rows: List<LedgerReportRow>): LedgerReportSummary {
            var disbursed = BigDecimal.ZERO
            var principal = BigDecimal.ZERO
            var interest = BigDecimal.ZERO

            rows.forEach { row ->
                val effectiveType = if (row.type == "REVERSAL") row.reversalTargetType else row.type
                val amount = BigDecimal.valueOf(row.amount)
                    .setScale(2, RoundingMode.HALF_UP)
                    .let { if (row.type == "REVERSAL") it.negate() else it }
                when (effectiveType) {
                    "DISBURSEMENT" -> disbursed = disbursed.add(amount)
                    "PRINCIPAL_PAYMENT" -> principal = principal.add(amount)
                    "INTEREST_PAYMENT" -> interest = interest.add(amount)
                }
            }

            return LedgerReportSummary(disbursed, principal, interest)
        }
    }
}
