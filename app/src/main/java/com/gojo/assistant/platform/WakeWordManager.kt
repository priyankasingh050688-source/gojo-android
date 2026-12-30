package com.gojo.assistant.platform

import android.content.Context
import android.content.Intent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import com.gojo.assistant.domain.model.ResourceProfile
import com.gojo.assistant.domain.model.RuntimeDeviceSnapshot
import com.gojo.assistant.domain.model.WakeWordConfig
import com.gojo.assistant.domain.model.WakeWordStatus
import com.gojo.assistant.service.GojoWakeWordForegroundService
import java.util.Calendar

class WakeWordManager(private val context: Context) {

    fun evaluateStatus(
        config: WakeWordConfig,
        snapshot: RuntimeDeviceSnapshot,
        privacyMode: Boolean,
        activeProfile: ResourceProfile,
        foregroundSessionActive: Boolean,
        serviceRunning: Boolean,
    ): WakeWordStatus {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            return WakeWordStatus.UNAVAILABLE
        }
        if (privacyMode) {
            return WakeWordStatus.PAUSED_PRIVACY_MODE
        }
        if (!config.enabled) {
            return if (!snapshot.hasMicPermission) WakeWordStatus.TAP_TO_ENABLE else WakeWordStatus.DISABLED
        }
        if (!snapshot.hasMicPermission) {
            return WakeWordStatus.MIC_PERMISSION_REQUIRED
        }
        if (snapshot.isBatterySaverOn || activeProfile == ResourceProfile.ECO) {
            return WakeWordStatus.PAUSED_BATTERY_SAVER
        }
        if (config.quietHoursEnabled && isWithinQuietHours(config)) {
            return WakeWordStatus.PAUSED_OS_RESTRICTION
        }
        if (config.backgroundServiceRequested && serviceRunning) {
            return WakeWordStatus.BACKGROUND_VERIFIED
        }
        if (foregroundSessionActive || config.enabled) {
            return WakeWordStatus.AVAILABLE_FOREGROUND
        }
        return WakeWordStatus.DISABLED
    }

    fun startForegroundServiceIfPermitted(hasMicPermission: Boolean): Boolean {
        if (!hasMicPermission) return false
        val intent = Intent(context, GojoWakeWordForegroundService::class.java)
        ContextCompat.startForegroundService(context, intent)
        return true
    }

    fun stopForegroundService() {
        context.stopService(Intent(context, GojoWakeWordForegroundService::class.java))
    }

    private fun isWithinQuietHours(config: WakeWordConfig): Boolean {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val start = config.quietHoursStartHour
        val end = config.quietHoursEndHour
        return if (start <= end) {
            hour in start until end
        } else {
            hour >= start || hour < end
        }
    }
}
