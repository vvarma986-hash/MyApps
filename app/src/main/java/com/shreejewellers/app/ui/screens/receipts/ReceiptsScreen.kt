package com.shreejewellers.app.ui.screens.receipts

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.shreejewellers.app.data.dao.ReceiptListRow
import com.shreejewellers.app.data.repository.AppRepository
import com.shreejewellers.app.ui.screens.loans.ReceiptExporter
import com.shreejewellers.app.ui.theme.LocalBusinessName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun ReceiptsScreen() {
    val context = LocalContext.current
    val repository = remember(context) { AppRepository(context) }
    val businessName = LocalBusinessName.current
    val receipts by repository.observeReceiptRows().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var search by remember { mutableStateOf("") }
    var fromDate by remember { mutableStateOf("") }
    var toDate by remember { mutableStateOf("") }
    var minimumAmount by remember { mutableStateOf("") }
    var maximumAmount by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf("ALL") }
    var sortOrder by remember { mutableStateOf("Newest first") }
    var sortExpanded by remember { mutableStateOf(false) }
    var pendingReceipt by remember { mutableStateOf<ReceiptListRow?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val receiptLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf"),
    ) { uri: Uri? ->
        val selected = pendingReceipt
        pendingReceipt = null
        if (uri != null && selected != null) {
            scope.launch {
                status = null
                error = null
                try {
                    withContext(Dispatchers.IO) {
                        val output = context.contentResolver.openOutputStream(uri, "wt")
                            ?: throw IllegalStateException("Could not open the receipt destination.")
                        output.use {
                            ReceiptExporter.writePdf(
                                output = it,
                                customerName = selected.customerName,
                                customerMobile = selected.customerMobile,
                                loanCode = selected.loanCode,
                                transaction = selected.transaction,
                                businessName = businessName,
                            )
                        }
                    }
                    status = "Receipt saved."
                } catch (failure: Exception) {
                    error = failure.message ?: "Receipt could not be saved."
                }
            }
        }
    }

    val parsedFrom = fromDate.takeIf(String::isNotBlank)?.let {
        runCatching { LocalDate.parse(it) }.getOrNull()
    }
    val parsedTo = toDate.takeIf(String::isNotBlank)?.let {
        runCatching { LocalDate.parse(it) }.getOrNull()
    }
    val validRange = (fromDate.isBlank() || parsedFrom != null) &&
        (toDate.isBlank() || parsedTo != null) &&
        (parsedFrom == null || parsedTo == null || !parsedTo.isBefore(parsedFrom))
    val parsedMinimum = minimumAmount.toBigDecimalOrNull()
    val parsedMaximum = maximumAmount.toBigDecimalOrNull()
    val validAmounts = (minimumAmount.isBlank() || parsedMinimum?.signum()?.let { it >= 0 } == true) &&
        (maximumAmount.isBlank() || parsedMaximum?.signum()?.let { it >= 0 } == true) &&
        (parsedMinimum == null || parsedMaximum == null || parsedMinimum <= parsedMaximum)
    val validFilters = validRange && validAmounts
    val visibleReceipts = if (!validFilters) emptyList() else receipts.asSequence()
        .filter { row ->
            val transaction = row.transaction
            search.isBlank() ||
                row.loanCode.contains(search, ignoreCase = true) ||
                row.customerName.contains(search, ignoreCase = true) ||
                row.customerMobile.contains(search, ignoreCase = true) ||
                transaction.receiptNumber.contains(search, ignoreCase = true) ||
                transaction.method.contains(search, ignoreCase = true)
        }
        .filter { typeFilter == "ALL" || it.transaction.type == typeFilter }
        .filter { row ->
            val date = Instant.ofEpochMilli(row.transaction.paymentDateEpoch)
                .atZone(ZoneOffset.UTC).toLocalDate()
            parsedFrom == null || !date.isBefore(parsedFrom)
        }
        .filter { row ->
            val date = Instant.ofEpochMilli(row.transaction.paymentDateEpoch)
                .atZone(ZoneOffset.UTC).toLocalDate()
            parsedTo == null || !date.isAfter(parsedTo)
        }
        .filter { parsedMinimum?.let { rowAmount ->
            it.transaction.amountDecimal >= rowAmount
        } ?: true }
        .filter { parsedMaximum?.let { rowAmount ->
            it.transaction.amountDecimal <= rowAmount
        } ?: true }
        .let { matches ->
            when (sortOrder) {
                "Oldest first" -> matches.sortedBy { it.transaction.paymentDateEpoch }
                "Amount: high to low" -> matches.sortedByDescending { it.transaction.amountDecimal }
                "Amount: low to high" -> matches.sortedBy { it.transaction.amountDecimal }
                else -> matches.sortedByDescending { it.transaction.paymentDateEpoch }
            }
        }.toList()

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text("Receipts", style = MaterialTheme.typography.headlineMedium)
            Text("Search disbursement, payment, reversal, and settlement entries.")
        }
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("Search receipt, loan, customer, phone, or method") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = fromDate,
                    onValueChange = { fromDate = it },
                    label = { Text("From (YYYY-MM-DD)") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = toDate,
                    onValueChange = { toDate = it },
                    label = { Text("To (YYYY-MM-DD)") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = minimumAmount,
                    onValueChange = { minimumAmount = it },
                    label = { Text("Minimum ₹") },
                    modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = maximumAmount,
                    onValueChange = { maximumAmount = it },
                    label = { Text("Maximum ₹") },
                    modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { sortExpanded = true }) { Text("Sort: $sortOrder") }
                DropdownMenu(expanded = sortExpanded, onDismissRequest = { sortExpanded = false }) {
                    listOf("Newest first", "Oldest first", "Amount: high to low", "Amount: low to high")
                        .forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option) },
                                onClick = {
                                    sortOrder = option
                                    sortExpanded = false
                                },
                            )
                        }
                }
                TextButton(onClick = {
                    search = ""
                    fromDate = ""
                    toDate = ""
                    minimumAmount = ""
                    maximumAmount = ""
                    typeFilter = "ALL"
                    sortOrder = "Newest first"
                }) { Text("Clear") }
            }
        }
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf("ALL", "DISBURSEMENT", "INTEREST_PAYMENT", "PRINCIPAL_PAYMENT", "REVERSAL")
                    .forEach { type ->
                        TextButton(onClick = { typeFilter = type }) {
                            Text(if (typeFilter == type) "✓ ${type.replace('_', ' ')}" else type.replace('_', ' '))
                        }
                    }
            }
        }
        if (!validFilters) {
            item {
                Text(
                    "Enter valid dates and non-negative amounts; From/To and minimum/maximum ranges must be ordered.",
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
        error?.let { message ->
            item { Text(message, color = MaterialTheme.colorScheme.error) }
        }
        status?.let { message ->
            item { Text(message, color = MaterialTheme.colorScheme.primary) }
        }
        if (visibleReceipts.isEmpty()) {
            item { Text("No receipts match the current search and filters.") }
        }
        items(visibleReceipts) { row ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(row.transaction.receiptNumber, style = MaterialTheme.typography.titleMedium)
                    Text("${row.customerName} · ${row.customerMobile}")
                    Text("${row.loanCode} · ${row.transaction.type.replace('_', ' ')}")
                    Text(
                        "₹${row.transaction.amountDecimal} · ${row.transaction.method.replace('_', ' ')} · " +
                            Instant.ofEpochMilli(row.transaction.paymentDateEpoch)
                                .atZone(ZoneOffset.UTC).toLocalDate(),
                    )
                    TextButton(
                        enabled = validFilters,
                        onClick = {
                            pendingReceipt = row
                            receiptLauncher.launch(receiptFileName(row.transaction.receiptNumber))
                        },
                    ) { Text("Save PDF receipt") }
                }
            }
        }
    }
}

private fun receiptFileName(receiptNumber: String): String {
    val safe = receiptNumber.filter { it.isLetterOrDigit() || it == '-' || it == '_' }
    return "receipt-$safe.pdf"
}
