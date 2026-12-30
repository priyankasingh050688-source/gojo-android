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
import androidx.compose.material.icons.rounded.AddAlert
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gojo.assistant.data.db.ReminderEntity
import com.gojo.assistant.domain.model.SettingsTarget
import com.gojo.assistant.platform.InstalledAppEntry
import com.gojo.assistant.ui.GojoUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun QuickActionsScreen(
    uiState: GojoUiState,
    reminders: List<ReminderEntity>,
    onActivateHollowPurple: () -> Unit,
    onCheckDeviceStatus: () -> Unit,
    onOpenGameUtility: () -> Unit,
    onPinShortcut: () -> Unit,
    onOpenSettings: (SettingsTarget) -> Unit,
    onLaunchApp: (InstalledAppEntry) -> Unit,
    onCreateQuickReminder: (String, Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var appFilter by remember { mutableStateOf("") }
    var reminderTitle by remember { mutableStateOf("") }

    val filteredApps = remember(uiState.installedApps, appFilter) {
        val q = appFilter.trim().lowercase()
        val list = if (q.isEmpty()) uiState.installedApps else {
            uiState.installedApps.filter {
                it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
            }
        }
        list.take(16)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = "Quick Actions",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "One-tap phone shortcuts using supported Android intents. No permanent screen overlay required.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Assistant & Summoning", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onActivateHollowPurple,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                            Spacer(Modifier.padding(4.dp))
                            Text("Hollow Purple")
                        }
                        FilledTonalButton(
                            onClick = onCheckDeviceStatus,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.BatteryChargingFull, contentDescription = null)
                            Spacer(Modifier.padding(4.dp))
                            Text("Device Check")
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onPinShortcut,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.PushPin, contentDescription = null)
                            Spacer(Modifier.padding(4.dp))
                            Text("Pin Shortcut")
                        }
                        OutlinedButton(
                            onClick = onOpenGameUtility,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.SportsEsports, contentDescription = null)
                            Spacer(Modifier.padding(4.dp))
                            Text(uiState.deviceSnapshot?.gameUtilityLabel ?: "Battery Settings")
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { onOpenSettings(SettingsTarget.DEFAULT_ASSISTANT) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Default Assistant")
                        }
                        OutlinedButton(
                            onClick = { onOpenSettings(SettingsTarget.DND_ACCESS) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("DND Access")
                        }
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Quick Reminder (15 min)", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = reminderTitle,
                            onValueChange = { reminderTitle = it },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("e.g., Check build or hydrate") },
                            singleLine = true,
                        )
                        Button(
                            onClick = {
                                val title = reminderTitle.trim().ifBlank { "GOJO Check-in" }
                                onCreateQuickReminder(title, 15L)
                                reminderTitle = ""
                            },
                        ) {
                            Icon(Icons.Rounded.AddAlert, contentDescription = "Set reminder")
                        }
                    }
                    if (reminders.isNotEmpty()) {
                        val fmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
                        reminders.take(4).forEach { rem ->
                            Text(
                                text = "• ${rem.title} (${fmt.format(Date(rem.triggerAtMillis))}) — ${rem.status}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Apps, contentDescription = null)
                        Spacer(Modifier.padding(4.dp))
                        Text(
                            text = "Launch Installed Apps (${uiState.installedApps.size})",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    OutlinedTextField(
                        value = appFilter,
                        onValueChange = { appFilter = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Filter installed apps or games…") },
                        singleLine = true,
                    )
                }
            }
        }

        items(filteredApps, key = { it.packageName }) { app ->
            Card(
                onClick = { onLaunchApp(app) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(app.label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        Text(
                            app.packageName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = "Open",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
