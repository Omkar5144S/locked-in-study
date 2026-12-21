package app.omkar.lockedin.nativeui.ui.settings
import app.omkar.lockedin.nativeui.ui.theme.GlassAlertDialog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.ai.AiKeyStore
import app.omkar.lockedin.nativeui.ai.ByokClient
import app.omkar.lockedin.nativeui.ai.ByokFailure
import app.omkar.lockedin.nativeui.ai.ByokProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Milestone C4: BYOK onboarding ("Settings -> AI Assistant").
 * No key: privacy promise + provider picker + masked key field + Validate.
 * Saved: "Connected to <provider>" + Change / Remove.
 */
@Composable
fun ByokOnboardingScreen(
    onChanged: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val keyStore = remember(context) { AiKeyStore(context) }
    var activeProvider by remember { mutableStateOf(keyStore.activeProvider()) }
    var editing by remember { mutableStateOf(activeProvider == null) }
    var provider by remember { mutableStateOf(activeProvider ?: ByokProvider.GEMINI) }
    var keyInput by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    var validating by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!editing && activeProvider != null) {
            Text(
                text = stringResource(R.string.byok_connected_to, activeProvider!!.displayName),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(R.string.byok_key_encrypted),
                style = MaterialTheme.typography.bodySmall
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(onClick = {
                    provider = activeProvider ?: ByokProvider.GEMINI
                    keyInput = ""
                    status = null
                    editing = true
                }) { Text(stringResource(R.string.byok_change)) }
                OutlinedButton(onClick = {
                    keyStore.removeKey(activeProvider ?: ByokProvider.GEMINI)
                    activeProvider = keyStore.activeProvider()
                    editing = activeProvider == null
                    keyInput = ""
                    status = context.getString(R.string.byok_key_removed)
                    isError = false
                    onChanged()
                }) { Text(stringResource(R.string.byok_remove)) }
            }
        } else {
            Text(
                text = stringResource(R.string.byok_privacy),
                style = MaterialTheme.typography.bodySmall
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ByokProvider.entries.forEach { p ->
                    val selected = provider == p
                    if (selected) {
                        Button(onClick = { provider = p; status = null }) { Text(p.displayName) }
                    } else {
                        OutlinedButton(onClick = { provider = p; status = null }) { Text(p.displayName) }
                    }
                }
            }
            OutlinedTextField(
                value = keyInput,
                onValueChange = { keyInput = it; status = null },
                label = { Text(stringResource(R.string.settings_byok_api_key, provider.displayName)) },
                singleLine = true,
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp)
            )
            TextButton(onClick = { showKey = !showKey }) {
                Text(
                    stringResource(
                        if (showKey) R.string.settings_byok_hide_key else R.string.settings_byok_show_key
                    )
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = !validating && keyInput.isNotBlank(),
                    onClick = {
                        validating = true
                        status = context.getString(R.string.byok_checking)
                        isError = false
                        val candidate = keyInput
                        val chosen = provider
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                ByokClient(keyStore).validateKey(chosen, candidate)
                            }
                            result.fold(
                                onSuccess = {
                                    if (keyStore.setKey(chosen, candidate)) {
                                        activeProvider = chosen
                                        editing = false
                                        keyInput = ""
                                        status = context.getString(
                                            R.string.byok_connected_to,
                                            chosen.displayName
                                        )
                                        isError = false
                                        onChanged()
                                    } else {
                                        status = context.getString(R.string.byok_store_failed)
                                        isError = true
                                    }
                                },
                                onFailure = { err ->
                                    status = when (err) {
                                        is ByokFailure.InvalidKey -> context.getString(R.string.byok_invalid_key)
                                        is ByokFailure.NetworkError -> context.getString(R.string.byok_unreachable)
                                        is ByokFailure.CircuitOpen -> context.getString(R.string.byok_circuit_open)
                                        is ByokFailure.ProviderError -> context.getString(
                                            R.string.byok_provider_error_code,
                                            err.code
                                        )
                                        else -> context.getString(R.string.byok_unreachable)
                                    }
                                    isError = true
                                }
                            )
                            validating = false
                        }
                    }
                ) { Text(stringResource(if (validating) R.string.byok_validating else R.string.byok_validate)) }
                OutlinedButton(
                    enabled = !validating,
                    onClick = {
                        provider = ByokProvider.entries.firstOrNull { it != provider } ?: ByokProvider.OPENAI
                        status = null
                    }
                ) { Text(stringResource(R.string.byok_switch_provider)) }
            }
        }
        status?.let { msg ->
            Spacer(Modifier.height(2.dp))
            Text(
                text = msg,
                style = MaterialTheme.typography.bodySmall,
                color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
        }
    }
}

/** Settings hub entry: "AI Assistant" opens the BYOK onboarding dialog. */
@Composable
fun ByokOnboardingDialog(
    onDismiss: () -> Unit,
    onChanged: () -> Unit = {}
) {
    val context = LocalContext.current
    val connected = remember(context) { AiKeyStore(context).activeProvider() }
    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.byok_dialog_title)) },
        text = {
            ByokOnboardingScreen(onChanged = onChanged, modifier = Modifier.padding(vertical = 4.dp))
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.byok_done)) }
        }
    )
}
