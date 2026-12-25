package com.shreejewellers.app

import com.shreejewellers.app.util.JewelleryValuationCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class JewelleryValuationTest {
    @Test
    fun goldValuationUsesPurityAndConfiguredMaximumPercent() {
        val result = JewelleryValuationCalculator.calculate(
            metalType = "GOLD",
            netWeightGrams = BigDecimal("10"),
            purity = 18,
            ratePerGram = BigDecimal("10000"),
            maximumValuationPercent = BigDecimal("75"),
        )
        assertEquals(5_625_000L, result.calculatedValuePaise)
        assertEquals(result.calculatedValuePaise, result.acceptedValuePaise)
    }

    @Test
    fun silverValuationUsesSeparateRateAndPurityScale() {
        val result = JewelleryValuationCalculator.calculate(
            metalType = "SILVER",
            netWeightGrams = BigDecimal("10"),
            purity = 925,
            ratePerGram = BigDecimal("100"),
            maximumValuationPercent = BigDecimal("75"),
        )
        assertEquals(69_375L, result.calculatedValuePaise)
    }

    @Test
    fun manualAdjustmentChangesAcceptedValueWithoutChangingCalculatedSnapshot() {
        val result = JewelleryValuationCalculator.calculate(
            metalType = "GOLD",
            netWeightGrams = BigDecimal("10"),
            purity = 24,
            ratePerGram = BigDecimal("1000"),
            maximumValuationPercent = BigDecimal("80"),
            manualAdjustment = BigDecimal("-500"),
        )
        assertEquals(800_000L, result.calculatedValuePaise)
        assertEquals(-50_000L, result.manualAdjustmentPaise)
        assertEquals(750_000L, result.acceptedValuePaise)
    }

    @Test
    fun missingOrZeroValuationDoesNotProduceRiskPercentage() {
        assertNull(JewelleryValuationCalculator.riskPercentage(BigDecimal("100"), BigDecimal.ZERO))
    }
}
