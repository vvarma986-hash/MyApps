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
}
