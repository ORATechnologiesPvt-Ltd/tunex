package com.zyvo.tunex.feature.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.app.NotificationManagerCompat
import com.zyvo.tunex.accessibility.TuneXAccessibilityService
import com.zyvo.tunex.ai.ProviderCatalog
import com.zyvo.tunex.core.AiSettings
import com.zyvo.tunex.core.TuneXRuntime
import com.zyvo.tunex.server.TuneXForegroundService
import com.zyvo.tunex.ui.theme.Danger
import com.zyvo.tunex.ui.theme.TextDim
import com.zyvo.tunex.ui.theme.TextPrimary
import com.zyvo.tunex.ui.theme.TextSecondary

@Composable
fun SettingsScreen(
    settings: AiSettings,
    onSave: (AiSettings, String?) -> Unit,
    onRequestCapture: () -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var provider by remember(settings.providerId) { mutableStateOf(settings.providerId) }
    var baseUrl by remember(settings.baseUrl) { mutableStateOf(settings.baseUrl) }
    var model by remember(settings.model) { mutableStateOf(settings.model) }
    var key by remember { mutableStateOf("") }
    var vision by remember(settings.useVision) { mutableStateOf(settings.useVision) }
    var voice by remember(settings.voiceEnabled) { mutableStateOf(settings.voiceEnabled) }
    var speak by remember(settings.speakResults) { mutableStateOf(settings.speakResults) }
    var confirmClear by remember { mutableStateOf(false) }
    val server by TuneXRuntime.serverRunning.collectAsState()
    val captureReady by TuneXRuntime.captureConsent.collectAsState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("SETTINGS", style = MaterialTheme.typography.labelSmall, color = TextDim)

        Section("AI provider") {
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                ProviderCatalog.presets.forEach { preset ->
                    FilterChip(
                        selected = provider == preset.id,
                        onClick = {
                            provider = preset.id
                            baseUrl = preset.baseUrl
                            model = preset.exampleModel
                            vision = preset.vision
                        },
                        label = { Text(preset.label) },
                        modifier = Modifier.padding(end = 8.dp)
                    )
                }
            }
            val preset = ProviderCatalog.byId(provider)
            Text(preset.note, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            Field("Base URL", baseUrl) { baseUrl = it }
            Field("Model ID", model) { model = it }
            OutlinedTextField(
                value = key,
                onValueChange = { key = it },
                label = { Text(if (settings.hasKey) "API key (saved — leave blank to keep)" else "API key") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth()
            )
            if (settings.hasKey) {
                TextButton(onClick = { onSave(settings, "") }) {
                    Text("Remove saved key", color = Danger)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = vision, onCheckedChange = { vision = it })
                Text("Send screenshots to the vision provider", color = TextSecondary)
            }
        }

        Section("Voice") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = voice, onCheckedChange = { voice = it })
                Text("Enable voice input", color = TextSecondary)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = speak, onCheckedChange = { speak = it })
                Text("Speak task results", color = TextSecondary)
            }
        }

        Section("Permissions & runtime") {
            StatusRow("Accessibility", TuneXAccessibilityService.isEnabled(context)) {
                context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            StatusRow("Screen capture", captureReady, onRequestCapture)
            StatusRow("Notifications", NotificationManagerCompat.from(context).areNotificationsEnabled()) {
                context.startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                )
            }
            StatusRow("Microphone", ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(Uri.fromParts("package", context.packageName, null)))
            }
            StatusRow("Local server $HOST:$PORT", server) {
                if (server) TuneXForegroundService.stop(context) else TuneXForegroundService.start(context)
            }
        }

        Section("Memory & privacy") {
            Text(
                "History stores tasks, steps and conversations locally. Never passwords, PINs or payment data.",
                style = MaterialTheme.typography.bodyMedium, color = TextSecondary
            )
            OutlinedButton(onClick = { confirmClear = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Clear all history", color = Danger)
            }
        }

        Button(
            onClick = {
                onSave(
                    settings.copy(
                        providerId = provider, baseUrl = baseUrl, model = model,
                        useVision = vision, voiceEnabled = voice, speakResults = speak
                    ),
                    key.ifBlank { null }
                )
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
        ) { Text("Save settings") }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear history?") },
            text = { Text("This removes all local tasks, steps and conversations.") },
            confirmButton = { TextButton(onClick = { onClearHistory(); confirmClear = false }) { Text("Clear", color = Danger) } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } }
        )
    }
}

private const val HOST = "127.0.0.1"
private const val PORT = "8787"

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title.uppercase(), style = MaterialTheme.typography.labelSmall, color = TextDim)
        content()
    }
}

@Composable
private fun Field(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun StatusRow(label: String, ok: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = TextPrimary, style = MaterialTheme.typography.bodyMedium)
        TextButton(onClick = onClick) {
            Text(if (ok) "ON" else "SET UP", color = if (ok) Color.White else Danger)
        }
    }
}

