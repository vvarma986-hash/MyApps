package com.shreejewellers.app.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.shreejewellers.app.data.AppDatabase
import com.shreejewellers.app.data.dao.LoanListRow
import com.shreejewellers.app.data.entity.CustomerEntity
import com.shreejewellers.app.data.entity.GoldRateEntity
import com.shreejewellers.app.data.entity.LoanEntity
import com.shreejewellers.app.data.entity.LoanTransactionEntity
import com.shreejewellers.app.data.entity.JewelleryItemEntity
import com.shreejewellers.app.util.FinancialCalculator
import com.shreejewellers.app.util.LoanBalance
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID

class AppRepository(context: Context) {
    private val db = AppDatabase.getInstance(context)

    fun observeCustomers(search: String = ""): Flow<List<CustomerEntity>> =
        db.customerDao().observeActive(search.trim(), limit = 500, offset = 0)

    fun observeAllCustomers(): Flow<List<CustomerEntity>> = db.customerDao().observeAllActive()

    fun observeArchivedCustomers(search: String = ""): Flow<List<CustomerEntity>> =
        db.customerDao().observeArchived(search.trim(), limit = 500, offset = 0)

    fun observeLoans(): Flow<List<LoanListRow>> = db.loanDao().observeActiveWithCustomers()

    fun observeTransactions(loanId: Long): Flow<List<LoanTransactionEntity>> =
        db.transactionDao().observeForLoan(loanId)

    fun observeJewelleryItems(loanId: Long): Flow<List<JewelleryItemEntity>> =
        db.jewelleryItemDao().observeForLoan(loanId)

    fun observeCustomerCount(): Flow<Int> = db.customerDao().observeActiveCount()

    fun observeLoanCount(): Flow<Int> = db.loanDao().observeActiveCount()

    fun observeTransactionCount(): Flow<Int> = db.transactionDao().observeCount()

    fun observeGoldRates(): Flow<List<GoldRateEntity>> = db.goldRateDao().observeAll()

    suspend fun addCustomer(customer: CustomerEntity): Long = withContext(Dispatchers.IO) {
        validateCustomer(customer)
        db.withTransaction {
            val id = db.customerDao().insert(customer)
            db.auditLogDao().insert(
                com.shreejewellers.app.data.entity.AuditLogEntity(
                    entityType = "CUSTOMER",
                    entityId = id,
                    action = "CREATED",
                    message = "Customer ${customer.fullName.trim()} registered.",
                    createdAtEpoch = System.currentTimeMillis(),
                )
            )
            id
        }
    }

    suspend fun updateCustomer(customer: CustomerEntity): Unit = withContext(Dispatchers.IO) {
        validateCustomer(customer)
        db.withTransaction {
            val existing = checkNotNull(db.customerDao().findById(customer.customerId)) {
                "Customer not found."
            }
            check(!existing.archived) { "Restore this customer before editing." }
            val updated = customer.copy(
                archived = false,
                registrationDateEpoch = existing.registrationDateEpoch,
            )
            check(db.customerDao().update(updated) == 1) { "Customer could not be updated." }
            db.auditLogDao().insert(
                com.shreejewellers.app.data.entity.AuditLogEntity(
                    entityType = "CUSTOMER",
                    entityId = customer.customerId,
                    action = "UPDATED",
                    message = "Customer ${customer.fullName.trim()} details updated.",
                    createdAtEpoch = System.currentTimeMillis(),
                )
            )
        }
    }

    suspend fun setCustomerArchived(customerId: Long, archived: Boolean): Unit =
        withContext(Dispatchers.IO) {
            db.withTransaction {
                val customer = checkNotNull(db.customerDao().findById(customerId)) {
                    "Customer not found."
                }
                if (customer.archived == archived) return@withTransaction
                check(db.customerDao().update(customer.copy(archived = archived)) == 1) {
                    "Customer status could not be updated."
                }
                db.auditLogDao().insert(
                    com.shreejewellers.app.data.entity.AuditLogEntity(
                        entityType = "CUSTOMER",
                        entityId = customerId,
                        action = if (archived) "ARCHIVED" else "RESTORED",
                        message = "Customer ${customer.fullName} ${if (archived) "archived" else "restored"}.",
                        createdAtEpoch = System.currentTimeMillis(),
                    )
                )
            }
        }

    suspend fun createLoan(loan: LoanEntity): Long = withContext(Dispatchers.IO) {
        require(loan.principalAmount.isFinite() && loan.principalAmount > 0.0) {
            "Principal must be greater than zero."
        }
        require(loan.interestRate.isFinite() && loan.interestRate >= 0.0) {
            "Interest rate must be a non-negative annual percentage."
        }
        require(loan.durationDays > 0) { "Loan duration must be greater than zero." }
        require(loan.disbursementDateEpoch <= loan.maturityDateEpoch) {
            "Maturity date must not precede the disbursement date."
        }

        db.withTransaction {
            val customer = checkNotNull(db.customerDao().findById(loan.customerId)) {
                "Select an existing customer."
            }
            check(!customer.archived) { "Restore this customer before creating a loan." }
            val loanId = db.loanDao().insert(loan)
            db.transactionDao().insert(
                LoanTransactionEntity(
                    customerId = loan.customerId,
                    loanId = loanId,
                    paymentDateEpoch = loan.disbursementDateEpoch,
                    amount = loan.principalAmount,
                    type = "DISBURSEMENT",
                    method = "OTHER",
                    receiptNumber = "DIS-${loan.loanCode}",
                    remarks = "Original loan disbursement",
                )
            )
            db.auditLogDao().insert(
                com.shreejewellers.app.data.entity.AuditLogEntity(
                    entityType = "LOAN",
                    entityId = loanId,
                    action = "CREATED",
                    message = "Loan ${loan.loanCode} created for customer ${loan.customerId}.",
                    createdAtEpoch = System.currentTimeMillis(),
                )
            )
            loanId
        }
    }

    suspend fun createLoan(loan: LoanEntity, jewelleryItem: JewelleryItemEntity?): Long =
        createLoan(loan, listOfNotNull(jewelleryItem))

    suspend fun createLoan(loan: LoanEntity, jewelleryItems: List<JewelleryItemEntity>): Long =
        withContext(Dispatchers.IO) {
            require(loan.principalAmount.isFinite() && loan.principalAmount > 0.0) {
                "Principal must be greater than zero."
            }
            require(loan.interestRate.isFinite() && loan.interestRate >= 0.0) {
                "Interest rate must be a non-negative annual percentage."
            }
            require(loan.durationDays > 0) { "Loan duration must be greater than zero." }
            jewelleryItems.forEach { jewelleryItem ->
                require(jewelleryItem.description.isNotBlank()) { "Jewellery description is required." }
                require(jewelleryItem.pieces > 0) { "Jewellery pieces must be at least one." }
                require(jewelleryItem.grossWeight.isFinite() && jewelleryItem.grossWeight > 0.0) {
                    "Gross weight must be greater than zero."
                }
                require(jewelleryItem.stoneWeight.isFinite() && jewelleryItem.stoneWeight >= 0.0)
                require(jewelleryItem.otherDeductions.isFinite() && jewelleryItem.otherDeductions >= 0.0)
                require(jewelleryItem.netGoldWeight.isFinite() && jewelleryItem.netGoldWeight > 0.0) {
                    "Net gold weight must be greater than zero."
                }
                require(jewelleryItem.purity in 1..24) { "Purity must be between 1K and 24K." }
            }
            require(jewelleryItems.isNotEmpty()) { "Add at least one jewellery item." }
            db.withTransaction {
                val customer = checkNotNull(db.customerDao().findById(loan.customerId)) {
                    "Select an existing customer."
                }
                check(!customer.archived) { "Restore this customer before creating a loan." }
                val loanId = db.loanDao().insert(loan)
                jewelleryItems.forEach { jewelleryItem ->
                    db.jewelleryItemDao().insert(jewelleryItem.copy(loanId = loanId))
                }
                db.transactionDao().insert(
                    LoanTransactionEntity(
                        customerId = loan.customerId,
                        loanId = loanId,
                        paymentDateEpoch = loan.disbursementDateEpoch,
                        amount = loan.principalAmount,
                        type = "DISBURSEMENT",
                        method = "OTHER",
                        receiptNumber = "DIS-${loan.loanCode}",
                        remarks = "Original loan disbursement",
                    )
                )
                db.auditLogDao().insert(
                    com.shreejewellers.app.data.entity.AuditLogEntity(
                        entityType = "LOAN",
                        entityId = loanId,
                        action = "CREATED",
                        message = "Loan ${loan.loanCode} created for customer ${loan.customerId}.",
                        createdAtEpoch = System.currentTimeMillis(),
                    )
                )
                loanId
            }
        }

    suspend fun recordPayment(
        loanId: Long,
        amount: Double,
        type: String,
        method: String,
        remarks: String?,
    ): Long = withContext(Dispatchers.IO) {
        require(amount.isFinite() && amount > 0.0) { "Payment must be greater than zero." }
        require(type == "PRINCIPAL_PAYMENT" || type == "INTEREST_PAYMENT") {
            "Choose principal repayment or interest payment."
        }

        db.withTransaction {
            val loan = checkNotNull(db.loanDao().findById(loanId)) { "Loan not found." }
            check(loan.status == "ACTIVE" && !loan.isArchived) { "Payments can only be recorded on active loans." }
            val balance = balanceFor(loan, db.transactionDao().getForLoan(loanId), System.currentTimeMillis())
            val available = if (type == "PRINCIPAL_PAYMENT") {
                balance.principalOutstanding
            } else {
                balance.unpaidInterest
            }
            val roundedAmount = java.math.BigDecimal.valueOf(amount).setScale(2, java.math.RoundingMode.HALF_UP)
            check(roundedAmount.signum() > 0) { "Payment must be at least ₹0.01." }
            check(roundedAmount <= available) {
                "Payment exceeds the current ${if (type == "PRINCIPAL_PAYMENT") "principal" else "accrued interest"} due of ₹${available.setScale(2)}."
            }

            val timestamp = System.currentTimeMillis()
            val receipt = "SJ-${loan.loanCode}-${timestamp}"
            val transactionId = db.transactionDao().insert(
                LoanTransactionEntity(
                    loanId = loan.loanId,
                    customerId = loan.customerId,
                    paymentDateEpoch = timestamp,
                    amount = roundedAmount.toDouble(),
                    type = type,
                    method = method,
                    receiptNumber = receipt,
                    remarks = remarks?.trim()?.takeIf(String::isNotEmpty),
                )
            )
            db.auditLogDao().insert(
                com.shreejewellers.app.data.entity.AuditLogEntity(
                    entityType = "LOAN_TRANSACTION",
                    entityId = transactionId,
                    action = "PAYMENT_RECEIVED",
                    message = "$type of ₹$roundedAmount received for ${loan.loanCode}; receipt $receipt.",
                    createdAtEpoch = timestamp,
                )
            )
            transactionId
        }
    }

    suspend fun reversePayment(transactionId: Long, reason: String): Long = withContext(Dispatchers.IO) {
        require(reason.isNotBlank()) { "A correction reason is required." }
        db.withTransaction {
            val original = checkNotNull(db.transactionDao().findById(transactionId)) { "Transaction not found." }
            check(original.type == "PRINCIPAL_PAYMENT" || original.type == "INTEREST_PAYMENT") {
                "Only a payment entry can be reversed."
            }
            check(!db.transactionDao().hasReversal(transactionId)) { "This payment has already been reversed." }
            val timestamp = System.currentTimeMillis()
            val reversalId = db.transactionDao().insert(
                LoanTransactionEntity(
                    loanId = original.loanId,
                    customerId = original.customerId,
                    paymentDateEpoch = timestamp,
                    amount = original.amount,
                    type = "REVERSAL",
                    method = "OTHER",
                    receiptNumber = "REV-${original.receiptNumber}-$timestamp",
                    remarks = reason.trim(),
                    reversalOfTransactionId = original.transactionId,
                )
            )
            db.loanDao().updateStatus(original.loanId, "ACTIVE")
            db.auditLogDao().insert(
                com.shreejewellers.app.data.entity.AuditLogEntity(
                    entityType = "LOAN_TRANSACTION",
                    entityId = reversalId,
                    action = "PAYMENT_REVERSED",
                    message = "Transaction ${original.transactionId} reversed. Reason: ${reason.trim()}",
                    createdAtEpoch = timestamp,
                )
            )
            reversalId
        }
    }

    suspend fun settleLoan(loanId: Long, method: String, remarks: String?): Unit =
        withContext(Dispatchers.IO) {
            db.withTransaction {
                val loan = checkNotNull(db.loanDao().findById(loanId)) { "Loan not found." }
                check(loan.status == "ACTIVE" && !loan.isArchived) { "This loan is not active." }
                val now = System.currentTimeMillis()
                val balance = balanceFor(loan, db.transactionDao().getForLoan(loanId), now)
                val receipt = "SET-${loan.loanCode}-$now"
                if (balance.unpaidInterest.signum() > 0) {
                    db.transactionDao().insert(
                        LoanTransactionEntity(
                            loanId = loanId,
                            customerId = loan.customerId,
                            paymentDateEpoch = now,
                            amount = balance.unpaidInterest.toDouble(),
                            type = "INTEREST_PAYMENT",
                            method = method,
                            receiptNumber = "$receipt-I",
                            remarks = listOf("Full settlement: interest", remarks?.trim()).filterNotNull().joinToString(" · "),
                        )
                    )
                }
                if (balance.principalOutstanding.signum() > 0) {
                    db.transactionDao().insert(
                        LoanTransactionEntity(
                            loanId = loanId,
                            customerId = loan.customerId,
                            paymentDateEpoch = now,
                            amount = balance.principalOutstanding.toDouble(),
                            type = "PRINCIPAL_PAYMENT",
                            method = method,
                            receiptNumber = "$receipt-P",
                            remarks = listOf("Full settlement: principal", remarks?.trim()).filterNotNull().joinToString(" · "),
                        )
                    )
                }
                db.loanDao().updateStatus(loanId, "CLOSED")
                db.auditLogDao().insert(
                    com.shreejewellers.app.data.entity.AuditLogEntity(
                        entityType = "LOAN",
                        entityId = loanId,
                        action = "SETTLED",
                        message = "Loan ${loan.loanCode} settled; principal ₹${balance.principalOutstanding}, " +
                            "interest ₹${balance.unpaidInterest}. Remarks: ${remarks?.trim().orEmpty()}",
                        createdAtEpoch = now,
                    )
                )
            }
        }

    suspend fun getBalance(loanId: Long, asOfEpochMillis: Long = System.currentTimeMillis()): LoanBalance =
        withContext(Dispatchers.IO) {
            val loan = checkNotNull(db.loanDao().findById(loanId)) { "Loan not found." }
            balanceFor(loan, db.transactionDao().getForLoan(loanId), asOfEpochMillis)
        }

    suspend fun addGoldRate(rate: GoldRateEntity): Long = withContext(Dispatchers.IO) {
        require(rate.purity in 1..24) { "Gold purity must be between 1K and 24K." }
        require(rate.ratePerGram.isFinite() && rate.ratePerGram > 0.0) {
            "Gold rate must be greater than zero."
        }
        db.goldRateDao().insert(rate)
    }

    private fun balanceFor(
        loan: LoanEntity,
        transactions: List<LoanTransactionEntity>,
        asOfEpochMillis: Long,
    ): LoanBalance {
        val effectiveDate = maxOf(asOfEpochMillis, loan.disbursementDateEpoch)
        return FinancialCalculator.calculateLoanBalance(
            originalPrincipal = loan.principalAmount,
            annualRatePercent = loan.interestRate,
            disbursementDateEpochMillis = loan.disbursementDateEpoch,
            asOfEpochMillis = effectiveDate,
            transactions = transactions,
        )
    }

    companion object {
        private fun validateCustomer(customer: CustomerEntity) {
            require(customer.fullName.isNotBlank()) { "Customer name is required." }
            require(customer.mobileNumber.filter(Char::isDigit).length in 10..15) {
                "Enter a valid mobile number with 10 to 15 digits."
            }
        }

        fun newLoanCode(now: LocalDate = LocalDate.now(ZoneOffset.UTC)): String =
            "SJ${now.format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE)}-${UUID.randomUUID().toString().take(8).uppercase()}"
    }
}
