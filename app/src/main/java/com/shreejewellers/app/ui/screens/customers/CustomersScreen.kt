package com.shreejewellers.app.ui.screens.customers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import com.shreejewellers.app.data.entity.CustomerEntity
import com.shreejewellers.app.data.repository.AppRepository
import com.shreejewellers.app.ui.components.RecordAttachmentsDialog
import com.shreejewellers.app.ui.components.CustomerMessagingDialog
import kotlinx.coroutines.launch

@Composable
fun CustomersScreen() {
    val context = LocalContext.current
    val repository = remember(context) { AppRepository(context) }
    var searchText by remember { mutableStateOf("") }
    var showAddCustomer by remember { mutableStateOf(false) }
    var showArchived by remember { mutableStateOf(false) }
    var editingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var archiveTarget by remember { mutableStateOf<CustomerEntity?>(null) }
    var attachmentCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var messagingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val loans by remember(repository) { repository.observeLoans() }.collectAsState(initial = emptyList())
    var loanHistoryCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    val customersFlow = remember(repository, searchText, showArchived) {
        if (showArchived) repository.observeArchivedCustomers(searchText)
        else repository.observeCustomers(searchText)
    }
    val customers by customersFlow.collectAsState(initial = emptyList())

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Customers", style = MaterialTheme.typography.headlineMedium)
                Button(onClick = { showAddCustomer = true }) { Text("Add customer") }
            }
        }
        item {
            TextButton(onClick = { showArchived = !showArchived }) {
                Text(if (showArchived) "Show active customers" else "Show archived customers")
            }
        }
        item {
            OutlinedTextField(
                value = searchText,
                onValueChange = { searchText = it },
                label = { Text("Search name, mobile or customer ID") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
        }
        if (customers.isEmpty()) {
            item {
                Text(
                    if (searchText.isBlank()) "No customers registered yet. Add a customer to get started."
                    else "No customers match this search.",
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
        items(customers, key = { it.customerId }) { customer ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(customer.fullName, style = MaterialTheme.typography.titleLarge)
                    Text(customer.mobileNumber, style = MaterialTheme.typography.bodyMedium)
                    if (customer.address.isNotBlank()) Text(customer.address)
                    if (customer.city.isNotBlank() || customer.district.isNotBlank()) {
                        Text(listOf(customer.city, customer.district).filter(String::isNotBlank).joinToString(", "))
                    }
                    Text("Customer #${customer.customerId}", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (showArchived) {
                            TextButton(
                                onClick = {
                                    scope.launch {
                                        try {
                                            repository.setCustomerArchived(customer.customerId, archived = false)
                                            error = null
                                        } catch (failure: Exception) {
                                            error = failure.message ?: "Customer could not be restored."
                                        }
                                    }
                                },
                            ) { Text("Restore") }
                        } else {
                            TextButton(onClick = { editingCustomer = customer }) { Text("Edit") }
                            TextButton(onClick = { loanHistoryCustomer = customer }) { Text("Loan history") }
                            TextButton(onClick = { attachmentCustomer = customer }) { Text("Photos / files") }
                            TextButton(onClick = { messagingCustomer = customer }) { Text("Message") }
                            TextButton(onClick = { archiveTarget = customer }) { Text("Archive") }
                        }
                    }
                }
            }
        }
        error?.let { message ->
            item { Text(message, color = MaterialTheme.colorScheme.error) }
        }
    }

    if (showAddCustomer || editingCustomer != null) {
        AddCustomerDialog(
            repository = repository,
            customer = editingCustomer,
            onDismiss = {
                showAddCustomer = false
                editingCustomer = null
            },
            onSaved = {
                showAddCustomer = false
                editingCustomer = null
            },
        )
    }

    archiveTarget?.let { customer ->
        AlertDialog(
            onDismissRequest = { archiveTarget = null },
            title = { Text("Archive customer?") },
            text = { Text("This hides ${customer.fullName} from active customers. Their loan and payment history is kept.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        try {
                            repository.setCustomerArchived(customer.customerId, archived = true)
                            archiveTarget = null
                            error = null
                        } catch (failure: Exception) {
                            error = failure.message ?: "Customer could not be archived."
                        }
                    }
                }) { Text("Archive") }
            },
            dismissButton = {
                TextButton(onClick = { archiveTarget = null }) { Text("Cancel") }
            },
        )
    }

    attachmentCustomer?.let { customer ->
        RecordAttachmentsDialog(
            title = "${customer.fullName} · photos and documents",
            customerId = customer.customerId,
            repository = repository,
            customerWorkflow = true,
            onDismiss = { attachmentCustomer = null },
        )
    }

    loanHistoryCustomer?.let { customer ->
        val customerLoans = loans.filter { it.loan.customerId == customer.customerId }
            .sortedByDescending { it.loan.registrationDateEpoch }
        AlertDialog(
            onDismissRequest = { loanHistoryCustomer = null },
            title = { Text("${customer.fullName} · loan history") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 480.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (customerLoans.isEmpty()) {
                        Text("No loan cases are recorded for this customer.")
                    } else {
                        customerLoans.forEach { row ->
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                ),
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(row.loan.loanCode, style = MaterialTheme.typography.titleSmall)
                                    Text("Status: ${row.loan.status}")
                                    Text("Principal: ₹${"%.2f".format(java.util.Locale.US, row.loan.principalAmount)}")
                                    Text(
                                        "Registered: " +
                                            java.time.Instant.ofEpochMilli(row.loan.registrationDateEpoch)
                                                .atZone(java.time.ZoneOffset.UTC).toLocalDate(),
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { loanHistoryCustomer = null }) { Text("Done") }
            },
        )
    }

    messagingCustomer?.let { customer ->
        CustomerMessagingDialog(
            customer = customer,
            repository = repository,
            onDismiss = { messagingCustomer = null },
        )
    }
}

@Composable
private fun AddCustomerDialog(
    repository: AppRepository,
    customer: CustomerEntity?,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
) {
    var name by remember(customer) { mutableStateOf(customer?.fullName.orEmpty()) }
    var mobile by remember(customer) { mutableStateOf(customer?.mobileNumber.orEmpty()) }
    var alternateMobile by remember(customer) { mutableStateOf(customer?.alternateMobile.orEmpty()) }
    var whatsappNumber by remember(customer) { mutableStateOf(customer?.whatsappNumber.orEmpty()) }
    var address by remember(customer) { mutableStateOf(customer?.address.orEmpty()) }
    var city by remember(customer) { mutableStateOf(customer?.city.orEmpty()) }
    var district by remember(customer) { mutableStateOf(customer?.district.orEmpty()) }
    var pinCode by remember(customer) { mutableStateOf(customer?.pinCode.orEmpty()) }
    var remarks by remember(customer) { mutableStateOf(customer?.remarks.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(if (customer == null) "Register customer" else "Edit customer") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(name, { name = it }, label = { Text("Full name *") }, singleLine = true)
                OutlinedTextField(
                    mobile,
                    { mobile = it },
                    label = { Text("Mobile number *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                )
                OutlinedTextField(
                    alternateMobile,
                    { alternateMobile = it },
                    label = { Text("Alternate mobile") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                )
                OutlinedTextField(
                    whatsappNumber,
                    { whatsappNumber = it },
                    label = { Text("WhatsApp number") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                )
                OutlinedTextField(address, { address = it }, label = { Text("Address") })
                OutlinedTextField(city, { city = it }, label = { Text("Village / city") }, singleLine = true)
                OutlinedTextField(district, { district = it }, label = { Text("District") }, singleLine = true)
                OutlinedTextField(
                    pinCode,
                    { pinCode = it.filter(Char::isDigit).take(10) },
                    label = { Text("PIN code") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                )
                OutlinedTextField(remarks, { remarks = it }, label = { Text("Remarks") })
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
                            val record = CustomerEntity(
                                customerId = customer?.customerId ?: 0L,
                                fullName = name.trim(),
                                mobileNumber = mobile.trim(),
                                alternateMobile = alternateMobile.trim().ifBlank { null },
                                whatsappNumber = whatsappNumber.trim().ifBlank { null },
                                address = address.trim(),
                                city = city.trim(),
                                district = district.trim(),
                                pinCode = pinCode.trim(),
                                registrationDateEpoch = customer?.registrationDateEpoch
                                    ?: System.currentTimeMillis(),
                                remarks = remarks.trim().ifBlank { null },
                            )
                            if (customer == null) repository.addCustomer(record)
                            else repository.updateCustomer(record)
                            onSaved()
                        } catch (e: Exception) {
                            error = e.message ?: "Customer could not be saved."
                            saving = false
                        }
                    }
                },
            ) { Text(if (customer == null) "Save" else "Update") }
        },
        dismissButton = {
            TextButton(enabled = !saving, onClick = onDismiss) { Text("Cancel") }
        },
    )
}
