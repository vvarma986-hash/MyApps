package com.shreejewellers.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class CurrentMarketLoanRiskTest {
    private val today = LocalDate.of(2026, 12, 25)

    @Test
    fun classifiesExactlyNinetyPercentAsRed() {
        val result = evaluate(
            goldItem(weight = "1", purity = "100"),
            goldRate = "1000",
            principalPaise = 90_000,
        )

        assertEquals(LoanRiskLevel.RED, result.level)
        assertEquals(BigDecimal("90.00"), result.exposurePercent)
        assertEquals(listOf(LoanRiskReason.EXPOSURE_AT_RED_THRESHOLD), result.reasons)
    }

    @Test
    fun classifiesExactlyOneHundredPercentAsCritical() {
        val result = evaluate(
            goldItem(weight = "1", purity = "100"),
            goldRate = "1000",
            principalPaise = 100_000,
        )

        assertEquals(LoanRiskLevel.CRITICAL, result.level)
        assertEquals(listOf(LoanRiskReason.EXPOSURE_AT_CRITICAL_THRESHOLD), result.reasons)
    }

    @Test
    fun exposureAboveCollateralRemainsCriticalAfterMaturityAndCombinesReasons() {
        val result = evaluate(
            goldItem(weight = "1", purity = "100"),
            goldRate = "1000",
            principalPaise = 120_000,
            maturityDate = today,
        )

        assertEquals(LoanRiskLevel.CRITICAL, result.level)
        assertEquals(
            listOf(
                LoanRiskReason.EXPOSURE_AT_CRITICAL_THRESHOLD,
                LoanRiskReason.MATURITY_DATE_REACHED,
            ),
            result.reasons,
        )
    }

    @Test
    fun zeroValuationRequiresValuationAndCanStillReportMaturity() {
        val result = evaluate(
            goldItem(weight = "1", purity = "0"),
            goldRate = "1000",
            principalPaise = 10_000,
            maturityDate = today,
        )

        assertEquals(LoanRiskLevel.RED, result.level)
        assertTrue(result.valuationRequired)
        assertEquals(0L, result.currentMarketValuePaise)
        assertNull(result.exposurePercent)
        assertEquals(
            listOf(LoanRiskReason.MATURITY_DATE_REACHED, LoanRiskReason.VALUATION_REQUIRED),
            result.reasons,
        )
    }

    @Test
    fun unavailableRateRequiresValuationWithoutInventingMarketValue() {
        val result = evaluate(
            goldItem(weight = "1", purity = "100"),
            goldRate = null,
            principalPaise = 10_000,
        )

        assertEquals(LoanRiskLevel.VALUATION_REQUIRED, result.level)
        assertTrue(result.valuationRequired)
        assertNull(result.currentMarketValuePaise)
        assertEquals(listOf(LoanRiskReason.VALUATION_REQUIRED), result.reasons)
    }

    @Test
    fun aggregatesGoldAndSilverItemsUsingPercentPurityAndPureRates() {
        val input = CurrentMarketLoanRiskInput(
            items = listOf(
                CurrentMarketJewelleryItem(
                    metal = JewelleryMetal.GOLD,
                    netWeightGrams = BigDecimal("2"),
                    purityPercent = BigDecimal("75"),
                ),
                CurrentMarketJewelleryItem(
                    metal = JewelleryMetal.SILVER,
                    netWeightGrams = BigDecimal("10"),
                    purityPercent = BigDecimal("92.5"),
                ),
            ),
            rates = CurrentPureMetalRates(
                goldPerGram = BigDecimal("1000"),
                silverPerGram = BigDecimal("100"),
            ),
            remainingPrincipalPaise = 190_000,
            accruedUnpaidInterestPaise = 10_000,
            maturityDate = today.plusDays(1),
            asOfDate = today,
        )

        val result = CurrentMarketLoanRiskCalculator.evaluate(input)

        assertEquals(242_500L, result.currentMarketValuePaise)
        assertEquals(200_000L, result.totalExposurePaise)
        assertFalse(result.valuationRequired)
        assertEquals(LoanRiskLevel.YELLOW, result.level)
        assertEquals(listOf(LoanRiskReason.EXPOSURE_AT_YELLOW_THRESHOLD), result.reasons)
    }

    private fun evaluate(
        item: CurrentMarketJewelleryItem,
        goldRate: String?,
        principalPaise: Long,
        maturityDate: LocalDate = today.plusDays(1),
    ): CurrentMarketLoanRiskResult = CurrentMarketLoanRiskCalculator.evaluate(
        CurrentMarketLoanRiskInput(
            items = listOf(item),
            rates = CurrentPureMetalRates(goldRate?.let { BigDecimal(it) }, BigDecimal("100")),
            remainingPrincipalPaise = principalPaise,
            accruedUnpaidInterestPaise = 0,
            maturityDate = maturityDate,
            asOfDate = today,
        ),
    )

    private fun goldItem(weight: String, purity: String) = CurrentMarketJewelleryItem(
        metal = JewelleryMetal.GOLD,
        netWeightGrams = BigDecimal(weight),
        purityPercent = BigDecimal(purity),
    )
}
