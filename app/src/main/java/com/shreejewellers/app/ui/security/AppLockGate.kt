package com.shreejewellers.app.ui.security

import android.os.SystemClock
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.shreejewellers.app.security.SecurityManager
import com.shreejewellers.app.ui.theme.LocalBusinessName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val APP_IDLE_TIMEOUT_MILLIS = 5 * 60 * 1000L

@Composable
fun AppLockGate(
    activity: FragmentActivity,
    content: @Composable () -> Unit,
) {
    val context = activity.applicationContext
    val businessName = LocalBusinessName.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasPin by remember { mutableStateOf(SecurityManager.hasAppPin(context)) }
    var unlocked by remember { mutableStateOf(hasPin.not()) }
    var biometricEnabled by remember { mutableStateOf(SecurityManager.biometricUnlockEnabled(context)) }
    var lastInteraction by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var pin by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var enableBiometrics by remember { mutableStateOf(false) }
    var resettingPin by remember { mutableStateOf(false) }
    val currentHasPin by rememberUpdatedState(hasPin)
    val currentLastInteraction by rememberUpdatedState(lastInteraction)
    val biometricAvailable = remember(activity) {
        BiometricManager.from(activity).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
            BiometricManager.BIOMETRIC_SUCCESS
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (
                event == Lifecycle.Event.ON_START &&
                currentHasPin &&
                SystemClock.elapsedRealtime() - currentLastInteraction >= APP_IDLE_TIMEOUT_MILLIS
            ) {
                unlocked = false
                pin = ""
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(unlocked, hasPin) {
        while (unlocked && hasPin) {
            delay(1_000)
            if (SystemClock.elapsedRealtime() - lastInteraction >= APP_IDLE_TIMEOUT_MILLIS) {
                unlocked = false
                pin = ""
                error = "App locked after five minutes of inactivity."
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(unlocked) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial)
                        if (unlocked) lastInteraction = SystemClock.elapsedRealtime()
                    }
                }
            }
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        when {
            !hasPin || resettingPin -> {
                Text(
                    if (resettingPin) "Reset your app PIN" else "Set your app PIN",
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text("Choose a six-digit PIN. You will need it to open the app.")
                PinField("New six-digit PIN", pin) { pin = it.take(6).filter(Char::isDigit) }
                PinField("Confirm PIN", confirmation) { confirmation = it.take(6).filter(Char::isDigit) }
                if (biometricAvailable) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = enableBiometrics,
                            onCheckedChange = { enableBiometrics = it },
                        )
                        Text("Allow biometric unlock on this device")
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        if (pin.length != 6 || pin != confirmation) {
                            error = "Enter and confirm the same six-digit PIN."
                        } else {
                            val candidate = pin.toCharArray()
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) {
                                        SecurityManager.setAppPin(context, candidate, enableBiometrics)
                                    }
                                    hasPin = true
                                    resettingPin = false
                                    biometricEnabled = enableBiometrics
                                    unlocked = true
                                    lastInteraction = SystemClock.elapsedRealtime()
                                    pin = ""
                                    confirmation = ""
                                    error = null
                                } catch (failure: Exception) {
                                    error = failure.message ?: "Could not save the app PIN."
                                }
                            }
                        }
                    },
                ) { Text("Save PIN") }
            }
            unlocked -> content()
            else -> {
                Text("App locked", style = MaterialTheme.typography.headlineSmall)
                PinField("Six-digit PIN", pin) { pin = it.take(6).filter(Char::isDigit) }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val candidate = pin.toCharArray()
                        scope.launch {
                            val valid = withContext(Dispatchers.IO) {
                                SecurityManager.verifyAppPin(context, candidate)
                            }
                            if (valid) {
                                unlocked = true
                                lastInteraction = SystemClock.elapsedRealtime()
                                error = null
                                pin = ""
                            } else {
                                val remaining = withContext(Dispatchers.IO) {
                                    SecurityManager.pinLockoutRemainingMillis(context)
                                }
                                error = if (remaining > 0) {
                                    "Too many incorrect attempts. Try again in ${(remaining + 999) / 1000} seconds."
                                } else {
                                    "Incorrect PIN."
                                }
                                pin = ""
                            }
                        }
                    },
                ) { Text("Unlock") }
                if (biometricEnabled && biometricAvailable) {
                    Button(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            requestAuthentication(
                                activity = activity,
                                title = "Unlock $businessName",
                                allowDeviceCredential = false,
                                onSuccess = {
                                    unlocked = true
                                    lastInteraction = SystemClock.elapsedRealtime()
                                    error = null
                                },
                                onFailure = { error = it },
                            )
                        },
                    ) { Text("Use biometrics") }
                }
                androidx.compose.material3.TextButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        requestAuthentication(
                            activity = activity,
                            title = "Unlock $businessName",
                            allowDeviceCredential = true,
                            onSuccess = {
                                resettingPin = true
                                pin = ""
                                confirmation = ""
                                enableBiometrics = biometricEnabled
                                error = null
                            },
                            onFailure = { error = it },
                        )
                    },
                ) { Text("Forgot PIN? Verify phone lock to reset") }
            }
        }
    }
}

@Composable
private fun PinField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        visualTransformation = PasswordVisualTransformation(),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

private fun requestAuthentication(
    activity: FragmentActivity,
    title: String,
    allowDeviceCredential: Boolean,
    onSuccess: () -> Unit,
    onFailure: (String) -> Unit,
) {
    val prompt = BiometricPrompt(
        activity,
        ContextCompat.getMainExecutor(activity),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                onFailure(errString.toString())
            }
        },
    )
    val builder = BiometricPrompt.PromptInfo.Builder()
        .setTitle(title)
        .setSubtitle(
            if (allowDeviceCredential) "Verify your phone's screen lock to reset the app PIN."
            else "Confirm your identity to continue.",
        )
        .setAllowedAuthenticators(
            if (allowDeviceCredential) {
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            } else {
                BiometricManager.Authenticators.BIOMETRIC_STRONG
            },
        )
    if (!allowDeviceCredential) builder.setNegativeButtonText("Use PIN")
    val promptInfo = builder.build()
    prompt.authenticate(promptInfo)
}
