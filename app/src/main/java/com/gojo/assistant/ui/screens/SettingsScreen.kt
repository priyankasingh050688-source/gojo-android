package com.gojo.assistant.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.gojo.assistant.data.ThemePreference
import com.gojo.assistant.data.db.MemoryItemEntity
import com.gojo.assistant.domain.model.GojoLanguage
import com.gojo.assistant.domain.model.SettingsTarget
import com.gojo.assistant.domain.model.WakeWordConfig
import com.gojo.assistant.ui.GojoUiState

@Composable
fun SettingsScreen(
    uiState: GojoUiState,
    memories: List<MemoryItemEntity>,
    onRefreshEnvironment: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRequestDefaultAssistant: () -> Unit,
    onOpenSettings: (SettingsTarget) -> Unit,
    onUpdateWakeWordConfig: (WakeWordConfig) -> Unit,
    onTogglePrivacyMode: (Boolean) -> Unit,
    onEmergencyStop: () -> Unit,
    onToggleConciseVoice: (Boolean) -> Unit,
    onSaveProvider: (Boolean, String, String, String?) -> Unit,
    onClearApiKey: () -> Unit,
    onAddMemory: (String) -> Unit,
    onConfirmMemory: (Long, Boolean) -> Unit,
    onDeleteMemory: (Long) -> Unit,
    onSelectTheme: (ThemePreference) -> Unit,
    onRequestClearAllData: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var providerEnabled by remember(uiState.providerConfig.enabled) {
        mutableStateOf(uiState.providerConfig.enabled)
    }
    var baseUrl by remember(uiState.providerConfig.baseUrl) {
        mutableStateOf(uiState.providerConfig.baseUrl)
    }
    var modelId by remember(uiState.providerConfig.modelId) {
        mutableStateOf(uiState.providerConfig.modelId)
    }
    var apiKeyInput by remember { mutableStateOf("") }
    var newMemoryInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = "Settings, Privacy & Diagnostics",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
        }

        // Emergency Stop & Privacy Mode
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Shield, contentDescription = null)
                        Spacer(Modifier.padding(4.dp))
                        Text("Privacy & Safety Controls", style = MaterialTheme.typography.titleMedium)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Privacy Mode", fontWeight = FontWeight.Medium)
                            Text(
                                "Pauses microphone, wake word, speech output, and cloud provider calls.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = uiState.privacyMode,
                            onCheckedChange = onTogglePrivacyMode,
                        )
                    }

                    Button(
                        onClick = onEmergencyStop,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                        ),
                    ) {
                        Icon(Icons.Rounded.Warning, contentDescription = null)
                        Spacer(Modifier.padding(4.dp))
                        Text("Emergency Stop (Mute, Stop Mic & Go Eco)")
                    }
                }
            }
        }

        // Runtime Device Diagnostics
        item {
            val snap = uiState.deviceSnapshot
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Runtime Device Audit", style = MaterialTheme.typography.titleMedium)
                        IconButton(onClick = onRefreshEnvironment) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh device telemetry")
                        }
                    }
                    if (snap == null) {
                        Text("Collecting device telemetry…")
                    } else {
                        Text("Device: ${snap.manufacturer} ${snap.model}", style = MaterialTheme.typography.bodyMedium)
                        Text("Android: ${snap.androidVersion} (API ${snap.apiLevel})", style = MaterialTheme.typography.bodyMedium)
                        Text("RAM: ${snap.availableRamMb} MB free / ${snap.totalRamMb} MB total", style = MaterialTheme.typography.bodyMedium)
                        Text("Storage: ${"%.1f".format(snap.availableStorageGb)} GB free / ${"%.1f".format(snap.totalStorageGb)} GB total", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Battery: ${snap.batteryPercent}%${if (snap.isCharging) " (Charging)" else ""} • Saver: ${if (snap.isBatterySaverOn) "ON" else "OFF"}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            "Thermal: ${snap.thermalLevel.label}" +
                                (snap.batteryTempCelsius?.let { " • Temp: ${"%.1f".format(it)}°C" } ?: ""),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text("Audio routes: ${snap.audioRoutes.joinToString()}", style = MaterialTheme.typography.bodySmall)
                        Text(
                            "Default Assistant: ${if (snap.isDefaultAssistant) "Verified active" else "Not set"}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (!snap.hasMicPermission) {
                                OutlinedButton(onClick = onRequestMicPermission, modifier = Modifier.weight(1f)) {
                                    Text("Grant Mic")
                                }
                            }
                            if (!snap.hasNotificationPermission) {
                                OutlinedButton(onClick = onRequestNotificationPermission, modifier = Modifier.weight(1f)) {
                                    Text("Grant Alerts")
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = onRequestDefaultAssistant,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(if (snap.isDefaultAssistant) "Assistant Verified" else "Set Default Assistant")
                            }
                            OutlinedButton(
                                onClick = { onOpenSettings(SettingsTarget.USAGE_ACCESS) },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(if (snap.hasUsageStatsAccess) "Usage Access ON" else "Usage Access")
                            }
                        }
                    }
                }
            }
        }

        // Wake Word ("Hey Gojo") Settings
        item {
            val wake = uiState.wakeWordConfig
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("“Hey Gojo” Wake Phrase", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Status: ${uiState.wakeWordStatus.label}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = uiState.wakeWordStatus.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Enable wake-phrase handling")
                        Switch(
                            checked = wake.enabled,
                            onCheckedChange = { onUpdateWakeWordConfig(wake.copy(enabled = it)) },
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Foreground microphone guard")
                            Text(
                                "Runs a visible notification service for local VAD capture. Does not upload audio.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = wake.backgroundServiceRequested,
                            onCheckedChange = { onUpdateWakeWordConfig(wake.copy(backgroundServiceRequested = it)) },
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Quiet hours (23:00 – 07:00)")
                        Switch(
                            checked = wake.quietHoursEnabled,
                            onCheckedChange = { onUpdateWakeWordConfig(wake.copy(quietHoursEnabled = it)) },
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Concise spoken replies")
                        Switch(
                            checked = uiState.conciseVoiceReplies,
                            onCheckedChange = onToggleConciseVoice,
                        )
                    }

                    Text("Sensitivity: ${(wake.sensitivity * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = wake.sensitivity,
                        onValueChange = { onUpdateWakeWordConfig(wake.copy(sensitivity = it)) },
                        valueRange = 0.2f..1.0f,
                    )

                    Text("Voice / Accent Handling", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(GojoLanguage.AUTO, GojoLanguage.ENGLISH, GojoLanguage.HINDI).forEach { lang ->
                            FilterChip(
                                selected = wake.language == lang,
                                onClick = { onUpdateWakeWordConfig(wake.copy(language = lang)) },
                                label = { Text(if (lang == GojoLanguage.AUTO) "Auto/Hinglish" else lang.name.lowercase().replaceFirstChar { it.uppercase() }) },
                            )
                        }
                    }
                }
            }
        }

        // Replaceable AI Provider Settings
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("AI Provider (Replaceable Adapter)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Leave disabled to run purely offline with GOJO's local engine. To connect a cloud LLM, provide your own HTTPS OpenAI-compatible endpoint, model ID, and API key (encrypted in Android Keystore).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Use remote AI provider")
                        Switch(checked = providerEnabled, onCheckedChange = { providerEnabled = it })
                    }
                    OutlinedTextField(
                        value = baseUrl,
                        onValueChange = { baseUrl = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("HTTPS Base URL (e.g., https://.../v1)") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = modelId,
                        onValueChange = { modelId = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Verified Model ID") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = {
                            Text(
                                if (uiState.providerConfig.apiKeyPresent) {
                                    "API Key (stored in Android Keystore — enter to replace)"
                                } else {
                                    "API Key"
                                },
                            )
                        },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                onSaveProvider(providerEnabled, baseUrl, modelId, apiKeyInput)
                                apiKeyInput = ""
                            },
                        ) {
                            Text("Save Provider")
                        }
                        if (uiState.providerConfig.apiKeyPresent) {
                            OutlinedButton(onClick = onClearApiKey) {
                                Text("Remove Key")
                            }
                        }
                    }
                }
            }
        }

        // Theme & Data Wipe
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Appearance & Data", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemePreference.entries.forEach { pref ->
                            FilterChip(
                                selected = uiState.themePreference == pref,
                                onClick = { onSelectTheme(pref) },
                                label = { Text(pref.name.lowercase().replaceFirstChar { it.uppercase() }) },
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onRequestClearAllData,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Clear All Local Data & Credentials", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        // Inspectable Memory Manager
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Inspectable Memory (${memories.size})", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = newMemoryInput,
                            onValueChange = { newMemoryInput = it },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("Add confirmed preference or goal…") },
                            singleLine = true,
                        )
                        Button(
                            onClick = {
                                if (newMemoryInput.isNotBlank()) {
                                    onAddMemory(newMemoryInput)
                                    newMemoryInput = ""
                                }
                            },
                        ) {
                            Text("Save")
                        }
                    }
                }
            }
        }

        items(memories, key = { it.id }) { mem ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(mem.content, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "${mem.source} • ${if (mem.confirmed) "Confirmed" else "Unconfirmed"} • ${(mem.confidence * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!mem.confirmed) {
                            TextButton(onClick = { onConfirmMemory(mem.id, true) }) {
                                Text("Confirm")
                            }
                        }
                        IconButton(onClick = { onDeleteMemory(mem.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete memory")
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
