package com.shreejewellers.app

import com.shreejewellers.app.data.entity.LoanTransactionEntity
import com.shreejewellers.app.util.FinancialCalculator
import com.shreejewellers.app.util.LoanBalance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class FinancialCalculatorTest {
    @Test
    fun combinedPaymentsAllocateInterestBeforePrincipal() {
        val balance = LoanBalance(
            principalOutstanding = java.math.BigDecimal("1000.00"),
            unpaidInterest = java.math.BigDecimal("75.25"),
        )
        val interestOnly = FinancialCalculator.allocatePaymentInterestFirst(
            java.math.BigDecimal("50.00"),
            balance,
        )
        assertEquals(java.math.BigDecimal("50.00"), interestOnly.interestAmount)
        assertEquals(java.math.BigDecimal("0.00"), interestOnly.principalAmount)

        val split = FinancialCalculator.allocatePaymentInterestFirst(
            java.math.BigDecimal("100.00"),
            balance,
        )
        assertEquals(java.math.BigDecimal("75.25"), split.interestAmount)
        assertEquals(java.math.BigDecimal("24.75"), split.principalAmount)
        assertEquals(java.math.BigDecimal("100.00"), split.totalAmount)
    }

    @Test
    fun combinedPaymentCannotExceedTotalOutstanding() {
        val balance = LoanBalance(
            principalOutstanding = java.math.BigDecimal("100.00"),
            unpaidInterest = java.math.BigDecimal("10.00"),
        )
        assertThrows(IllegalArgumentException::class.java) {
            FinancialCalculator.allocatePaymentInterestFirst(
                java.math.BigDecimal("110.01"),
                balance,
            )
        }
    }

    @Test
    fun simpleInterestUsesActualElapsedDaysAndRoundsToPaise() {
        assertEquals(1200.00, FinancialCalculator.calculateSimpleInterest(10_000.0, 12.0, 365), 0.0)
        assertEquals(0.0, FinancialCalculator.calculateSimpleInterest(10_000.0, 12.0, 0), 0.0)
    }

    @Test
    fun fixedThirtyDayMethodAppliesOneMonthMinimumThenDailyProration() {
        val expected = mapOf(
            0 to 0.0,
            1 to 300.0,
            15 to 300.0,
            30 to 300.0,
            31 to 310.0,
            40 to 400.0,
            60 to 600.0,
            75 to 750.0,
        )
        expected.forEach { (days, interest) ->
            assertEquals(
                interest,
                FinancialCalculator.calculateFixed30DayInterest(10_000.0, 3.0, days),
                0.0,
            )
        }
    }

    @Test
    fun fixedThirtyDayBalanceUsesReducedPrincipalAfterRepaymentDate() {
        val start = LocalDate.of(2026, 1, 1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val repaymentDate = LocalDate.of(2026, 1, 16).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val end = LocalDate.of(2026, 2, 15).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val principalPayment = LoanTransactionEntity(
            transactionId = 1,
            loanId = 1,
            customerId = 1,
            paymentDateEpoch = repaymentDate,
            amount = 5_000.0,
            type = "PRINCIPAL_PAYMENT",
            method = "CASH",
            receiptNumber = "SJ-1",
        )
        val balance = FinancialCalculator.calculateLoanBalance(
            originalPrincipal = 10_000.0,
            annualRatePercent = 3.0,
            disbursementDateEpochMillis = start,
            asOfEpochMillis = end,
            transactions = listOf(principalPayment),
            calculationMethod = FinancialCalculator.FIXED_30_DAY_MONTH,
        )
        assertEquals(5_000.0, balance.principalOutstanding.toDouble(), 0.0)
        assertEquals(450.0, balance.unpaidInterest.toDouble(), 0.0)
    }

    @Test
    fun jewelleryValuationUsesFineGoldWeight() {
        assertEquals(165_000.0, FinancialCalculator.calculateGoldValue(20.0, 22, 9_000.0), 0.0)
    }

    @Test
    fun principalPaymentsReduceFutureInterestAndInterestPaymentsReduceDue() {
        val start = LocalDate.of(2026, 1, 1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val halfYear = LocalDate.of(2026, 7, 1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val year = LocalDate.of(2027, 1, 1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val principalPayment = LoanTransactionEntity(
            transactionId = 1,
            loanId = 1,
            customerId = 1,
            paymentDateEpoch = halfYear,
            amount = 5_000.0,
            type = "PRINCIPAL_PAYMENT",
            method = "CASH",
            receiptNumber = "SJ-1",
        )
        val balance = FinancialCalculator.calculateLoanBalance(
            originalPrincipal = 10_000.0,
            annualRatePercent = 12.0,
            disbursementDateEpochMillis = start,
            asOfEpochMillis = year,
            transactions = listOf(principalPayment),
        )
        assertEquals(5_000.0, balance.principalOutstanding.toDouble(), 0.0)
        assertEquals(897.54, balance.unpaidInterest.toDouble(), 0.0)

        val interestPayment = principalPayment.copy(
            transactionId = 2,
            paymentDateEpoch = year,
            amount = 600.0,
            type = "INTEREST_PAYMENT",
            receiptNumber = "SJ-2",
        )
        val paidBalance = FinancialCalculator.calculateLoanBalance(
            originalPrincipal = 10_000.0,
            annualRatePercent = 12.0,
            disbursementDateEpochMillis = start,
            asOfEpochMillis = year,
            transactions = listOf(principalPayment, interestPayment),
        )
        assertEquals(297.54, paidBalance.unpaidInterest.toDouble(), 0.0)
    }

    @Test
    fun reversalRestoresPrincipalBalanceWithoutDeletingOriginalPayment() {
        val start = LocalDate.of(2026, 1, 1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val paymentDate = LocalDate.of(2026, 2, 1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val payment = LoanTransactionEntity(
            transactionId = 1,
            loanId = 1,
            customerId = 1,
            paymentDateEpoch = paymentDate,
            amount = 1_000.0,
            type = "PRINCIPAL_PAYMENT",
            method = "CASH",
            receiptNumber = "SJ-1",
        )
        val reversal = payment.copy(
            transactionId = 2,
            paymentDateEpoch = paymentDate,
            type = "REVERSAL",
            receiptNumber = "REV-SJ-1",
            reversalOfTransactionId = payment.transactionId,
        )
        val balance = FinancialCalculator.calculateLoanBalance(
            originalPrincipal = 5_000.0,
            annualRatePercent = 0.0,
            disbursementDateEpochMillis = start,
            asOfEpochMillis = paymentDate,
            transactions = listOf(payment, reversal),
        )
        assertEquals(5_000.0, balance.principalOutstanding.toDouble(), 0.0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsInvalidPurity() {
        FinancialCalculator.calculateGoldValue(10.0, 25, 9_000.0)
    }
}
