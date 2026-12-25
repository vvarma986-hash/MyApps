package com.shreejewellers.app.util

import com.shreejewellers.app.data.entity.LoanTransactionEntity
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.max

data class LoanBalance(
    val principalOutstanding: BigDecimal,
    val unpaidInterest: BigDecimal,
) {
    val totalExposure: BigDecimal
        get() = principalOutstanding.add(unpaidInterest).setScale(2, RoundingMode.HALF_UP)
}

object FinancialCalculator {
    private val cents = BigDecimal("0.01")

    fun calculateSimpleInterest(principal: Double, annualRate: Double, days: Int): Double {
        require(principal.isFinite() && principal >= 0.0) { "Principal must be a non-negative finite amount." }
        require(annualRate.isFinite() && annualRate >= 0.0) { "Rate must be a non-negative finite percentage." }
        require(days >= 0) { "Days cannot be negative." }
        return BigDecimal.valueOf(principal)
            .multiply(BigDecimal.valueOf(annualRate))
            .multiply(BigDecimal.valueOf(days.toLong()))
            .divide(BigDecimal("36500"), 2, RoundingMode.HALF_UP)
            .toDouble()
    }

    fun calculateGoldValue(netGoldWeightGrams: Double, purity: Int, ratePerGram: Double): Double {
        require(netGoldWeightGrams.isFinite() && netGoldWeightGrams >= 0.0)
        require(purity in 1..24)
        require(ratePerGram.isFinite() && ratePerGram >= 0.0)
        val fineGoldWeight = netGoldWeightGrams * purity / 24.0
        return BigDecimal.valueOf(fineGoldWeight)
            .multiply(BigDecimal.valueOf(ratePerGram))
            .setScale(2, RoundingMode.HALF_UP)
            .toDouble()
    }

    fun loanExposure(principalOutstanding: Double, accruedInterest: Double, charges: Double = 0.0): Double {
        require(listOf(principalOutstanding, accruedInterest, charges).all { it.isFinite() && it >= 0.0 })
        return principalOutstanding + accruedInterest + charges
    }

    fun riskPercentage(exposure: Double, collateralValue: Double): Double {
        require(exposure.isFinite() && exposure >= 0.0)
        require(collateralValue.isFinite() && collateralValue >= 0.0)
        if (collateralValue <= 0.0) return 100.0
        return max(0.0, (exposure / collateralValue) * 100.0)
    }

    fun calculateLoanBalance(
        originalPrincipal: Double,
        annualRatePercent: Double,
        disbursementDateEpochMillis: Long,
        asOfEpochMillis: Long,
        transactions: List<LoanTransactionEntity>,
    ): LoanBalance {
        require(originalPrincipal.isFinite() && originalPrincipal > 0.0)
        require(annualRatePercent.isFinite() && annualRatePercent >= 0.0)
        require(asOfEpochMillis >= disbursementDateEpochMillis)

        var principal = BigDecimal.valueOf(originalPrincipal).setScale(2, RoundingMode.HALF_UP)
        var interest = BigDecimal.ZERO.setScale(2)
        var cursor = utcDate(disbursementDateEpochMillis)
        val endDate = utcDate(asOfEpochMillis)
        val byId = transactions.associateBy { it.transactionId }
        val ordered = transactions
            .asSequence()
            .filter {
                it.type == "PRINCIPAL_PAYMENT" ||
                    it.type == "INTEREST_PAYMENT" ||
                    (it.type == "REVERSAL" && it.reversalOfTransactionId != null)
            }
            .sortedWith(compareBy<LoanTransactionEntity> { utcDate(it.paymentDateEpoch) }.thenBy { it.transactionId })

        for (transaction in ordered) {
            val eventDate = utcDate(transaction.paymentDateEpoch)
            if (eventDate > endDate) break
            if (eventDate < cursor) continue
            interest = accrue(principal, interest, annualRatePercent, cursor, eventDate)
            cursor = eventDate

            val amount = BigDecimal.valueOf(transaction.amount).setScale(2, RoundingMode.HALF_UP)
            val effectiveType = if (transaction.type == "REVERSAL") {
                checkNotNull(byId[transaction.reversalOfTransactionId]?.type) {
                    "A ledger reversal references a missing transaction."
                }
            } else {
                transaction.type
            }
            val adjustment = if (transaction.type == "REVERSAL") -amount else amount
            when (effectiveType) {
                "INTEREST_PAYMENT" -> interest = interest.subtract(adjustment).max(BigDecimal.ZERO).setScale(2)
                "PRINCIPAL_PAYMENT" -> principal = principal.subtract(adjustment).max(BigDecimal.ZERO).setScale(2)
            }
        }

        interest = accrue(principal, interest, annualRatePercent, cursor, endDate)
        return LoanBalance(principal, interest)
    }

    private fun accrue(
        principal: BigDecimal,
        accrued: BigDecimal,
        annualRatePercent: Double,
        from: LocalDate,
        to: LocalDate,
    ): BigDecimal {
        val days = java.time.temporal.ChronoUnit.DAYS.between(from, to)
        if (days <= 0 || principal.signum() == 0 || annualRatePercent == 0.0) return accrued
        val interval = principal
            .multiply(BigDecimal.valueOf(annualRatePercent))
            .multiply(BigDecimal.valueOf(days))
            .divide(BigDecimal("36500"), 2, RoundingMode.HALF_UP)
        return accrued.add(interval).setScale(2, RoundingMode.HALF_UP)
    }

    private fun utcDate(epochMillis: Long): LocalDate =
        Instant.ofEpochMilli(epochMillis).atZone(ZoneOffset.UTC).toLocalDate()
}
