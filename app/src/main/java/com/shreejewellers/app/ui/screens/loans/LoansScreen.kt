package com.shreejewellers.app.ui.screens.loans

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.shreejewellers.app.data.entity.CustomerEntity
import com.shreejewellers.app.data.entity.GoldRateEntity
import com.shreejewellers.app.data.entity.JewelleryItemEntity
import com.shreejewellers.app.data.entity.LoanEntity
import com.shreejewellers.app.data.repository.AppRepository
import com.shreejewellers.app.ui.components.RecordAttachmentsDialog
import com.shreejewellers.app.util.FinancialCalculator
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private data class JewelleryDraft(
    val category: String = "OTHER",
    val description: String = "",
    val pieces: String = "1",
    val grossWeight: String = "",
    val stoneWeight: String = "0",
    val deductions: String = "0",
    val purity: String = "22",
)

@Composable
fun LoansScreen() {
    val context = LocalContext.current
    val repository = remember(context) { AppRepository(context) }
    val loans by repository.observeLoans().collectAsState(initial = emptyList())
    val customers by repository.observeAllCustomers().collectAsState(initial = emptyList())
    val goldRates by repository.observeGoldRates().collectAsState(initial = emptyList())
    var showCreateLoan by remember { mutableStateOf(false) }
    var showGoldRate by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Loans", style = MaterialTheme.typography.headlineMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { showGoldRate = true }) { Text("Gold rate") }
                    Button(enabled = customers.isNotEmpty(), onClick = { showCreateLoan = true }) {
                        Text("New loan")
                    }
                }
            }
        }
        goldRates.firstOrNull { it.purity == 24 }?.let { rate ->
            item {
                Text(
                    "Latest 24K rate: ₹${money(rate.ratePerGram)}/g · " +
                        "${Instant.ofEpochMilli(rate.dateEpoch).atZone(ZoneOffset.UTC).toLocalDate()}",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        if (customers.isEmpty()) {
            item { Text("Register a customer before creating a loan.") }
        }
        if (loans.isEmpty() && customers.isNotEmpty()) {
            item { Text("No loans recorded yet.") }
        }
        items(loans, key = { it.loan.loanId }) { row ->
            LoanCard(row = row, repository = repository, goldRates = goldRates)
        }
    }

    if (showCreateLoan) {
        CreateLoanDialog(
            customers = customers,
            repository = repository,
            onDismiss = { showCreateLoan = false },
            onSaved = { showCreateLoan = false },
        )
    }

    if (showGoldRate) {
        GoldRateDialog(
            repository = repository,
            onDismiss = { showGoldRate = false },
            onSaved = { showGoldRate = false },
        )
    }
}

@Composable
private fun LoanCard(
    row: com.shreejewellers.app.data.dao.LoanListRow,
    repository: AppRepository,
    goldRates: List<GoldRateEntity>,
) {
    val loan = row.loan
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val payments by remember(repository, loan.loanId) {
        repository.observeTransactions(loan.loanId)
    }.collectAsState(initial = emptyList())
    val items by remember(repository, loan.loanId) {
        repository.observeJewelleryItems(loan.loanId)
    }.collectAsState(initial = emptyList())
    var showPayment by remember { mutableStateOf(false) }
    var showSettlement by remember { mutableStateOf(false) }
    var attachmentItem by remember { mutableStateOf<JewelleryItemEntity?>(null) }
    var transactionToReverse by remember { mutableStateOf<com.shreejewellers.app.data.entity.LoanTransactionEntity?>(null) }
    var receiptTransaction by remember {
        mutableStateOf<com.shreejewellers.app.data.entity.LoanTransactionEntity?>(null)
    }
    var receiptStatus by remember { mutableStateOf<String?>(null) }
    var receiptError by remember { mutableStateOf<String?>(null) }
    val receiptLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf"),
    ) { uri: Uri? ->
        val payment = receiptTransaction
        receiptTransaction = null
        if (uri != null && payment != null) {
            scope.launch {
                receiptStatus = null
                receiptError = null
                try {
                    withContext(Dispatchers.IO) {
                        val output = context.contentResolver.openOutputStream(uri, "wt")
                            ?: throw IllegalStateException("Could not open the receipt destination.")
                        output.use {
                            ReceiptExporter.writePdf(
                                output = it,
                                customerName = row.customerName,
                                customerMobile = row.customerMobile,
                                loanCode = loan.loanCode,
                                transaction = payment,
                            )
                        }
                    }
                    receiptStatus = "PDF receipt saved."
                } catch (failure: Exception) {
                    receiptError = failure.message ?: "PDF receipt could not be saved."
                }
            }
        }
    }

    val balance = FinancialCalculator.calculateLoanBalance(
        originalPrincipal = loan.principalAmount,
        annualRatePercent = loan.interestRate,
        disbursementDateEpochMillis = loan.disbursementDateEpoch,
        asOfEpochMillis = maxOf(System.currentTimeMillis(), loan.disbursementDateEpoch),
        transactions = payments,
    )
    val latest24KRate = goldRates.firstOrNull { it.purity == 24 }?.ratePerGram
    val fineGoldWeight = items.sumOf { it.netGoldWeight * it.purity / 24.0 }
    val collateralValue = latest24KRate?.let { fineGoldWeight * it }
    val exposureRatio = collateralValue?.takeIf { it > 0.0 }?.let {
        balance.totalExposure.toDouble() * 100.0 / it
    }
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(loan.loanCode, style = MaterialTheme.typography.titleLarge)
            Text(row.customerName, style = MaterialTheme.typography.bodyLarge)
            Text(row.customerMobile)
            Text("Principal issued: ₹${money(loan.principalAmount)}")
            Text("Principal outstanding: ₹${balance.principalOutstanding}")
            Text("Accrued unpaid interest: ₹${balance.unpaidInterest}")
            if (collateralValue != null) {
                Text("Estimated collateral value: ₹${money(collateralValue)}")
                Text("Exposure / collateral: ${"%.1f".format(java.util.Locale.US, exposureRatio)}%")
                if (exposureRatio != null && exposureRatio >= 90.0) {
                    Text(
                        if (exposureRatio >= 100.0) "HIGH RISK — exposure is at or above estimated collateral value."
                        else "EARLY WARNING — exposure is at least 90% of estimated collateral value.",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            } else {
                Text("Add a 24K gold rate to calculate the estimated collateral value.")
            }
            Text("Rate: ${loan.interestRate}% p.a. · ${loan.durationDays} days")
            Text("Maturity: ${Instant.ofEpochMilli(loan.maturityDateEpoch).atZone(ZoneOffset.UTC).toLocalDate()}")
            items.forEach { item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("${item.description} · ${item.netGoldWeight} g net · ${item.purity}K")
                    TextButton(onClick = { attachmentItem = item }) { Text("Photos / files") }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = loan.status == "ACTIVE",
                    onClick = { showPayment = true },
                ) { Text("Record payment") }
                TextButton(
                    enabled = loan.status == "ACTIVE",
                    onClick = { showSettlement = true },
                ) { Text(if (loan.status == "CLOSED") "Closed" else "Settle") }
            }
            payments.firstOrNull { it.type == "DISBURSEMENT" }?.let { disbursement ->
                TextButton(
                    onClick = {
                        receiptTransaction = disbursement
                        receiptLauncher.launch(receiptFileName(disbursement.receiptNumber))
                    },
                ) { Text("Loan disbursement receipt") }
            }
            payments.filter { it.type == "PRINCIPAL_PAYMENT" || it.type == "INTEREST_PAYMENT" }
                .forEach { payment ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            "${payment.type.replace('_', ' ')} · ₹${money(payment.amount)} · " +
                                "${Instant.ofEpochMilli(payment.paymentDateEpoch).atZone(ZoneOffset.UTC).toLocalDate()}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        TextButton(
                            onClick = {
                                receiptTransaction = payment
                                receiptLauncher.launch(receiptFileName(payment.receiptNumber))
                            },
                        ) { Text("PDF receipt") }
                        if (payments.none { it.reversalOfTransactionId == payment.transactionId }) {
                            TextButton(onClick = { transactionToReverse = payment }) { Text("Reverse") }
                        } else {
                            Text("Reversed", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            receiptError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            receiptStatus?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        }
    }

    if (showPayment) {
        RecordPaymentDialog(
            loanId = loan.loanId,
            repository = repository,
            onDismiss = { showPayment = false },
            onSaved = { showPayment = false },
        )
    }

    if (showSettlement) {
        SettleLoanDialog(
            loanId = loan.loanId,
            loanCode = loan.loanCode,
            balance = balance,
            repository = repository,
            onDismiss = { showSettlement = false },
            onSaved = { showSettlement = false },
        )
    }

    transactionToReverse?.let { transaction ->
        ReversePaymentDialog(
            transaction = transaction,
            repository = repository,
            onDismiss = { transactionToReverse = null },
            onSaved = { transactionToReverse = null },
        )
    }

    attachmentItem?.let { item ->
        RecordAttachmentsDialog(
            title = "${item.description} · photos and documents",
            jewelleryItemId = item.itemId,
            repository = repository,
            onDismiss = { attachmentItem = null },
        )
    }
}

@Composable
private fun CreateLoanDialog(
    customers: List<CustomerEntity>,
    repository: AppRepository,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
) {
    var selectedCustomer by remember(customers) { mutableStateOf(customers.firstOrNull()) }
    var customerMenu by remember { mutableStateOf(false) }
    var principal by remember { mutableStateOf("") }
    var annualRate by remember { mutableStateOf("") }
    var durationDays by remember { mutableStateOf("90") }
    var jewelleryDrafts by remember { mutableStateOf(listOf(JewelleryDraft())) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text("Create gold loan") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(onClick = { customerMenu = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(selectedCustomer?.let { "${it.fullName} · ${it.mobileNumber}" } ?: "Select customer")
                }
                DropdownMenu(expanded = customerMenu, onDismissRequest = { customerMenu = false }) {
                    customers.forEach { customer ->
                        DropdownMenuItem(
                            text = { Text("${customer.fullName} · ${customer.mobileNumber}") },
                            onClick = {
                                selectedCustomer = customer
                                customerMenu = false
                            },
                        )
                    }
                }
                OutlinedTextField(
                    principal,
                    { principal = it },
                    label = { Text("Principal (₹) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                )
                OutlinedTextField(
                    annualRate,
                    { annualRate = it },
                    label = { Text("Simple interest rate (% per year) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                )
                OutlinedTextField(
                    durationDays,
                    { durationDays = it.filter(Char::isDigit).take(4) },
                    label = { Text("Term (days) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                )
                Text("Pledged jewellery", style = MaterialTheme.typography.titleMedium)
                jewelleryDrafts.forEachIndexed { index, draft ->
                    Text("Item ${index + 1}", style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(
                        draft.category,
                        { value -> jewelleryDrafts = jewelleryDrafts.mapIndexed { i, item -> if (i == index) item.copy(category = value) else item } },
                        label = { Text("Category") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        draft.description,
                        { value -> jewelleryDrafts = jewelleryDrafts.mapIndexed { i, item -> if (i == index) item.copy(description = value) else item } },
                        label = { Text("Description *") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        draft.pieces,
                        { value -> jewelleryDrafts = jewelleryDrafts.mapIndexed { i, item -> if (i == index) item.copy(pieces = value.filter(Char::isDigit).take(4)) else item } },
                        label = { Text("Pieces") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        draft.grossWeight,
                        { value -> jewelleryDrafts = jewelleryDrafts.mapIndexed { i, item -> if (i == index) item.copy(grossWeight = value) else item } },
                        label = { Text("Gross weight (g) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        draft.stoneWeight,
                        { value -> jewelleryDrafts = jewelleryDrafts.mapIndexed { i, item -> if (i == index) item.copy(stoneWeight = value) else item } },
                        label = { Text("Stone weight (g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        draft.deductions,
                        { value -> jewelleryDrafts = jewelleryDrafts.mapIndexed { i, item -> if (i == index) item.copy(deductions = value) else item } },
                        label = { Text("Other deductions (g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        draft.purity,
                        { value -> jewelleryDrafts = jewelleryDrafts.mapIndexed { i, item -> if (i == index) item.copy(purity = value.filter(Char::isDigit).take(2)) else item } },
                        label = { Text("Purity (K) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                    )
                    val net = (draft.grossWeight.toDoubleOrNull() ?: 0.0) -
                        (draft.stoneWeight.toDoubleOrNull() ?: 0.0) -
                        (draft.deductions.toDoubleOrNull() ?: 0.0)
                    Text("Calculated net gold: ${"%.3f".format(java.util.Locale.US, net.coerceAtLeast(0.0))} g")
                    if (jewelleryDrafts.size > 1) {
                        TextButton(onClick = {
                            jewelleryDrafts = jewelleryDrafts.filterIndexed { i, _ -> i != index }
                        }) { Text("Remove item") }
                    }
                }
                OutlinedButton(
                    onClick = { jewelleryDrafts = jewelleryDrafts + JewelleryDraft() },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Add another jewellery item") }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (saving) CircularProgressIndicator()
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving,
                onClick = {
                    val customer = selectedCustomer
                    val principalValue = principal.toDoubleOrNull()
                    val rateValue = annualRate.toDoubleOrNull()
                    val days = durationDays.toIntOrNull()
                    if (customer == null || principalValue == null || rateValue == null || days == null) {
                        error = "Complete all required fields with valid numbers."
                        return@TextButton
                    }
                    val items = jewelleryDrafts.mapIndexedNotNull { index, draft ->
                        val pieces = draft.pieces.toIntOrNull()
                        val gross = draft.grossWeight.toDoubleOrNull()
                        val stones = draft.stoneWeight.toDoubleOrNull()
                        val deductions = draft.deductions.toDoubleOrNull()
                        val itemPurity = draft.purity.toIntOrNull()
                        val net = if (gross != null && stones != null && deductions != null) {
                            gross - stones - deductions
                        } else null
                        if (draft.description.isBlank() || pieces == null || gross == null ||
                            stones == null || deductions == null || itemPurity == null ||
                            net == null || net <= 0.0 || itemPurity !in 1..24
                        ) {
                            null
                        } else {
                            JewelleryItemEntity(
                                loanId = 0,
                                category = draft.category.trim().ifBlank { "OTHER" },
                                description = draft.description.trim(),
                                pieces = pieces,
                                grossWeight = gross,
                                stoneWeight = stones,
                                otherDeductions = deductions,
                                netGoldWeight = net,
                                purity = itemPurity,
                            )
                        }
                    }
                    if (items.size != jewelleryDrafts.size) {
                        error = "Check each item: description, pieces, weights, net weight and purity are required."
                        return@TextButton
                    }
                    val disbursement = System.currentTimeMillis()
                    val dueDate = LocalDate.now(ZoneOffset.UTC).plusDays(days.toLong())
                        .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                    val code = AppRepository.newLoanCode()
                    val loan = LoanEntity(
                        customerId = customer.customerId,
                        loanCode = code,
                        registrationDateEpoch = disbursement,
                        disbursementDateEpoch = disbursement,
                        principalAmount = principalValue,
                        interestRate = rateValue,
                        calculationMethod = "DAILY_SIMPLE_ACTUAL_365",
                        frequency = "DAILY",
                        durationDays = days,
                        maturityDateEpoch = dueDate,
                        status = "ACTIVE",
                    )
                    saving = true
                    error = null
                    scope.launch {
                        try {
                            repository.createLoan(loan, items)
                            onSaved()
                        } catch (e: Exception) {
                            error = e.message ?: "Loan could not be saved."
                            saving = false
                        }
                    }
                },
            ) { Text("Create loan") }
        },
        dismissButton = { TextButton(enabled = !saving, onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun GoldRateDialog(
    repository: AppRepository,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
) {
    var purity by remember { mutableStateOf("24") }
    var rate by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(LocalDate.now(ZoneOffset.UTC).toString()) }
    var source by remember { mutableStateOf("Manual entry") }
    var remarks by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text("Add historical gold rate") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    purity,
                    { purity = it.filter(Char::isDigit).take(2) },
                    label = { Text("Purity (K) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                )
                OutlinedTextField(
                    rate,
                    { rate = it },
                    label = { Text("Rate per gram (₹) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                )
                OutlinedTextField(
                    date,
                    { date = it },
                    label = { Text("Rate date (YYYY-MM-DD) *") },
                    singleLine = true,
                )
                OutlinedTextField(source, { source = it }, label = { Text("Source") }, singleLine = true)
                OutlinedTextField(remarks, { remarks = it }, label = { Text("Remarks") })
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (saving) CircularProgressIndicator()
            }
        },
        confirmButton = {
            TextButton(enabled = !saving, onClick = {
                val purityValue = purity.toIntOrNull()
                val rateValue = rate.toDoubleOrNull()
                val rateDate = runCatching { LocalDate.parse(date) }.getOrNull()
                if (purityValue == null || rateValue == null || rateDate == null) {
                    error = "Enter a valid purity, rate and ISO date (YYYY-MM-DD)."
                    return@TextButton
                }
                saving = true
                error = null
                scope.launch {
                    try {
                        val epoch = rateDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                        repository.addGoldRate(
                            GoldRateEntity(
                                dateEpoch = epoch,
                                purity = purityValue,
                                ratePerGram = rateValue,
                                source = source.trim().ifBlank { null },
                                remarks = remarks.trim().ifBlank { null },
                                updatedAtEpoch = System.currentTimeMillis(),
                            )
                        )
                        onSaved()
                    } catch (e: Exception) {
                        error = e.message ?: "Gold rate could not be saved."
                        saving = false
                    }
                }
            }) { Text("Save rate") }
        },
        dismissButton = { TextButton(enabled = !saving, onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun RecordPaymentDialog(
    loanId: Long,
    repository: AppRepository,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
) {
    var amount by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("INTEREST_PAYMENT") }
    var typeMenu by remember { mutableStateOf(false) }
    var method by remember { mutableStateOf("CASH") }
    var methodMenu by remember { mutableStateOf(false) }
    var remarks by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text("Record payment") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(onClick = { typeMenu = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (type == "INTEREST_PAYMENT") "Interest payment" else "Principal repayment")
                }
                DropdownMenu(expanded = typeMenu, onDismissRequest = { typeMenu = false }) {
                    DropdownMenuItem(text = { Text("Interest payment") }, onClick = {
                        type = "INTEREST_PAYMENT"
                        typeMenu = false
                    })
                    DropdownMenuItem(text = { Text("Principal repayment") }, onClick = {
                        type = "PRINCIPAL_PAYMENT"
                        typeMenu = false
                    })
                }
                OutlinedTextField(
                    amount,
                    { amount = it },
                    label = { Text("Amount received (₹) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                )
                OutlinedButton(onClick = { methodMenu = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Method: ${method.replaceFirstChar(Char::uppercase)}")
                }
                DropdownMenu(expanded = methodMenu, onDismissRequest = { methodMenu = false }) {
                    listOf("CASH", "UPI", "BANK_TRANSFER", "OTHER").forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.replace('_', ' ')) },
                            onClick = {
                                method = option
                                methodMenu = false
                            },
                        )
                    }
                }
                OutlinedTextField(remarks, { remarks = it }, label = { Text("Remarks") })
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (saving) CircularProgressIndicator()
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving,
                onClick = {
                    val paymentAmount = amount.toDoubleOrNull()
                    if (paymentAmount == null) {
                        error = "Enter a valid payment amount."
                        return@TextButton
                    }
                    saving = true
                    error = null
                    scope.launch {
                        try {
                            repository.recordPayment(loanId, paymentAmount, type, method, remarks)
                            onSaved()
                        } catch (e: Exception) {
                            error = e.message ?: "Payment could not be saved."
                            saving = false
                        }
                    }
                },
            ) { Text("Save payment") }
        },
        dismissButton = { TextButton(enabled = !saving, onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun SettleLoanDialog(
    loanId: Long,
    loanCode: String,
    balance: com.shreejewellers.app.util.LoanBalance,
    repository: AppRepository,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
) {
    var method by remember { mutableStateOf("CASH") }
    var methodMenu by remember { mutableStateOf(false) }
    var remarks by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val total = balance.totalExposure

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text("Settle $loanCode") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Principal due: ₹${balance.principalOutstanding}")
                Text("Interest due: ₹${balance.unpaidInterest}")
                Text("Total settlement: ₹$total", style = MaterialTheme.typography.titleLarge)
                OutlinedButton(onClick = { methodMenu = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Method: ${method.replace('_', ' ')}")
                }
                DropdownMenu(expanded = methodMenu, onDismissRequest = { methodMenu = false }) {
                    listOf("CASH", "UPI", "BANK_TRANSFER", "OTHER").forEach { option ->
                        DropdownMenuItem(text = { Text(option.replace('_', ' ')) }, onClick = {
                            method = option
                            methodMenu = false
                        })
                    }
                }
                OutlinedTextField(remarks, { remarks = it }, label = { Text("Remarks") })
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (saving) CircularProgressIndicator()
            }
        },
        confirmButton = {
            TextButton(enabled = !saving, onClick = {
                saving = true
                scope.launch {
                    try {
                        repository.settleLoan(loanId, method, remarks)
                        onSaved()
                    } catch (e: Exception) {
                        error = e.message ?: "Loan settlement failed."
                        saving = false
                    }
                }
            }) { Text("Record full settlement") }
        },
        dismissButton = { TextButton(enabled = !saving, onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun ReversePaymentDialog(
    transaction: com.shreejewellers.app.data.entity.LoanTransactionEntity,
    repository: AppRepository,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
) {
    var reason by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text("Reverse payment") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("This creates a new ledger entry; the original payment will remain in history.")
                Text("Amount: ₹${money(transaction.amount)} · Receipt ${transaction.receiptNumber}")
                OutlinedTextField(reason, { reason = it }, label = { Text("Correction reason *") })
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = !saving, onClick = {
                if (reason.isBlank()) {
                    error = "A correction reason is mandatory."
                    return@TextButton
                }
                saving = true
                scope.launch {
                    try {
                        repository.reversePayment(transaction.transactionId, reason)
                        onSaved()
                    } catch (e: Exception) {
                        error = e.message ?: "Payment reversal failed."
                        saving = false
                    }
                }
            }) { Text("Confirm reversal") }
        },
        dismissButton = { TextButton(enabled = !saving, onClick = onDismiss) { Text("Cancel") } },
    )
}

private fun money(amount: Double): String = "%.2f".format(java.util.Locale.US, amount)

private fun receiptFileName(receiptNumber: String): String {
    val safeReceiptNumber = receiptNumber.filter { it.isLetterOrDigit() || it == '-' || it == '_' }
    return "receipt-$safeReceiptNumber.pdf"
}
