package com.gojo.assistant.ui

import android.app.Application
import android.os.Build
import android.os.PowerManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gojo.assistant.GojoApplication
import com.gojo.assistant.data.ThemePreference
import com.gojo.assistant.data.db.ActivityLogEntity
import com.gojo.assistant.data.db.ConversationMessageEntity
import com.gojo.assistant.data.db.MemoryItemEntity
import com.gojo.assistant.domain.model.AssistantIntent
import com.gojo.assistant.domain.model.GojoLanguage
import com.gojo.assistant.domain.model.HollowPurpleReport
import com.gojo.assistant.domain.model.HollowPurpleState
import com.gojo.assistant.domain.model.ResourceProfile
import com.gojo.assistant.domain.model.RuntimeDeviceSnapshot
import com.gojo.assistant.domain.model.SettingsTarget
import com.gojo.assistant.domain.model.WakeWordConfig
import com.gojo.assistant.domain.model.WakeWordStatus
import com.gojo.assistant.domain.nlp.GojoCommandParser
import com.gojo.assistant.domain.provider.ActionPolicyValidator
import com.gojo.assistant.domain.provider.AssistantContext
import com.gojo.assistant.domain.provider.ConfirmationActionType
import com.gojo.assistant.domain.provider.PendingConfirmation
import com.gojo.assistant.domain.provider.ProviderConfig
import com.gojo.assistant.platform.InstalledAppEntry
import com.gojo.assistant.service.GojoWakeWordForegroundService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class GojoUiState(
    val activeProfile: ResourceProfile = ResourceProfile.BALANCED,
    val hollowPurpleReport: HollowPurpleReport? = null,
    val deviceSnapshot: RuntimeDeviceSnapshot? = null,
    val wakeWordConfig: WakeWordConfig = WakeWordConfig(),
    val wakeWordStatus: WakeWordStatus = WakeWordStatus.DISABLED,
    val privacyMode: Boolean = false,
    val speakRepliesEnabled: Boolean = true,
    val conciseVoiceReplies: Boolean = true,
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val providerConfig: ProviderConfig = ProviderConfig(),
    val isGeneratingReply: Boolean = false,
    val installedApps: List<InstalledAppEntry> = emptyList(),
    val pendingConfirmation: PendingConfirmation? = null,
    val statusBanner: String? = null,
)

class GojoViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as GojoApplication).container
    private val db = container.database
    private val prefs = container.preferences
    private val creds = container.credentialStore
    private val telemetry = container.telemetryCollector
    private val hollowPurple = container.hollowPurpleController
    private val phoneActions = container.phoneActionExecutor
    val voiceController = container.voiceController
    private val wakeWord = container.wakeWordManager

    val messages = db.conversationDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val memories = db.memoryDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activityLogs = db.activityDao().observeRecent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val reminders = db.reminderDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val voiceState = voiceController.state

    private val _uiState = MutableStateFlow(
        GojoUiState(
            activeProfile = prefs.activeProfile,
            wakeWordConfig = prefs.getWakeWordConfig(),
            privacyMode = prefs.privacyMode,
            speakRepliesEnabled = prefs.speakRepliesEnabled,
            conciseVoiceReplies = prefs.conciseVoiceReplies,
            themePreference = prefs.themePreference,
            providerConfig = prefs.getProviderConfig(creds.hasApiKey()),
        ),
    )
    val uiState: StateFlow<GojoUiState> = _uiState.asStateFlow()

    private var thermalListenerRegistered = false
    private val thermalListener: Any? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        PowerManager.OnThermalStatusChangedListener { status ->
            onThermalStatusChanged(status)
        }
    } else {
        null
    }

    init {
        refreshEnvironment(recordLaunch = !prefs.firstLaunchRecorded)
        observeForegroundServiceState()
        registerThermalObserver()
        seedGreetingIfEmpty()
    }

    private fun seedGreetingIfEmpty() {
        viewModelScope.launch {
            if (db.conversationDao().getRecent(1).isEmpty()) {
                db.conversationDao().insert(
                    ConversationMessageEntity(
                        role = "assistant",
                        content = "Hello, I'm GOJO. Summon me anytime via shortcut, Quick Settings tile, or \"Hey Gojo\" when enabled. Say \"Gojo, Hollow Purple\" to safely prepare your phone for gaming or heavy tasks.",
                        providerLabel = "GOJO System",
                    ),
                )
            }
        }
    }

    private fun observeForegroundServiceState() {
        viewModelScope.launch {
            combine(
                GojoWakeWordForegroundService.isRunning,
                _uiState,
            ) { serviceRunning, current ->
                serviceRunning to current
            }.collect { (serviceRunning, current) ->
                val snap = current.deviceSnapshot ?: return@collect
                val updatedWake = wakeWord.evaluateStatus(
                    config = current.wakeWordConfig,
                    snapshot = snap,
                    privacyMode = current.privacyMode,
                    activeProfile = current.activeProfile,
                    foregroundSessionActive = true,
                    serviceRunning = serviceRunning,
                )
                if (updatedWake != current.wakeWordStatus) {
                    _uiState.value = current.copy(wakeWordStatus = updatedWake)
                }
            }
        }
    }

    private fun registerThermalObserver() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !thermalListenerRegistered) {
            val pm = getApplication<Application>().getSystemService(PowerManager::class.java)
            val listener = thermalListener as? PowerManager.OnThermalStatusChangedListener
            if (pm != null && listener != null) {
                pm.addThermalStatusListener(listener)
                thermalListenerRegistered = true
            }
        }
    }

    private fun onThermalStatusChanged(status: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            status >= PowerManager.THERMAL_STATUS_SEVERE &&
            _uiState.value.activeProfile != ResourceProfile.ECO
        ) {
            hollowPurple.switchProfile(ResourceProfile.ECO)
            viewModelScope.launch {
                logActivity(
                    category = "SYSTEM",
                    title = "Thermal safety step-down",
                    detail = "Android reported severe thermal pressure. GOJO stepped down to Eco mode automatically.",
                    status = "VERIFIED",
                )
            }
            refreshEnvironment(recordLaunch = false)
        }
    }

    fun refreshEnvironment(recordLaunch: Boolean = false) {
        viewModelScope.launch {
            val snap = withContext(Dispatchers.IO) { telemetry.collect() }
            val apps = withContext(Dispatchers.IO) { phoneActions.queryLaunchableApps() }
            val wakeStatus = wakeWord.evaluateStatus(
                config = prefs.getWakeWordConfig(),
                snapshot = snap,
                privacyMode = prefs.privacyMode,
                activeProfile = prefs.activeProfile,
                foregroundSessionActive = true,
                serviceRunning = GojoWakeWordForegroundService.isRunning.value,
            )
            _uiState.value = _uiState.value.copy(
                activeProfile = prefs.activeProfile,
                deviceSnapshot = snap,
                wakeWordConfig = prefs.getWakeWordConfig(),
                wakeWordStatus = wakeStatus,
                installedApps = apps,
                providerConfig = prefs.getProviderConfig(creds.hasApiKey()),
            )
            if (recordLaunch) {
                prefs.firstLaunchRecorded = true
                logActivity(
                    category = "SYSTEM",
                    title = "Runtime device audit",
                    detail = "${snap.manufacturer} ${snap.model} • Android ${snap.androidVersion} (API ${snap.apiLevel}) • ${snap.availableRamMb}/${snap.totalRamMb} MB RAM • Battery ${snap.batteryPercent}% • Thermal: ${snap.thermalLevel.label}",
                    status = "VERIFIED",
                )
            }
        }
    }

    fun submitUserInput(rawText: String, fromVoice: Boolean = false) {
        val cleaned = ActionPolicyValidator.sanitizeUntrustedText(rawText)
        if (cleaned.isBlank()) return

        viewModelScope.launch {
            db.conversationDao().insert(
                ConversationMessageEntity(role = "user", content = cleaned),
            )

            val intent = GojoCommandParser.parse(cleaned)
            when (intent) {
                is AssistantIntent.ActivateHollowPurple -> handleActivateHollowPurple(fromVoice)
                is AssistantIntent.ExitHollowPurple -> handleExitHollowPurple(fromVoice)
                is AssistantIntent.SwitchProfile -> handleSwitchProfile(intent.profile, fromVoice)
                is AssistantIntent.CheckDeviceStatus -> handleDeviceStatus(fromVoice)
                is AssistantIntent.StopSpeaking -> {
                    voiceController.stopSpeaking()
                    voiceController.stopListening()
                    insertAssistantMessage("Paused audio output.", "GOJO Voice", speak = false)
                }
                is AssistantIntent.ShowHelp -> handleHelp(fromVoice)
                is AssistantIntent.OpenSettings -> {
                    val label = when (intent.target) {
                        SettingsTarget.DEFAULT_ASSISTANT -> "Default Assistant Settings"
                        SettingsTarget.DND_ACCESS -> "Do Not Disturb Access Settings"
                        SettingsTarget.USAGE_ACCESS -> "Usage Access Settings"
                        SettingsTarget.BATTERY_SAVER -> "Battery Saver Settings"
                        SettingsTarget.APP_DETAILS -> "GOJO App Settings"
                    }
                    phoneActions.openSettings(intent.target)
                    logActivity("PHONE_ACTION", "Opened $label", "User-requested settings screen", "VERIFIED")
                    insertAssistantMessage("Opened $label.", "GOJO Actions", speak = fromVoice)
                }
                is AssistantIntent.OpenApp -> handleOpenApp(intent.appQuery, fromVoice)
                is AssistantIntent.CreateReminder -> handleCreateReminder(intent.title, intent.delayMinutes, fromVoice)
                is AssistantIntent.SaveMemory -> handleSaveMemory(intent.fact, fromVoice)
                is AssistantIntent.GeneralQuery -> handleGeneralQuery(intent.query, intent.detectedLanguage, fromVoice)
            }
        }
    }

    fun activateHollowPurpleDirectly() {
        viewModelScope.launch { handleActivateHollowPurple(speakReply = false) }
    }

    fun exitHollowPurpleDirectly() {
        viewModelScope.launch { handleExitHollowPurple(speakReply = false) }
    }

    fun switchProfileDirectly(profile: ResourceProfile) {
        viewModelScope.launch { handleSwitchProfile(profile, speakReply = false) }
    }

    private suspend fun handleActivateHollowPurple(speakReply: Boolean) {
        _uiState.value = _uiState.value.copy(
            hollowPurpleReport = HollowPurpleReport(
                state = HollowPurpleState.PREPARING,
                previousProfile = prefs.activeProfile,
                summary = "HOLLOW PURPLE mode requested. Checking battery, temperature and available performance options first.",
            ),
        )

        val report = withContext(Dispatchers.IO) { hollowPurple.activateHollowPurple() }
        val snap = withContext(Dispatchers.IO) { telemetry.collect() }

        _uiState.value = _uiState.value.copy(
            activeProfile = prefs.activeProfile,
            hollowPurpleReport = report,
            deviceSnapshot = snap,
        )

        logActivity(
            category = "HOLLOW_PURPLE",
            title = "Hollow Purple → ${report.state.name}",
            detail = report.summary,
            status = if (report.state == HollowPurpleState.ACTIVE) "VERIFIED" else "LIMITED",
        )

        val msg = buildString {
            append(report.summary)
            report.thermalSafetyWarning?.let { append("\n\nThermal notice: $it") }
            val pending = report.actions.filter { it.requiresUserAction }
            if (pending.isNotEmpty()) {
                append("\n\nOptional manual steps:")
                pending.forEach { append("\n• ${it.title}: ${it.detail}") }
            }
        }
        insertAssistantMessage(
            text = msg,
            providerLabel = "Hollow Purple Safe Profile",
            speak = speakReply,
            spokenOverride = "Hollow Purple ${report.state.name.lowercase()}. ${report.thermalSafetyWarning ?: "Safe GOJO profile active."}",
        )
    }

    private suspend fun handleExitHollowPurple(speakReply: Boolean) {
        val report = withContext(Dispatchers.IO) { hollowPurple.exitHollowPurple() }
        _uiState.value = _uiState.value.copy(
            activeProfile = prefs.activeProfile,
            hollowPurpleReport = report,
        )
        logActivity("HOLLOW_PURPLE", "Exited Hollow Purple", report.summary, "VERIFIED")
        insertAssistantMessage(report.summary, "Hollow Purple Safe Profile", speak = speakReply)
    }

    private suspend fun handleSwitchProfile(profile: ResourceProfile, speakReply: Boolean) {
        if (profile == ResourceProfile.HOLLOW_PURPLE) {
            handleActivateHollowPurple(speakReply)
            return
        }
        val active = withContext(Dispatchers.IO) { hollowPurple.switchProfile(profile) }
        _uiState.value = _uiState.value.copy(
            activeProfile = active,
            hollowPurpleReport = null,
        )
        logActivity("PROFILE", "Profile → ${active.displayName}", active.subtitle, "VERIFIED")
        insertAssistantMessage(
            "Switched GOJO resource profile to ${active.displayName}. ${active.subtitle}",
            "GOJO Profiles",
            speak = speakReply,
        )
    }

    private suspend fun handleDeviceStatus(speakReply: Boolean) {
        val snap = withContext(Dispatchers.IO) { telemetry.collect() }
        _uiState.value = _uiState.value.copy(deviceSnapshot = snap)
        val tempText = snap.batteryTempCelsius?.let { "${"%.1f".format(it)}°C" } ?: "Not reported"
        val text = buildString {
            append("Device Status (${snap.manufacturer} ${snap.model}):\n")
            append("• Android ${snap.androidVersion} (API ${snap.apiLevel})\n")
            append("• Battery: ${snap.batteryPercent}%${if (snap.isCharging) " (Charging)" else ""} • Battery Saver: ${if (snap.isBatterySaverOn) "ON" else "OFF"}\n")
            append("• Thermal: ${snap.thermalLevel.label} • Battery Temp: $tempText\n")
            append("• RAM Free: ${snap.availableRamMb} MB / ${snap.totalRamMb} MB\n")
            append("• Storage Free: ${"%.1f".format(snap.availableStorageGb)} GB / ${"%.1f".format(snap.totalStorageGb)} GB\n")
            append("• Default Assistant: ${if (snap.isDefaultAssistant) "Verified" else "Not set"}")
        }
        logActivity("SYSTEM", "Checked device status", "Battery ${snap.batteryPercent}%, Thermal ${snap.thermalLevel.label}", "VERIFIED")
        insertAssistantMessage(
            text = text,
            providerLabel = "Runtime Telemetry",
            speak = speakReply,
            spokenOverride = "Battery is ${snap.batteryPercent} percent, thermal state is ${snap.thermalLevel.label}, and ${snap.availableRamMb} megabytes of RAM are free.",
        )
    }

    private suspend fun handleOpenApp(query: String, speakReply: Boolean) {
        val match = withContext(Dispatchers.IO) { phoneActions.findAppByQuery(query) }
        if (match == null) {
            logActivity("PHONE_ACTION", "App not found: $query", "No matching launchable app found", "LIMITED")
            insertAssistantMessage(
                "I couldn't find an installed launchable app matching \"$query\". You can browse launchable apps in the Quick Actions tab.",
                "GOJO Actions",
                speak = speakReply,
            )
            return
        }
        val result = phoneActions.launchApp(match.packageName)
        if (result.isSuccess) {
            logActivity("PHONE_ACTION", "Launched ${match.label}", match.packageName, "VERIFIED")
            insertAssistantMessage("Opening ${match.label}.", "GOJO Actions", speak = speakReply)
        } else {
            logActivity("PHONE_ACTION", "Failed to launch ${match.label}", result.exceptionOrNull()?.message.orEmpty(), "BLOCKED")
            insertAssistantMessage("Could not open ${match.label}: ${result.exceptionOrNull()?.message}", "GOJO Actions", speak = speakReply)
        }
    }

    private suspend fun handleCreateReminder(title: String, delayMinutes: Long, speakReply: Boolean) {
        val triggerAt = System.currentTimeMillis() + delayMinutes * 60_000L
        val id = db.reminderDao().insert(
            com.gojo.assistant.data.db.ReminderEntity(
                title = title,
                triggerAtMillis = triggerAt,
                status = "SCHEDULED",
            ),
        )
        phoneActions.scheduleReminder(id, title, delayMinutes)
        logActivity("PHONE_ACTION", "Scheduled reminder", "\"$title\" in $delayMinutes min", "VERIFIED")
        val notifNote = if (_uiState.value.deviceSnapshot?.hasNotificationPermission == false) {
            " Note: Notification permission is currently off—enable it in Settings so the alert can appear."
        } else {
            ""
        }
        insertAssistantMessage(
            "Reminder set for $delayMinutes minute(s): \"$title\".$notifNote",
            "WorkManager Reminders",
            speak = speakReply,
        )
    }

    private suspend fun handleSaveMemory(fact: String, speakReply: Boolean) {
        db.memoryDao().insert(
            MemoryItemEntity(
                content = fact,
                category = "user_note",
                source = "user_command",
                confidence = 1.0f,
                confirmed = true,
            ),
        )
        logActivity("SYSTEM", "Saved confirmed memory", fact, "VERIFIED")
        insertAssistantMessage(
            "Saved to confirmed memory: \"$fact\". You can inspect or delete it anytime in Settings → Memory.",
            "GOJO Memory",
            speak = speakReply,
        )
    }

    private suspend fun handleHelp(speakReply: Boolean) {
        val helpText = buildString {
            append("Here is what I can do right now:\n")
            append("• \"Gojo, Hollow Purple\" — Safe gaming & heavy-task preparation\n")
            append("• \"Gojo, exit Hollow Purple\" / \"normal mode\" / \"eco mode\"\n")
            append("• \"Check battery and thermal status\" (or \"phone kitna garam hai\")\n")
            append("• \"Open <app name>\" (or \"<app> kholo\")\n")
            append("• \"Remind me in 15 minutes to stretch\"\n")
            append("• \"Remember that my exam is on Friday\"")
        }
        insertAssistantMessage(
            text = helpText,
            providerLabel = "GOJO Help",
            speak = speakReply,
            spokenOverride = "I can run Hollow Purple, check battery and thermals, open apps, set reminders, and manage your memory.",
        )
    }

    private suspend fun handleGeneralQuery(query: String, detectedLanguage: GojoLanguage, speakReply: Boolean) {
        _uiState.value = _uiState.value.copy(isGeneratingReply = true)
        val history = db.conversationDao().getRecent(10).reversed().map { it.role to it.content }
        val memoriesList = db.memoryDao().getConfirmed().map { it.content }
        val context = AssistantContext(
            profile = prefs.activeProfile,
            language = if (prefs.getWakeWordConfig().language == GojoLanguage.AUTO) {
                detectedLanguage
            } else {
                prefs.getWakeWordConfig().language
            },
            deviceSnapshot = _uiState.value.deviceSnapshot,
            confirmedMemories = memoriesList,
            conciseVoice = prefs.conciseVoiceReplies,
        )

        val providerConfig = prefs.getProviderConfig(creds.hasApiKey())
        val reply = if (providerConfig.isReady && !prefs.privacyMode) {
            val cloudResult = container.cloudProvider.generateReply(query, history, context)
            if (cloudResult.isSuccess) {
                cloudResult.getOrThrow()
            } else {
                val err = cloudResult.exceptionOrNull()?.message ?: "Provider unreachable"
                logActivity("SYSTEM", "Cloud provider fallback", err, "LIMITED")
                val fallback = container.localEngine.generateReply(query, history, context).getOrThrow()
                fallback.copy(
                    text = "Cloud provider unavailable ($err). Using offline fallback:\n\n${fallback.text}",
                    usedFallback = true,
                )
            }
        } else {
            container.localEngine.generateReply(query, history, context).getOrThrow()
        }

        _uiState.value = _uiState.value.copy(isGeneratingReply = false)
        insertAssistantMessage(
            text = reply.text,
            providerLabel = reply.providerLabel,
            speak = speakReply,
            spokenOverride = reply.spokenSummary,
        )
    }

    private suspend fun insertAssistantMessage(
        text: String,
        providerLabel: String,
        speak: Boolean,
        spokenOverride: String? = null,
    ) {
        db.conversationDao().insert(
            ConversationMessageEntity(
                role = "assistant",
                content = text,
                providerLabel = providerLabel,
            ),
        )
        if (speak && prefs.speakRepliesEnabled && !prefs.privacyMode) {
            val spoken = spokenOverride ?: if (prefs.conciseVoiceReplies && text.length > 220) {
                text.substring(0, 210).substringBeforeLast(' ') + "."
            } else {
                text
            }
            voiceController.speak(spoken, prefs.getWakeWordConfig().language)
        }
    }

    fun startVoiceCapture(onAutoDone: (() -> Unit)? = null) {
        if (_uiState.value.privacyMode) {
            _uiState.value = _uiState.value.copy(statusBanner = "Privacy Mode is ON. Disable Privacy Mode to use the microphone.")
            return
        }
        val snap = telemetry.collect()
        if (!snap.hasMicPermission) {
            _uiState.value = _uiState.value.copy(
                deviceSnapshot = snap,
                statusBanner = "Microphone permission is required for voice input.",
            )
            return
        }
        if (voiceController.isInEchoCooldownWindow()) {
            voiceController.stopSpeaking()
        }
        voiceController.startListening(prefs.getWakeWordConfig().language) { transcript ->
            submitUserInput(transcript, fromVoice = true)
            onAutoDone?.invoke()
        }
    }

    fun stopVoiceAndSpeech() {
        voiceController.stopListening()
        voiceController.stopSpeaking()
    }

    fun togglePrivacyMode(enabled: Boolean) {
        prefs.privacyMode = enabled
        if (enabled) {
            stopVoiceAndSpeech()
            wakeWord.stopForegroundService()
        }
        viewModelScope.launch {
            logActivity(
                category = "PRIVACY",
                title = if (enabled) "Privacy Mode enabled" else "Privacy Mode disabled",
                detail = if (enabled) "Microphone listening, voice output, and cloud provider calls paused." else "Standard user-triggered controls restored.",
                status = "VERIFIED",
            )
        }
        _uiState.value = _uiState.value.copy(privacyMode = enabled)
        refreshEnvironment()
    }

    fun emergencyStop() {
        voiceController.stopListening()
        voiceController.stopSpeaking()
        wakeWord.stopForegroundService()
        val cfg = prefs.getWakeWordConfig().copy(enabled = false, backgroundServiceRequested = false)
        prefs.saveWakeWordConfig(cfg)
        prefs.privacyMode = true
        hollowPurple.switchProfile(ResourceProfile.ECO)
        viewModelScope.launch {
            logActivity(
                category = "PRIVACY",
                title = "Emergency Stop triggered",
                detail = "Stopped speech, stopped microphone service, disabled wake word, enabled Privacy Mode, and set GOJO to Eco.",
                status = "VERIFIED",
            )
        }
        _uiState.value = _uiState.value.copy(
            privacyMode = true,
            wakeWordConfig = cfg,
            activeProfile = ResourceProfile.ECO,
            hollowPurpleReport = null,
            statusBanner = "Emergency Stop: microphone, speech, and background listening stopped.",
        )
        refreshEnvironment()
    }

    fun updateWakeWordConfig(newConfig: WakeWordConfig) {
        prefs.saveWakeWordConfig(newConfig)
        val snap = telemetry.collect()
        if (newConfig.enabled && newConfig.backgroundServiceRequested && snap.hasMicPermission && !prefs.privacyMode) {
            wakeWord.startForegroundServiceIfPermitted(snap.hasMicPermission)
        } else {
            wakeWord.stopForegroundService()
        }
        viewModelScope.launch {
            logActivity(
                category = "VOICE",
                title = "Wake-word settings updated",
                detail = "Enabled=${newConfig.enabled}, BackgroundService=${newConfig.backgroundServiceRequested}, Lang=${newConfig.language.displayName}",
                status = "VERIFIED",
            )
        }
        _uiState.value = _uiState.value.copy(wakeWordConfig = newConfig)
        refreshEnvironment()
    }

    fun saveProviderSettings(enabled: Boolean, baseUrl: String, modelId: String, newApiKey: String?) {
        prefs.saveProviderConfig(enabled, baseUrl, modelId)
        if (!newApiKey.isNullOrBlank()) {
            creds.saveApiKey(newApiKey)
        }
        viewModelScope.launch {
            logActivity(
                category = "SYSTEM",
                title = "AI provider updated",
                detail = if (enabled) "Endpoint configured with model ${modelId.ifBlank { "(unset)" }}" else "Switched to offline local mode",
                status = "VERIFIED",
            )
        }
        refreshEnvironment()
    }

    fun clearApiKey() {
        creds.clearApiKey()
        refreshEnvironment()
    }

    fun setSpeakReplies(enabled: Boolean) {
        prefs.speakRepliesEnabled = enabled
        if (!enabled) voiceController.stopSpeaking()
        _uiState.value = _uiState.value.copy(speakRepliesEnabled = enabled)
    }

    fun setConciseVoice(enabled: Boolean) {
        prefs.conciseVoiceReplies = enabled
        _uiState.value = _uiState.value.copy(conciseVoiceReplies = enabled)
    }

    fun setThemePreference(theme: ThemePreference) {
        prefs.themePreference = theme
        _uiState.value = _uiState.value.copy(themePreference = theme)
    }

    fun confirmMemory(id: Long, confirmed: Boolean) {
        viewModelScope.launch { db.memoryDao().setConfirmed(id, confirmed) }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch {
            db.memoryDao().deleteById(id)
            logActivity("PRIVACY", "Deleted memory item", "Memory #$id removed by user", "VERIFIED")
        }
    }

    fun addManualMemory(text: String) {
        val cleaned = ActionPolicyValidator.sanitizeUntrustedText(text)
        if (cleaned.isBlank()) return
        viewModelScope.launch {
            db.memoryDao().insert(
                MemoryItemEntity(
                    content = cleaned,
                    category = "manual",
                    source = "manual",
                    confidence = 1.0f,
                    confirmed = true,
                ),
            )
        }
    }

    fun requestLaunchAppWithFeedback(app: InstalledAppEntry) {
        val res = phoneActions.launchApp(app.packageName)
        viewModelScope.launch {
            if (res.isSuccess) {
                logActivity("PHONE_ACTION", "Opened ${app.label}", app.packageName, "VERIFIED")
            } else {
                logActivity("PHONE_ACTION", "Failed to open ${app.label}", res.exceptionOrNull()?.message.orEmpty(), "BLOCKED")
            }
        }
    }

    fun openGameUtility() {
        val res = phoneActions.openGameUtility()
        viewModelScope.launch {
            val label = res.getOrElse { "Settings" }
            logActivity("PHONE_ACTION", "Opened $label", "User-triggered performance utility", "VERIFIED")
        }
    }

    fun openSystemSettings(target: SettingsTarget) {
        phoneActions.openSettings(target)
        viewModelScope.launch {
            logActivity("PHONE_ACTION", "Opened ${target.name}", "User-initiated system settings navigation", "VERIFIED")
        }
    }

    fun buildDefaultAssistantIntent() = phoneActions.buildDefaultAssistantSettingsIntent()

    fun pinHomeShortcut() {
        val requested = phoneActions.pinSummonShortcut()
        _uiState.value = _uiState.value.copy(
            statusBanner = if (requested) {
                "Launcher shortcut pin prompt requested."
            } else {
                "Your launcher does not support pinned shortcuts; use the Quick Settings tile or long-press the GOJO icon."
            },
        )
    }

    fun shareSummary(text: String) {
        phoneActions.shareText(text)
    }

    fun requestClearAllDataConfirmation() {
        _uiState.value = _uiState.value.copy(
            pendingConfirmation = PendingConfirmation(
                id = "clear_all",
                type = ConfirmationActionType.CLEAR_ALL_DATA,
                title = "Clear all GOJO local data?",
                description = "This permanently deletes conversation history, stored memories, reminders, activity logs, and your saved API key.",
            ),
        )
    }

    fun confirmPendingAction() {
        val pending = _uiState.value.pendingConfirmation ?: return
        _uiState.value = _uiState.value.copy(pendingConfirmation = null)
        if (pending.type == ConfirmationActionType.CLEAR_ALL_DATA) {
            viewModelScope.launch {
                withContext(Dispatchers.IO) {
                    db.conversationDao().clearAll()
                    db.memoryDao().clearAll()
                    db.activityDao().clearAll()
                    db.reminderDao().clearAll()
                    creds.clearApiKey()
                    prefs.clearAllSettings()
                    wakeWord.stopForegroundService()
                }
                refreshEnvironment()
                seedGreetingIfEmpty()
                _uiState.value = _uiState.value.copy(statusBanner = "All local GOJO data cleared.")
            }
        }
    }

    fun dismissPendingConfirmation() {
        _uiState.value = _uiState.value.copy(pendingConfirmation = null)
    }

    fun dismissBanner() {
        _uiState.value = _uiState.value.copy(statusBanner = null)
    }

    private suspend fun logActivity(category: String, title: String, detail: String, status: String) {
        db.activityDao().insert(
            ActivityLogEntity(
                category = category,
                title = title,
                detail = detail,
                status = status,
            ),
        )
    }

    override fun onCleared() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && thermalListenerRegistered) {
            val pm = getApplication<Application>().getSystemService(PowerManager::class.java)
            val listener = thermalListener as? PowerManager.OnThermalStatusChangedListener
            if (pm != null && listener != null) {
                pm.removeThermalStatusListener(listener)
            }
        }
        super.onCleared()
    }
}
