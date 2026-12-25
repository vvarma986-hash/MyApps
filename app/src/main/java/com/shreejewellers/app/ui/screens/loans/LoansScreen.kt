package com.shreejewellers.app.ui.screens.loans

import android.content.Context
import android.net.Uri
import java.io.ByteArrayOutputStream
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import java.time.format.DateTimeFormatter
import com.shreejewellers.app.data.entity.CustomerEntity
import com.shreejewellers.app.data.entity.GoldRateEntity
import com.shreejewellers.app.data.entity.JewelleryItemEntity
import com.shreejewellers.app.data.entity.LoanEntity
import com.shreejewellers.app.data.repository.AppRepository
import com.shreejewellers.app.data.repository.LoanItemAttachmentDraft
import com.shreejewellers.app.ui.components.RecordAttachmentsDialog
import com.shreejewellers.app.ui.theme.LocalBusinessName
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
    val photoUri: Uri? = null,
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
    var showFilters by remember { mutableStateOf(false) }
    var searchText by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("ALL") }
    var fromDate by remember { mutableStateOf("") }
    var toDate by remember { mutableStateOf("") }
    var minimumAmount by remember { mutableStateOf("") }
    var maximumAmount by remember { mutableStateOf("") }
    var sortOrder by remember { mutableStateOf("Newest first") }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    val visibleLoans = remember(
        loans, searchText, statusFilter, fromDate, toDate, minimumAmount, maximumAmount, sortOrder,
    ) {
        val query = searchText.trim()
        val start = parseSearchDate(fromDate)
        val end = parseSearchDate(toDate)
        val today = LocalDate.now(ZoneOffset.UTC)
        loans.asSequence()
            .filter { row ->
                query.isBlank() ||
                    row.loan.loanCode.contains(query, ignoreCase = true) ||
                    row.customerName.contains(query, ignoreCase = true) ||
                    row.customerMobile.contains(query, ignoreCase = true) ||
                    row.customerIdSearch.toString().contains(query, ignoreCase = true)
            }
            .filter { row ->
                when (statusFilter) {
                    "ALL" -> true
                    "DUE_SOON" -> row.loan.status == "ACTIVE" &&
                        !Instant.ofEpochMilli(row.loan.maturityDateEpoch).atZone(ZoneOffset.UTC)
                            .toLocalDate().isBefore(today) &&
                        !Instant.ofEpochMilli(row.loan.maturityDateEpoch).atZone(ZoneOffset.UTC)
                            .toLocalDate().isAfter(today.plusDays(7))
                    "OVERDUE" -> row.loan.status == "ACTIVE" &&
                        Instant.ofEpochMilli(row.loan.maturityDateEpoch).atZone(ZoneOffset.UTC)
                            .toLocalDate().isBefore(today)
                    else -> row.loan.status.equals(statusFilter, ignoreCase = true)
                }
            }
            .filter { start == null || !Instant.ofEpochMilli(it.loan.registrationDateEpoch)
                .atZone(ZoneOffset.UTC).toLocalDate().isBefore(start) }
            .filter { end == null || !Instant.ofEpochMilli(it.loan.registrationDateEpoch)
                .atZone(ZoneOffset.UTC).toLocalDate().isAfter(end) }
            .filter { minimumAmount.toDoubleOrNull()?.let { value -> it.loan.principalAmount >= value } ?: true }
            .filter { maximumAmount.toDoubleOrNull()?.let { value -> it.loan.principalAmount <= value } ?: true }
            .let { matches ->
                when (sortOrder) {
                    "Oldest first" -> matches.sortedBy { it.loan.registrationDateEpoch }
                    "Amount: high to low" -> matches.sortedByDescending { it.loan.principalAmount }
                    "Amount: low to high" -> matches.sortedBy { it.loan.principalAmount }
                    "Customer: A to Z" -> matches.sortedBy { it.customerName.lowercase() }
                    "Due date: soonest" -> matches.sortedBy { it.loan.maturityDateEpoch }
                    else -> matches.sortedByDescending { it.loan.registrationDateEpoch }
                }
            }.toList()
    }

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
                    Button(onClick = { showCreateLoan = true }) {
                        Text("New loan")
                    }
                }
            }
        }
        item {
            OutlinedTextField(
                value = searchText,
                onValueChange = { searchText = it },
                label = { Text("Search loan ID, customer, phone or customer ID") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(onClick = { showFilters = true }) { Text("Filters · Sort: $sortOrder") }
                TextButton(
                    onClick = {
                        searchText = ""
                        statusFilter = "ALL"
                        fromDate = ""
                        toDate = ""
                        minimumAmount = ""
                        maximumAmount = ""
                        sortOrder = "Newest first"
                    },
                ) { Text("Clear") }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("ALL", "ACTIVE", "DUE_SOON", "OVERDUE", "PENDING", "CLOSED").forEach { status ->
                    FilterChip(
                        selected = statusFilter == status,
                        onClick = { statusFilter = status },
                        label = {
                            Text(
                                when (status) {
                                    "ALL" -> "All cases"
                                    "DUE_SOON" -> "Due soon"
                                    else -> status.lowercase().replaceFirstChar(Char::uppercase)
                                },
                            )
                        },
                    )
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
            item { Text("No customers yet. Add one directly from New loan.") }
        }
        if (visibleLoans.isEmpty() && customers.isNotEmpty()) {
            item {
                Text(
                    if (loans.isEmpty()) "No loans recorded yet."
                    else "No loans match this search or filter.",
                )
            }
        }
        items(visibleLoans, key = { it.loan.loanId }) { row ->
            LoanCard(row = row, repository = repository, goldRates = goldRates)
        }
    }

    if (showFilters) {
        AlertDialog(
            onDismissRequest = { showFilters = false },
            title = { Text("Filter and sort loans") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Loan registration date (YYYY-MM-DD)")
                    OutlinedTextField(
                        value = fromDate,
                        onValueChange = { fromDate = it.take(10) },
                        label = { Text("From date") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = toDate,
                        onValueChange = { toDate = it.take(10) },
                        label = { Text("To date") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = minimumAmount,
                        onValueChange = { minimumAmount = it.filterDecimalInput() },
                        label = { Text("Minimum loan amount (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = maximumAmount,
                        onValueChange = { maximumAmount = it.filterDecimalInput() },
                        label = { Text("Maximum loan amount (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                    )
                    Text("Sort results", style = MaterialTheme.typography.titleSmall)
                    OutlinedButton(
                        onClick = { sortMenuExpanded = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(sortOrder) }
                    DropdownMenu(
                        expanded = sortMenuExpanded,
                        onDismissRequest = { sortMenuExpanded = false },
                    ) {
                        listOf(
                            "Newest first",
                            "Oldest first",
                            "Amount: high to low",
                            "Amount: low to high",
                            "Customer: A to Z",
                            "Due date: soonest",
                        ).forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option) },
                                onClick = {
                                    sortOrder = option
                                    sortMenuExpanded = false
                                },
                            )
                        }
                    }
                    if ((fromDate.isNotBlank() && parseSearchDate(fromDate) == null) ||
                        (toDate.isNotBlank() && parseSearchDate(toDate) == null)
                    ) {
                        Text("Enter dates in YYYY-MM-DD format.", color = MaterialTheme.colorScheme.error)
                    }
                    if (minimumAmount.toDoubleOrNull()?.let { it < 0 } == true ||
                        maximumAmount.toDoubleOrNull()?.let { it < 0 } == true
                    ) {
                        Text("Amounts must be zero or greater.", color = MaterialTheme.colorScheme.error)
                    }
                    val minValue = minimumAmount.toDoubleOrNull()
                    val maxValue = maximumAmount.toDoubleOrNull()
                    if (minValue != null && maxValue != null && minValue > maxValue) {
                        Text("Minimum amount must not exceed maximum amount.", color = MaterialTheme.colorScheme.error)
                    }
                    val parsedStart = parseSearchDate(fromDate)
                    val parsedEnd = parseSearchDate(toDate)
                    if (parsedStart != null && parsedEnd != null && parsedEnd.isBefore(parsedStart)) {
                        Text("To date must be on or after the from date.", color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                val validDates = (fromDate.isBlank() || parseSearchDate(fromDate) != null) &&
                    (toDate.isBlank() || parseSearchDate(toDate) != null)
                val validAmounts = (minimumAmount.isBlank() || minimumAmount.toDoubleOrNull() != null) &&
                    (maximumAmount.isBlank() || maximumAmount.toDoubleOrNull() != null) &&
                    (minimumAmount.toDoubleOrNull() ?: 0.0) <= (maximumAmount.toDoubleOrNull() ?: Double.MAX_VALUE)
                val validOrder = parseSearchDate(fromDate)?.let { start ->
                    parseSearchDate(toDate)?.let { end -> !end.isBefore(start) } ?: true
                } ?: true
                TextButton(
                    enabled = validDates && validAmounts && validOrder,
                    onClick = { showFilters = false },
                ) { Text("Done") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        statusFilter = "ALL"
                        fromDate = ""
                        toDate = ""
                        minimumAmount = ""
                        maximumAmount = ""
                        sortOrder = "Newest first"
                    },
                ) { Text("Reset filters") }
            },
        )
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

private fun parseSearchDate(value: String): LocalDate? =
    if (value.isBlank()) null else runCatching {
        LocalDate.parse(value, DateTimeFormatter.ISO_LOCAL_DATE)
    }.getOrNull()

private fun String.filterDecimalInput(): String {
    val filtered = filter { it.isDigit() || it == '.' }
    val decimal = filtered.indexOf('.')
    return if (decimal < 0) filtered else {
        filtered.substring(0, decimal + 1) + filtered.substring(decimal + 1).replace(".", "")
    }
}

private fun readAttachment(context: Context, uri: Uri): ByteArray {
    val input = context.contentResolver.openInputStream(uri)
        ?: throw IllegalStateException("Selected item photo could not be opened.")
    return input.use { stream ->
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var totalBytes = 0
        while (true) {
            val read = stream.read(buffer)
            if (read < 0) break
            totalBytes += read
            require(totalBytes <= AppRepository.MAX_ATTACHMENT_BYTES) {
                "Each item photo must be 10 MB or smaller."
            }
            output.write(buffer, 0, read)
        }
        output.toByteArray()
    }
}

@Composable
private fun LoanCard(
    row: com.shreejewellers.app.data.dao.LoanListRow,
    repository: AppRepository,
    goldRates: List<GoldRateEntity>,
) {
    val loan = row.loan
    val businessName = LocalBusinessName.current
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
                                businessName = businessName,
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
private fun NewLoanCustomerDialog(
    repository: AppRepository,
    onDismiss: () -> Unit,
    onSaved: (CustomerEntity) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var mobile by remember { mutableStateOf("") }
    var whatsapp by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text("Add customer to this loan") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Full name *") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it },
                    label = { Text("Mobile number *") },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = whatsapp,
                    onValueChange = { whatsapp = it },
                    label = { Text("WhatsApp number") },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Address") },
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (saving) CircularProgressIndicator()
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving,
                onClick = {
                    if (name.isBlank() || mobile.isBlank()) {
                        error = "Customer name and mobile number are required."
                        return@TextButton
                    }
                    saving = true
                    error = null
                    scope.launch {
                        try {
                            val now = System.currentTimeMillis()
                            val customer = CustomerEntity(
                                fullName = name.trim(),
                                mobileNumber = mobile.trim(),
                                whatsappNumber = whatsapp.trim().ifBlank { null },
                                address = address.trim(),
                                city = "",
                                district = "",
                                pinCode = "",
                                registrationDateEpoch = now,
                            )
                            val id = repository.addCustomer(customer)
                            onSaved(customer.copy(customerId = id))
                        } catch (failure: Exception) {
                            error = failure.message ?: "Customer could not be saved."
                            saving = false
                        }
                    }
                },
            ) { Text("Save and use") }
        },
        dismissButton = {
            TextButton(enabled = !saving, onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun CreateLoanDialog(
    customers: List<CustomerEntity>,
    repository: AppRepository,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
) {
    val context = LocalContext.current
    var selectedCustomer by remember { mutableStateOf(customers.firstOrNull()) }
    var customerMenu by remember { mutableStateOf(false) }
    var principal by remember { mutableStateOf("") }
    var showInlineCustomer by remember { mutableStateOf(false) }
    var showCustomerDocuments by remember { mutableStateOf(false) }
    var photoTargetIndex by remember { mutableStateOf<Int?>(null) }
    var annualRate by remember { mutableStateOf("") }
    var durationDays by remember { mutableStateOf("90") }
    var jewelleryDrafts by remember { mutableStateOf(listOf(JewelleryDraft())) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val itemPhotoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri ->
        val index = photoTargetIndex
        if (uri != null && index != null) {
            jewelleryDrafts = jewelleryDrafts.mapIndexed { itemIndex, draft ->
                if (itemIndex == index) draft.copy(photoUri = uri) else draft
            }
        }
        photoTargetIndex = null
    }
    LaunchedEffect(customers) {
        if (selectedCustomer == null) selectedCustomer = customers.firstOrNull()
    }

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
                TextButton(onClick = { showInlineCustomer = true }) {
                    Text("＋ Add a new customer here")
                }
                if (selectedCustomer != null) {
                    TextButton(onClick = { showCustomerDocuments = true }) {
                        Text("Customer photos / documents")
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
                    OutlinedButton(
                        onClick = {
                            photoTargetIndex = index
                            itemPhotoPicker.launch("image/*")
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (draft.photoUri == null) "Add item photo" else "Change item photo")
                    }
                    draft.photoUri?.let { photo ->
                        Text(
                            "Photo selected: ${photo.lastPathSegment?.substringAfterLast('/') ?: "item image"}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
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
                            val itemAttachments = withContext(Dispatchers.IO) {
                                jewelleryDrafts.mapIndexed { index, draft ->
                                    val photo = draft.photoUri ?: return@mapIndexed emptyList()
                                    val mimeType = context.contentResolver.getType(photo) ?: "image/jpeg"
                                    listOf(
                                        LoanItemAttachmentDraft(
                                            displayName = "Pledged item ${index + 1} photo",
                                            mimeType = mimeType,
                                            content = readAttachment(context, photo),
                                        )
                                    )
                                }
                            }
                            repository.createLoan(loan, items, itemAttachments)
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

    if (showInlineCustomer) {
        NewLoanCustomerDialog(
            repository = repository,
            onDismiss = { showInlineCustomer = false },
            onSaved = { customer ->
                selectedCustomer = customer
                showInlineCustomer = false
            },
        )
    }

    if (showCustomerDocuments) {
        selectedCustomer?.let { customer ->
            RecordAttachmentsDialog(
                title = "${customer.fullName} · photos and documents",
                customerId = customer.customerId,
                repository = repository,
                onDismiss = { showCustomerDocuments = false },
            )
        }
    }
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
