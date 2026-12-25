package com.shreejewellers.app.util

import java.math.BigDecimal
import java.math.RoundingMode

data class JewelleryValuation(
    val calculatedValuePaise: Long,
    val manualAdjustmentPaise: Long,
    val acceptedValuePaise: Long,
) {
    val calculatedValue: BigDecimal
        get() = BigDecimal.valueOf(calculatedValuePaise, 2)

    val manualAdjustment: BigDecimal
        get() = BigDecimal.valueOf(manualAdjustmentPaise, 2)

    val acceptedValue: BigDecimal
        get() = BigDecimal.valueOf(acceptedValuePaise, 2)
}

data class JewelleryMarketValuation(
    val marketValuePaise: Long,
    val eligibleAmountPaise: Long,
) {
    val marketValue: BigDecimal get() = BigDecimal.valueOf(marketValuePaise, 2)
    val eligibleAmount: BigDecimal get() = BigDecimal.valueOf(eligibleAmountPaise, 2)
}

object JewelleryValuationCalculator {
    private val paisePerRupee = BigDecimal("100")

    fun calculate(
        metalType: String,
        netWeightGrams: BigDecimal,
        purity: Int,
        ratePerGram: BigDecimal,
        maximumValuationPercent: BigDecimal,
        manualAdjustment: BigDecimal = BigDecimal.ZERO,
    ): JewelleryValuation {
        require(metalType == "GOLD" || metalType == "SILVER") { "Choose gold or silver." }
        require(netWeightGrams.signum() > 0) { "Net weight must be greater than zero." }
        require(ratePerGram.signum() >= 0) { "Rate per gram cannot be negative." }
        require(maximumValuationPercent >= BigDecimal.ZERO &&
            maximumValuationPercent <= BigDecimal("100")
        ) { "Valuation percentage must be between 0 and 100." }
        require(manualAdjustment.abs() <= BigDecimal("1000000000")) {
            "Manual adjustment is outside the supported range."
        }
        val purityDenominator = when (metalType) {
            "GOLD" -> 24
            else -> 1000
        }
        require(purity in 1..purityDenominator) {
            "Purity is invalid for the selected metal."
        }

        val calculated = netWeightGrams
            .multiply(BigDecimal.valueOf(purity.toLong()))
            .multiply(ratePerGram)
            .multiply(maximumValuationPercent)
            .divide(
                BigDecimal.valueOf(purityDenominator.toLong())
                    .multiply(BigDecimal("100")),
                2,
                RoundingMode.HALF_UP,
            )
        val accepted = calculated.add(manualAdjustment).setScale(2, RoundingMode.HALF_UP)
        require(accepted.signum() >= 0) { "Accepted valuation cannot be negative." }
        return JewelleryValuation(
            calculatedValuePaise = calculated.multiply(paisePerRupee).longValueExact(),
            manualAdjustmentPaise = manualAdjustment.setScale(2, RoundingMode.HALF_UP)
                .multiply(paisePerRupee).longValueExact(),
            acceptedValuePaise = accepted.multiply(paisePerRupee).longValueExact(),
        )
    }

    fun riskPercentage(exposure: BigDecimal, currentValuation: BigDecimal): BigDecimal? {
        require(exposure.signum() >= 0) { "Exposure cannot be negative." }
        if (currentValuation.signum() <= 0) return null
        return exposure.multiply(BigDecimal("100"))
            .divide(currentValuation, 2, RoundingMode.HALF_UP)
    }

    fun calculateMarketValue(
        netWeightGrams: BigDecimal,
        purityPercent: BigDecimal,
        pureMetalRatePerGram: BigDecimal,
        eligibilityPercent: BigDecimal,
    ): JewelleryMarketValuation {
        require(netWeightGrams.signum() > 0) { "Net weight must be greater than zero." }
        require(purityPercent > BigDecimal.ZERO && purityPercent <= BigDecimal("100")) {
            "Purity must be greater than 0 and no more than 100 percent."
        }
        require(pureMetalRatePerGram.signum() > 0) { "Current metal rate must be greater than zero." }
        require(eligibilityPercent >= BigDecimal.ZERO && eligibilityPercent <= BigDecimal("100")) {
            "Loan eligibility must be between 0 and 100 percent."
        }
        val marketValue = netWeightGrams
            .multiply(purityPercent)
            .divide(BigDecimal("100"), 12, RoundingMode.HALF_UP)
            .multiply(pureMetalRatePerGram)
            .setScale(2, RoundingMode.HALF_UP)
        val eligibleAmount = marketValue.multiply(eligibilityPercent)
            .divide(BigDecimal("100"), 2, RoundingMode.HALF_UP)
        return JewelleryMarketValuation(
            marketValuePaise = marketValue.movePointRight(2).longValueExact(),
            eligibleAmountPaise = eligibleAmount.movePointRight(2).longValueExact(),
        )
    }

    fun legacyPurityPercentage(metalType: String, purity: Int): BigDecimal {
        val denominator = when (metalType) {
            "GOLD" -> 24
            "SILVER" -> 1000
            else -> throw IllegalArgumentException("Choose gold or silver.")
        }
        require(purity in 1..denominator) { "Legacy purity is invalid for this metal." }
        return BigDecimal.valueOf(purity.toLong())
            .multiply(BigDecimal("100"))
            .divide(BigDecimal.valueOf(denominator.toLong()), 4, RoundingMode.HALF_UP)
            .stripTrailingZeros()
    }
}
