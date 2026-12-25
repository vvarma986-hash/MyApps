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

data class PaymentAllocation(
    val interestAmount: BigDecimal,
    val principalAmount: BigDecimal,
) {
    val totalAmount: BigDecimal
        get() = interestAmount.add(principalAmount).setScale(2, RoundingMode.HALF_UP)
}

object FinancialCalculator {
    private val cents = BigDecimal("0.01")
    const val ACTUAL_365_SIMPLE = "DAILY_SIMPLE_ACTUAL_365"
    const val FIXED_30_DAY_MONTH = "FIXED_30_DAY_MONTH"
    private val daysPerMonth = BigDecimal("30")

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

    fun calculateFixed30DayInterest(principal: Double, monthlyRate: Double, elapsedDays: Int): Double {
        require(principal.isFinite() && principal >= 0.0) {
            "Principal must be a non-negative finite amount."
        }
        require(monthlyRate.isFinite() && monthlyRate >= 0.0) {
            "Monthly rate must be a non-negative finite percentage."
        }
        require(elapsedDays >= 0) { "Days cannot be negative." }
        if (elapsedDays == 0) return 0.0
        val chargeableDays = max(30, elapsedDays)
        return BigDecimal.valueOf(principal)
            .multiply(BigDecimal.valueOf(monthlyRate))
            .multiply(BigDecimal.valueOf(chargeableDays.toLong()))
            .divide(daysPerMonth.multiply(BigDecimal("100")), 2, RoundingMode.HALF_UP)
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

    fun allocatePaymentInterestFirst(
        paymentAmount: BigDecimal,
        balance: LoanBalance,
    ): PaymentAllocation {
        val amount = paymentAmount.setScale(2, RoundingMode.HALF_UP)
        require(amount.signum() > 0) { "Payment must be at least ₹0.01." }
        require(amount <= balance.totalExposure) {
            "Payment exceeds the total amount due of ₹${balance.totalExposure}."
        }
        val interest = amount.min(balance.unpaidInterest).setScale(2, RoundingMode.HALF_UP)
        val principal = amount.subtract(interest).setScale(2, RoundingMode.HALF_UP)
        return PaymentAllocation(interestAmount = interest, principalAmount = principal)
    }

    fun calculateLoanBalance(
        originalPrincipal: Double,
        annualRatePercent: Double,
        disbursementDateEpochMillis: Long,
        asOfEpochMillis: Long,
        transactions: List<LoanTransactionEntity>,
        calculationMethod: String = ACTUAL_365_SIMPLE,
        originalPrincipalPaise: Long? = null,
    ): LoanBalance {
        require(originalPrincipal.isFinite() && originalPrincipal > 0.0)
        require(originalPrincipalPaise == null || originalPrincipalPaise > 0L)
        require(annualRatePercent.isFinite() && annualRatePercent >= 0.0)
        require(calculationMethod == ACTUAL_365_SIMPLE || calculationMethod == FIXED_30_DAY_MONTH) {
            "Unsupported loan interest method."
        }
        require(asOfEpochMillis >= disbursementDateEpochMillis)

        var principal = originalPrincipalPaise?.let { BigDecimal.valueOf(it, 2) }
            ?: BigDecimal.valueOf(originalPrincipal).setScale(2, RoundingMode.HALF_UP)
        var interest = BigDecimal.ZERO.setScale(2)
        var cursor = utcDate(disbursementDateEpochMillis)
        val endDate = utcDate(asOfEpochMillis)
        var firstAccrualSegment = true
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
            val days = java.time.temporal.ChronoUnit.DAYS.between(cursor, eventDate)
            interest = accrue(
                principal,
                interest,
                annualRatePercent,
                cursor,
                eventDate,
                calculationMethod,
                firstAccrualSegment,
            )
            if (days > 0) firstAccrualSegment = false
            cursor = eventDate

            val amount = transaction.amountDecimal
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

        interest = accrue(
            principal,
            interest,
            annualRatePercent,
            cursor,
            endDate,
            calculationMethod,
            firstAccrualSegment,
        )
        return LoanBalance(principal, interest)
    }

    private fun accrue(
        principal: BigDecimal,
        accrued: BigDecimal,
        ratePercent: Double,
        from: LocalDate,
        to: LocalDate,
        calculationMethod: String,
        firstAccrualSegment: Boolean,
    ): BigDecimal {
        val days = java.time.temporal.ChronoUnit.DAYS.between(from, to)
        if (days <= 0 || principal.signum() == 0 || ratePercent == 0.0) return accrued
        val interval = when (calculationMethod) {
            FIXED_30_DAY_MONTH -> {
                val chargeableDays = if (firstAccrualSegment) max(30L, days) else days
                principal
                    .multiply(BigDecimal.valueOf(ratePercent))
                    .multiply(BigDecimal.valueOf(chargeableDays))
                    .divide(daysPerMonth.multiply(BigDecimal("100")), 2, RoundingMode.HALF_UP)
            }
            else -> principal
                .multiply(BigDecimal.valueOf(ratePercent))
                .multiply(BigDecimal.valueOf(days))
                .divide(BigDecimal("36500"), 2, RoundingMode.HALF_UP)
        }
        return accrued.add(interval).setScale(2, RoundingMode.HALF_UP)
    }

    private fun utcDate(epochMillis: Long): LocalDate =
        Instant.ofEpochMilli(epochMillis).atZone(ZoneOffset.UTC).toLocalDate()
}
