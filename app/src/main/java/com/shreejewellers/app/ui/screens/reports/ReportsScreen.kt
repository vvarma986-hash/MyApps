package com.shreejewellers.app.ui.screens.reports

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import com.shreejewellers.app.data.dao.LedgerReportRow
import com.shreejewellers.app.data.repository.AppRepository
import com.shreejewellers.app.ui.theme.LocalBusinessName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeParseException

@Composable
fun ReportsScreen() {
    val context = LocalContext.current
    val repository = remember(context) { AppRepository(context) }
    val scope = rememberCoroutineScope()
    val businessName = LocalBusinessName.current
    val customers = repository.observeCustomerCount().collectAsState(initial = 0).value
    val loans = repository.observeLoanCount().collectAsState(initial = 0).value
    val transactions = repository.observeTransactionCount().collectAsState(initial = 0).value
    val today = remember { LocalDate.now(ZoneId.systemDefault()) }
    var fromDate by remember { mutableStateOf(today.withDayOfMonth(1).toString()) }
    var throughDate by remember { mutableStateOf(today.toString()) }
    var reportStart by remember { mutableStateOf<LocalDate?>(null) }
    var reportEnd by remember { mutableStateOf<LocalDate?>(null) }
    var reportRows by remember { mutableStateOf<List<LedgerReportRow>?>(null) }
    var summary by remember { mutableStateOf<LedgerReportSummary?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf<String?>(null) }

    fun export(uri: Uri?, pdf: Boolean) {
        val rows = reportRows
        val totals = summary
        val start = reportStart
        val end = reportEnd
        if (uri == null || rows == null || totals == null || start == null || end == null) return
        scope.launch {
            loading = true
            error = null
            status = null
            try {
                withContext(Dispatchers.IO) {
                    val output = context.contentResolver.openOutputStream(uri, "wt")
                        ?: throw IllegalStateException("Could not open the selected export destination.")
                    output.use {
                        if (pdf) ReportExporter.writePdf(it, start, end, rows, totals, businessName)
                        else ReportExporter.writeCsv(it, start, end, rows, totals)
                    }
                }
                status = if (pdf) "PDF report saved." else "CSV report saved."
            } catch (failure: Exception) {
                error = failure.message ?: "Report could not be exported."
            } finally {
                loading = false
            }
        }
    }

    val csvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri -> export(uri, pdf = false) }
    val pdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf"),
    ) { uri -> export(uri, pdf = true) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Text("Ledger overview", style = MaterialTheme.typography.headlineMedium) }
        item { ReportCard("Active customer records", customers.toString()) }
        item { ReportCard("Active loans", loans.toString()) }
        item { ReportCard("Immutable ledger entries", transactions.toString()) }
        item {
            Text("Enter dates as YYYY-MM-DD. The end date is included.", style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = fromDate,
                    onValueChange = { fromDate = it },
                    label = { Text("From") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = throughDate,
                    onValueChange = { throughDate = it },
                    label = { Text("Through") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                )
            }
        }
        item {
            Button(
                enabled = !loading,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val start = try {
                        LocalDate.parse(fromDate)
                    } catch (_: DateTimeParseException) {
                        error = "Enter the start date as YYYY-MM-DD."
                        return@Button
                    }
                    val end = try {
                        LocalDate.parse(throughDate)
                    } catch (_: DateTimeParseException) {
                        error = "Enter the end date as YYYY-MM-DD."
                        return@Button
                    }
                    if (end.isBefore(start)) {
                        error = "The end date must be on or after the start date."
                        return@Button
                    }
                    loading = true
                    error = null
                    status = null
                    scope.launch {
                        try {
                            val zone = ZoneId.systemDefault()
                            val startMillis = start.atStartOfDay(zone).toInstant().toEpochMilli()
                            val endMillis = end.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
                            val rows = repository.getLedgerReportRows(startMillis, endMillis)
                            reportRows = rows
                            summary = LedgerReportSummary.from(rows)
                            reportStart = start
                            reportEnd = end
                        } catch (failure: Exception) {
                            error = failure.message ?: "Report could not be loaded."
                        } finally {
                            loading = false
                        }
                    }
                },
            ) { Text("Load date-filtered ledger") }
        }
        if (loading) item { CircularProgressIndicator() }
        error?.let { message -> item { Text(message, color = MaterialTheme.colorScheme.error) } }
        status?.let { message -> item { Text(message, color = MaterialTheme.colorScheme.primary) } }
        summary?.let { totals ->
            item { ReportCard("Disbursed in period", totals.disbursed.toPlainString()) }
            item { ReportCard("Principal collected (net of reversals)", totals.principalCollected.toPlainString()) }
            item { ReportCard("Interest collected (net of reversals)", totals.interestCollected.toPlainString()) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = !loading,
                        modifier = Modifier.weight(1f),
                        onClick = { csvLauncher.launch("ledger-report.csv") },
                    ) { Text("Export CSV") }
                    Button(
                        enabled = !loading,
                        modifier = Modifier.weight(1f),
                        onClick = { pdfLauncher.launch("ledger-report.pdf") },
                    ) { Text("Export PDF") }
                }
            }
            item {
                Text(
                    "This operational ledger summary is not an accounting reconciliation or statutory report. " +
                        "Verify totals against your records before relying on them.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (reportRows.isNullOrEmpty()) {
                item { Text("No ledger entries in this date range.") }
            } else {
                items(reportRows.orEmpty(), key = { it.transactionId }) { row ->
                    ReportTransactionCard(row)
                }
            }
        }
    }
}

@Composable
private fun ReportTransactionCard(row: LedgerReportRow) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text("${row.customerName} · ${row.loanCode}", style = MaterialTheme.typography.titleMedium)
            Text("${row.type} · ${row.amount} · ${row.method}")
            Text("Receipt ${row.receiptNumber}", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ReportCard(title: String, value: String) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(value, style = MaterialTheme.typography.titleLarge)
        }
    }
}
