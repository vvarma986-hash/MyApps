package com.shreejewellers.app.util

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

enum class JewelleryMetal {
    GOLD,
    SILVER,
}

data class CurrentMarketJewelleryItem(
    val metal: JewelleryMetal,
    val netWeightGrams: BigDecimal,
    /** Purity expressed as a percentage from 0 to 100, independent of legacy storage formats. */
    val purityPercent: BigDecimal,
) {
    init {
        require(netWeightGrams.signum() >= 0) { "Net weight cannot be negative." }
        require(purityPercent >= BigDecimal.ZERO && purityPercent <= HUNDRED) {
            "Purity percentage must be between 0 and 100."
        }
    }

    private companion object {
        val HUNDRED = BigDecimal("100")
    }
}

/** Rates are rupees per gram of pure metal, not purity-adjusted jewellery rates. */
data class CurrentPureMetalRates(
    val goldPerGram: BigDecimal?,
    val silverPerGram: BigDecimal?,
) {
    init {
        require(goldPerGram == null || goldPerGram.signum() >= 0) {
            "Gold rate cannot be negative."
        }
        require(silverPerGram == null || silverPerGram.signum() >= 0) {
            "Silver rate cannot be negative."
        }
    }

    internal fun rateFor(metal: JewelleryMetal): BigDecimal? = when (metal) {
        JewelleryMetal.GOLD -> goldPerGram
        JewelleryMetal.SILVER -> silverPerGram
    }
}

data class LoanRiskThresholds(
    val yellowPercent: BigDecimal = BigDecimal("75"),
    val redPercent: BigDecimal = BigDecimal("90"),
    val criticalPercent: BigDecimal = BigDecimal("100"),
) {
    init {
        require(yellowPercent.signum() >= 0) { "Yellow threshold cannot be negative." }
        require(yellowPercent < redPercent) { "Yellow threshold must be below red threshold." }
        require(redPercent <= criticalPercent) {
            "Red threshold cannot exceed critical threshold."
        }
    }
}

data class CurrentMarketLoanRiskInput(
    val items: List<CurrentMarketJewelleryItem>,
    val rates: CurrentPureMetalRates,
    val remainingPrincipalPaise: Long,
    val accruedUnpaidInterestPaise: Long,
    val maturityDate: LocalDate,
    val asOfDate: LocalDate,
    val thresholds: LoanRiskThresholds = LoanRiskThresholds(),
) {
    init {
        require(remainingPrincipalPaise >= 0) { "Remaining principal cannot be negative." }
        require(accruedUnpaidInterestPaise >= 0) {
            "Accrued unpaid interest cannot be negative."
        }
    }
}

enum class LoanRiskLevel {
    NORMAL,
    YELLOW,
    RED,
    CRITICAL,
    VALUATION_REQUIRED,
}

enum class LoanRiskReason {
    EXPOSURE_AT_YELLOW_THRESHOLD,
    EXPOSURE_AT_RED_THRESHOLD,
    EXPOSURE_AT_CRITICAL_THRESHOLD,
    MATURITY_DATE_REACHED,
    VALUATION_REQUIRED,
}

data class CurrentMarketLoanRiskResult(
    val level: LoanRiskLevel,
    val reasons: List<LoanRiskReason>,
    val valuationRequired: Boolean,
    val currentMarketValuePaise: Long?,
    val totalExposurePaise: Long,
    val exposurePercent: BigDecimal?,
)

object CurrentMarketLoanRiskCalculator {
    private val hundred = BigDecimal("100")
    private val paisePerRupee = BigDecimal("100")

    fun evaluate(input: CurrentMarketLoanRiskInput): CurrentMarketLoanRiskResult {
        val totalExposurePaise = Math.addExact(
            input.remainingPrincipalPaise,
            input.accruedUnpaidInterestPaise,
        )
        val marketValuePaise = currentMarketValuePaise(input.items, input.rates)
        val valuationRequired = marketValuePaise == null || marketValuePaise == 0L
        val exposurePercent = marketValuePaise
            ?.takeIf { it > 0L }
            ?.let { exposurePercentage(totalExposurePaise, it) }
        val reachedCritical = marketValuePaise != null && marketValuePaise > 0L &&
            isAtLeast(totalExposurePaise, marketValuePaise, input.thresholds.criticalPercent)
        val reachedRed = marketValuePaise != null && marketValuePaise > 0L &&
            isAtLeast(totalExposurePaise, marketValuePaise, input.thresholds.redPercent)
        val reachedYellow = marketValuePaise != null && marketValuePaise > 0L &&
            isAtLeast(totalExposurePaise, marketValuePaise, input.thresholds.yellowPercent)
        val maturityReached = input.asOfDate >= input.maturityDate

        val reasons = buildList {
            when {
                reachedCritical -> add(LoanRiskReason.EXPOSURE_AT_CRITICAL_THRESHOLD)
                reachedRed -> add(LoanRiskReason.EXPOSURE_AT_RED_THRESHOLD)
                reachedYellow -> add(LoanRiskReason.EXPOSURE_AT_YELLOW_THRESHOLD)
            }
            if (maturityReached) add(LoanRiskReason.MATURITY_DATE_REACHED)
            if (valuationRequired) add(LoanRiskReason.VALUATION_REQUIRED)
        }
        val level = when {
            reachedCritical -> LoanRiskLevel.CRITICAL
            reachedRed || maturityReached -> LoanRiskLevel.RED
            reachedYellow -> LoanRiskLevel.YELLOW
            valuationRequired -> LoanRiskLevel.VALUATION_REQUIRED
            else -> LoanRiskLevel.NORMAL
        }

        return CurrentMarketLoanRiskResult(
            level = level,
            reasons = reasons,
            valuationRequired = valuationRequired,
            currentMarketValuePaise = marketValuePaise,
            totalExposurePaise = totalExposurePaise,
            exposurePercent = exposurePercent,
        )
    }

    private fun currentMarketValuePaise(
        items: List<CurrentMarketJewelleryItem>,
        rates: CurrentPureMetalRates,
    ): Long? {
        if (items.isEmpty()) return null
        var totalRupees = BigDecimal.ZERO
        for (item in items) {
            val pureRate = rates.rateFor(item.metal) ?: return null
            totalRupees = totalRupees.add(
                item.netWeightGrams
                    .multiply(pureRate)
                    .multiply(item.purityPercent)
                    .divide(hundred),
            )
        }
        return totalRupees.setScale(2, RoundingMode.HALF_UP)
            .multiply(paisePerRupee)
            .longValueExact()
    }

    private fun exposurePercentage(exposurePaise: Long, marketValuePaise: Long): BigDecimal =
        BigDecimal.valueOf(exposurePaise)
            .multiply(hundred)
            .divide(BigDecimal.valueOf(marketValuePaise), 2, RoundingMode.HALF_UP)

    private fun isAtLeast(exposurePaise: Long, marketValuePaise: Long, threshold: BigDecimal): Boolean =
        BigDecimal.valueOf(exposurePaise).multiply(hundred) >=
            BigDecimal.valueOf(marketValuePaise).multiply(threshold)
}
