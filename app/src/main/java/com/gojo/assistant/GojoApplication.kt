package com.gojo.assistant

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.gojo.assistant.data.GojoPreferences
import com.gojo.assistant.data.db.GojoDatabase
import com.gojo.assistant.data.security.SecureCredentialStore
import com.gojo.assistant.domain.provider.LocalGojoEngine
import com.gojo.assistant.domain.provider.OpenAiCompatibleProvider
import com.gojo.assistant.platform.DeviceTelemetryCollector
import com.gojo.assistant.platform.HollowPurpleController
import com.gojo.assistant.platform.PhoneActionExecutor
import com.gojo.assistant.platform.VoiceController
import com.gojo.assistant.platform.WakeWordManager

class GojoContainer(app: Application) {
    val database: GojoDatabase = GojoDatabase.getInstance(app)
    val preferences: GojoPreferences = GojoPreferences(app)
    val credentialStore: SecureCredentialStore = SecureCredentialStore(app)
    val telemetryCollector: DeviceTelemetryCollector = DeviceTelemetryCollector(app)
    val hollowPurpleController: HollowPurpleController = HollowPurpleController(
        context = app,
        preferences = preferences,
        telemetryCollector = telemetryCollector,
    )
    val phoneActionExecutor: PhoneActionExecutor = PhoneActionExecutor(
        context = app,
        telemetryCollector = telemetryCollector,
    )
    val wakeWordManager: WakeWordManager = WakeWordManager(app)
    val voiceController: VoiceController = VoiceController(app)
    val localEngine: LocalGojoEngine = LocalGojoEngine()
    val cloudProvider: OpenAiCompatibleProvider = OpenAiCompatibleProvider(
        configProvider = { preferences.getProviderConfig(credentialStore.hasApiKey()) },
        apiKeyProvider = { credentialStore.getApiKey() },
    )
}

class GojoApplication : Application() {

    lateinit var container: GojoContainer
        private set

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
        container = GojoContainer(this)
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val reminders = NotificationChannel(
                CHANNEL_REMINDERS,
                "GOJO Reminders",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "User-requested GOJO reminders and scheduled alerts."
            }
            val listening = NotificationChannel(
                CHANNEL_LISTENING,
                "GOJO Active Listening",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Visible status notification whenever GOJO microphone listening service is active."
            }
            nm.createNotificationChannel(reminders)
            nm.createNotificationChannel(listening)
        }
    }

    companion object {
        const val CHANNEL_REMINDERS = "gojo_reminders"
        const val CHANNEL_LISTENING = "gojo_listening"
    }
}
