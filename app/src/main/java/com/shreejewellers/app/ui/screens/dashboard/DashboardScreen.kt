package com.shreejewellers.app.ui.screens.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.shreejewellers.app.data.repository.AppRepository

@Composable
fun DashboardScreen() {
    val context = LocalContext.current
    val repository = remember(context) { AppRepository(context) }
    val customerCount = repository.observeCustomerCount().collectAsState(initial = 0).value
    val activeLoanCount = repository.observeLoanCount().collectAsState(initial = 0).value
    val transactionCount = repository.observeTransactionCount().collectAsState(initial = 0).value

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text("SHREE JEWELLERS", style = MaterialTheme.typography.headlineMedium)
            Text("Offline loan records · stored on this device")
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CountCard("Customers", customerCount.toString(), Modifier.weight(1f))
                CountCard("Active loans", activeLoanCount.toString(), Modifier.weight(1f))
                CountCard("Ledger entries", transactionCount.toString(), Modifier.weight(1f))
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Getting started", style = MaterialTheme.typography.titleLarge)
                    Text("Register a customer, then create a loan and record its jewellery and disbursement.")
                    Text(
                        "This build records basic customer, loan, jewellery and payment data. " +
                            "It does not yet include complete reporting, backup/restore, reminders, or release validation for live business use.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

@Composable
private fun CountCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text(value, style = MaterialTheme.typography.titleLarge)
        }
    }
}
