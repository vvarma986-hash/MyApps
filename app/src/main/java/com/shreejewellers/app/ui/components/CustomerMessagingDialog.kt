package com.shreejewellers.app.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.shreejewellers.app.data.entity.CustomerEntity
import com.shreejewellers.app.data.entity.AuditLogEntity
import com.shreejewellers.app.data.repository.AppRepository
import com.shreejewellers.app.ui.theme.LocalBusinessName
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun CustomerMessagingDialog(
    customer: CustomerEntity,
    repository: AppRepository,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val businessName = LocalBusinessName.current
    val scope = rememberCoroutineScope()
    var consentGranted by remember { mutableStateOf(false) }
    var history by remember { mutableStateOf<List<AuditLogEntity>>(emptyList()) }
    var smsMessage by remember(customer.customerId) { mutableStateOf("") }
    var whatsAppMessage by remember(customer.customerId) { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(true) }

    LaunchedEffect(customer.customerId) {
        try {
            consentGranted = repository.hasCustomerMessageConsent(customer.customerId)
            history = repository.customerMessageHistory(customer.customerId)
            val defaultSms = repository.getAppSetting(AppRepository.SETTING_SMS_TEMPLATE)
                ?: AppRepository.DEFAULT_SMS_TEMPLATE
            val defaultWhatsApp = repository.getAppSetting(AppRepository.SETTING_WHATSAPP_TEMPLATE)
                ?: AppRepository.DEFAULT_WHATSAPP_TEMPLATE
            smsMessage = defaultSms.renderReminder(customer.fullName, businessName)
            whatsAppMessage = defaultWhatsApp.renderReminder(customer.fullName, businessName)
        } catch (failure: Exception) {
            error = failure.message ?: "Messaging settings could not be loaded."
        } finally {
            busy = false
        }
    }

    fun setConsent(granted: Boolean) {
        scope.launch {
            busy = true
            error = null
            try {
                repository.setCustomerMessageConsent(customer.customerId, granted)
                consentGranted = granted
                status = if (granted) "Consent recorded." else "Consent revoked."
            } catch (failure: Exception) {
                error = failure.message ?: "Consent could not be updated."
            } finally {
                busy = false
            }
        }
    }

    fun openDraft(channel: String) {
        if (!consentGranted) {
            error = "Record the customer's consent before preparing a message."
            return
        }
        scope.launch {
            busy = true
            error = null
            status = null
            try {
                val draft = if (channel == "SMS") smsMessage else whatsAppMessage
                val intent = context.messageIntent(customer, channel, draft)
                check(intent.resolveActivity(context.packageManager) != null) {
                    if (channel == "SMS") "No SMS app is available on this device."
                    else "No app can open this WhatsApp handoff."
                }
                repository.recordCustomerMessageHandoff(customer.customerId, channel)
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                history = repository.customerMessageHistory(customer.customerId)
                status = "Draft opened in $channel. The app cannot verify whether it was sent."
            } catch (failure: Exception) {
                error = failure.message ?: "Message draft could not be opened."
            } finally {
                busy = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Contact ${customer.fullName}") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 540.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    if (consentGranted) {
                        "Consent is recorded. Messages are only prepared for you to review and send."
                    } else {
                        "Before continuing, confirm the customer has agreed to receive messages."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
                TextButton(enabled = !busy, onClick = { setConsent(!consentGranted) }) {
                    Text(if (consentGranted) "Revoke consent" else "I confirm consent; enable messaging")
                }
                OutlinedTextField(
                    value = smsMessage,
                    onValueChange = { smsMessage = it },
                    label = { Text("SMS message draft") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                )
                OutlinedTextField(
                    value = whatsAppMessage,
                    onValueChange = { whatsAppMessage = it },
                    label = { Text("WhatsApp message draft") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                )
                TextButton(
                    enabled = !busy && consentGranted,
                    onClick = { openDraft("SMS") },
                ) { Text("Open SMS draft · ${customer.mobileNumber}") }
                val whatsappNumber = customer.whatsappNumber?.takeIf(String::isNotBlank)
                    ?: customer.mobileNumber
                TextButton(
                    enabled = !busy && consentGranted,
                    onClick = { openDraft("WHATSAPP") },
                ) { Text("Open WhatsApp · $whatsappNumber") }
                if (busy) Text("Working…", style = MaterialTheme.typography.bodySmall)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                status?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
                Text("Recent handoffs", style = MaterialTheme.typography.titleSmall)
                if (history.isEmpty()) {
                    Text("No messages have been handed off.")
                } else {
                    history.forEach { entry ->
                        Text(
                            "${entry.action.replace('_', ' ')} · " +
                                Instant.ofEpochMilli(entry.createdAtEpoch)
                                    .atZone(ZoneId.systemDefault())
                                    .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Text(
                        "Handoff history does not prove delivery or receipt.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

private fun String.renderReminder(customerName: String, storeName: String): String =
    replace("{customerName}", customerName)
        .replace("{storeName}", storeName)

private fun Context.messageIntent(customer: CustomerEntity, channel: String, message: String): Intent {
    val number = if (channel == "WHATSAPP") {
        customer.whatsappNumber?.takeIf(String::isNotBlank) ?: customer.mobileNumber
    } else {
        customer.mobileNumber
    }
    require(number.isNotBlank()) { "Customer does not have a phone number for this channel." }
    return if (channel == "SMS") {
        Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", number, null))
            .putExtra("sms_body", message)
    } else {
        val digits = number.filter(Char::isDigit)
        val internationalNumber = if (digits.length == 10) "91$digits" else digits
        require(internationalNumber.length >= 11) {
            "Enter a WhatsApp number with its country code."
        }
        Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://wa.me/$internationalNumber?text=${Uri.encode(message)}"),
        )
    }
}
