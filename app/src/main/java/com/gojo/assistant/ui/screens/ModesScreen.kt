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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gojo.assistant.domain.model.HollowPurpleActionItem.ActionStatus
import com.gojo.assistant.domain.model.HollowPurpleState
import com.gojo.assistant.domain.model.ResourceProfile
import com.gojo.assistant.domain.model.SettingsTarget
import com.gojo.assistant.ui.GojoUiState

@Composable
fun ModesScreen(
    uiState: GojoUiState,
    onSelectProfile: (ResourceProfile) -> Unit,
    onActivateHollowPurple: () -> Unit,
    onExitHollowPurple: () -> Unit,
    onOpenGameUtility: () -> Unit,
    onOpenSettings: (SettingsTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = "Resource Profiles & Hollow Purple",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Profiles govern GOJO's own workload, background sync, and notifications safely. Android thermal limits and CPU/GPU protections remain intact.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Hollow Purple Hero / Inspector Card
        item {
            val report = uiState.hollowPurpleReport
            val isPurpleActive = uiState.activeProfile == ResourceProfile.HOLLOW_PURPLE
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (isPurpleActive) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                ),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Hollow Purple Safe Mode",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "State: ${report?.state?.name ?: HollowPurpleState.INACTIVE.name}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (isPurpleActive) {
                            OutlinedButton(onClick = onExitHollowPurple) {
                                Text("Exit Mode")
                            }
                        } else {
                            Button(
                                onClick = onActivateHollowPurple,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                ),
                            ) {
                                Text("Activate")
                            }
                        }
                    }

                    report?.thermalSafetyWarning?.let { warning ->
                        Text(
                            text = "Thermal Policy: $warning",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Medium,
                        )
                    }

                    if (report != null && report.actions.isNotEmpty()) {
                        Text(
                            text = "Verified Changes & Checks",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        report.actions.forEach { item ->
                            val badge = when (item.status) {
                                ActionStatus.APPLIED -> "APPLIED"
                                ActionStatus.PENDING_USER -> "MANUAL STEP"
                                ActionStatus.UNAVAILABLE -> "UNAVAILABLE"
                                ActionStatus.BLOCKED_THERMAL -> "THERMAL GUARD"
                            }
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "[$badge] ${item.title}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = item.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onOpenGameUtility) {
                                Text(uiState.deviceSnapshot?.gameUtilityLabel ?: "Battery Settings")
                            }
                            if (uiState.deviceSnapshot?.hasDndPolicyAccess == false) {
                                OutlinedButton(onClick = { onOpenSettings(SettingsTarget.DND_ACCESS) }) {
                                    Text("DND Access")
                                }
                            }
                        }
                    }
                }
            }
        }

        items(ResourceProfile.entries) { profile ->
            val selected = uiState.activeProfile == profile
            Card(
                onClick = { onSelectProfile(profile) },
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = profile.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "Sync: ${if (profile.allowsBackgroundSync) "Normal" else "Paused"} • Alerts: ${if (profile.deferNonUrgentNotifications) "Deferred" else "Normal"}",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    Text(
                        text = if (selected) "Active" else "Select",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
