package com.gojo.assistant

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gojo.assistant.domain.model.ResourceProfile
import com.gojo.assistant.ui.GojoViewModel
import com.gojo.assistant.ui.screens.ActivityScreen
import com.gojo.assistant.ui.screens.ConversationScreen
import com.gojo.assistant.ui.screens.ModesScreen
import com.gojo.assistant.ui.screens.QuickActionsScreen
import com.gojo.assistant.ui.screens.SettingsScreen
import com.gojo.assistant.ui.theme.GojoTheme

private enum class GojoTab(val label: String) {
    CHAT("Chat"),
    ACTIONS("Actions"),
    MODES("Modes"),
    ACTIVITY("Activity"),
    SETTINGS("Settings"),
}

class MainActivity : ComponentActivity() {

    private val viewModel: GojoViewModel by viewModels()

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.refreshEnvironment()
        if (granted) {
            viewModel.startVoiceCapture()
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.refreshEnvironment()
    }

    private val defaultAssistantLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        viewModel.refreshEnvironment()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val messages by viewModel.messages.collectAsStateWithLifecycle()
            val memories by viewModel.memories.collectAsStateWithLifecycle()
            val activityLogs by viewModel.activityLogs.collectAsStateWithLifecycle()
            val reminders by viewModel.reminders.collectAsStateWithLifecycle()
            val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()

            GojoTheme(
                themePreference = uiState.themePreference,
                isHollowPurpleActive = uiState.activeProfile == ResourceProfile.HOLLOW_PURPLE,
            ) {
                GojoMainScaffold(
                    uiState = uiState,
                    onRequestMic = {
                        if (uiState.deviceSnapshot?.hasMicPermission == true) {
                            viewModel.startVoiceCapture()
                        } else {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    onRequestNotifications = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onRequestDefaultAssistant = {
                        runCatching {
                            defaultAssistantLauncher.launch(viewModel.buildDefaultAssistantIntent())
                        }.onFailure {
                            viewModel.openSystemSettings(com.gojo.assistant.domain.model.SettingsTarget.DEFAULT_ASSISTANT)
                        }
                    },
                    viewModel = viewModel,
                    messages = messages,
                    memories = memories,
                    activityLogs = activityLogs,
                    reminders = reminders,
                    voiceState = voiceState,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshEnvironment()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GojoMainScaffold(
    uiState: com.gojo.assistant.ui.GojoUiState,
    onRequestMic: () -> Unit,
    onRequestNotifications: () -> Unit,
    onRequestDefaultAssistant: () -> Unit,
    viewModel: GojoViewModel,
    messages: List<com.gojo.assistant.data.db.ConversationMessageEntity>,
    memories: List<com.gojo.assistant.data.db.MemoryItemEntity>,
    activityLogs: List<com.gojo.assistant.data.db.ActivityLogEntity>,
    reminders: List<com.gojo.assistant.data.db.ReminderEntity>,
    voiceState: com.gojo.assistant.platform.VoiceUiState,
) {
    var selectedTab by rememberSaveable { mutableStateOf(GojoTab.CHAT) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.statusBanner) {
        val msg = uiState.statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissBanner()
        }
    }

    uiState.pendingConfirmation?.let { pending ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissPendingConfirmation() },
            title = { Text(pending.title) },
            text = { Text(pending.description) },
            confirmButton = {
                TextButton(onClick = { viewModel.confirmPendingAction() }) {
                    Text("Confirm")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissPendingConfirmation() }) {
                    Text("Cancel")
                }
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (uiState.privacyMode) "GOJO • Privacy Mode" else "GOJO",
                        fontWeight = FontWeight.SemiBold,
                    )
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == GojoTab.CHAT,
                    onClick = { selectedTab = GojoTab.CHAT },
                    icon = { Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = null) },
                    label = { Text(GojoTab.CHAT.label) },
                )
                NavigationBarItem(
                    selected = selectedTab == GojoTab.ACTIONS,
                    onClick = { selectedTab = GojoTab.ACTIONS },
                    icon = { Icon(Icons.Rounded.Bolt, contentDescription = null) },
                    label = { Text(GojoTab.ACTIONS.label) },
                )
                NavigationBarItem(
                    selected = selectedTab == GojoTab.MODES,
                    onClick = { selectedTab = GojoTab.MODES },
                    icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null) },
                    label = { Text(GojoTab.MODES.label) },
                )
                NavigationBarItem(
                    selected = selectedTab == GojoTab.ACTIVITY,
                    onClick = { selectedTab = GojoTab.ACTIVITY },
                    icon = { Icon(Icons.Rounded.History, contentDescription = null) },
                    label = { Text(GojoTab.ACTIVITY.label) },
                )
                NavigationBarItem(
                    selected = selectedTab == GojoTab.SETTINGS,
                    onClick = { selectedTab = GojoTab.SETTINGS },
                    icon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                    label = { Text(GojoTab.SETTINGS.label) },
                )
            }
        },
    ) { innerPadding ->
        val modifier = Modifier.padding(innerPadding)
        when (selectedTab) {
            GojoTab.CHAT -> ConversationScreen(
                uiState = uiState,
                messages = messages,
                voiceState = voiceState,
                onSendMessage = { viewModel.submitUserInput(it, fromVoice = false) },
                onMicClick = onRequestMic,
                onStopVoiceAndSpeech = { viewModel.stopVoiceAndSpeech() },
                onToggleSpeakReplies = { viewModel.setSpeakReplies(it) },
                onActivateHollowPurple = { viewModel.activateHollowPurpleDirectly() },
                onExitHollowPurple = { viewModel.exitHollowPurpleDirectly() },
                onShareMessage = { viewModel.shareSummary(it) },
                modifier = modifier,
            )

            GojoTab.ACTIONS -> QuickActionsScreen(
                uiState = uiState,
                reminders = reminders,
                onActivateHollowPurple = {
                    viewModel.activateHollowPurpleDirectly()
                    selectedTab = GojoTab.MODES
                },
                onCheckDeviceStatus = {
                    viewModel.submitUserInput("Check device status", fromVoice = false)
                    selectedTab = GojoTab.CHAT
                },
                onOpenGameUtility = { viewModel.openGameUtility() },
                onPinShortcut = { viewModel.pinHomeShortcut() },
                onOpenSettings = { viewModel.openSystemSettings(it) },
                onLaunchApp = { viewModel.requestLaunchAppWithFeedback(it) },
                onCreateQuickReminder = { title, mins ->
                    viewModel.submitUserInput("Remind me in $mins minutes to $title", fromVoice = false)
                },
                modifier = modifier,
            )

            GojoTab.MODES -> ModesScreen(
                uiState = uiState,
                onSelectProfile = { viewModel.switchProfileDirectly(it) },
                onActivateHollowPurple = { viewModel.activateHollowPurpleDirectly() },
                onExitHollowPurple = { viewModel.exitHollowPurpleDirectly() },
                onOpenGameUtility = { viewModel.openGameUtility() },
                onOpenSettings = { viewModel.openSystemSettings(it) },
                modifier = modifier,
            )

            GojoTab.ACTIVITY -> ActivityScreen(
                logs = activityLogs,
                modifier = modifier,
            )

            GojoTab.SETTINGS -> SettingsScreen(
                uiState = uiState,
                memories = memories,
                onRefreshEnvironment = { viewModel.refreshEnvironment() },
                onRequestMicPermission = onRequestMic,
                onRequestNotificationPermission = onRequestNotifications,
                onRequestDefaultAssistant = onRequestDefaultAssistant,
                onOpenSettings = { viewModel.openSystemSettings(it) },
                onUpdateWakeWordConfig = { viewModel.updateWakeWordConfig(it) },
                onTogglePrivacyMode = { viewModel.togglePrivacyMode(it) },
                onEmergencyStop = { viewModel.emergencyStop() },
                onToggleConciseVoice = { viewModel.setConciseVoice(it) },
                onSaveProvider = { en, url, model, key -> viewModel.saveProviderSettings(en, url, model, key) },
                onClearApiKey = { viewModel.clearApiKey() },
                onAddMemory = { viewModel.addManualMemory(it) },
                onConfirmMemory = { id, confirmed -> viewModel.confirmMemory(id, confirmed) },
                onDeleteMemory = { viewModel.deleteMemory(it) },
                onSelectTheme = { viewModel.setThemePreference(it) },
                onRequestClearAllData = { viewModel.requestClearAllDataConfirmation() },
                modifier = modifier,
            )
        }
    }
}
