package com.shreejewellers.app

import com.shreejewellers.app.data.entity.LoanTransactionEntity
import com.shreejewellers.app.util.FinancialCalculator
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class FinancialCalculatorTest {
    @Test
    fun simpleInterestUsesActualElapsedDaysAndRoundsToPaise() {
        assertEquals(1200.00, FinancialCalculator.calculateSimpleInterest(10_000.0, 12.0, 365), 0.0)
        assertEquals(0.0, FinancialCalculator.calculateSimpleInterest(10_000.0, 12.0, 0), 0.0)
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
