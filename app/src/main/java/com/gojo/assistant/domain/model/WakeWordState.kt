package com.gojo.assistant.domain.model

enum class WakeWordStatus(val label: String, val detail: String) {
    DISABLED(
        label = "Disabled",
        detail = "Wake phrase detection is off. Summon GOJO via tap, shortcut, or Quick Settings.",
    ),
    TAP_TO_ENABLE(
        label = "Tap to enable",
        detail = "Tap to grant microphone access and enable foreground \"Hey Gojo\" detection.",
    ),
    AVAILABLE_FOREGROUND(
        label = "Available in foreground",
        detail = "Listening for \"Hey Gojo\" while GOJO is open. Background always-listening requires an on-device KWS model verified on your phone.",
    ),
    BACKGROUND_VERIFIED(
        label = "Background listening active",
        detail = "Foreground service with visible microphone notification is running.",
    ),
    PAUSED_BATTERY_SAVER(
        label = "Paused (Battery Saver)",
        detail = "Paused automatically while Battery Saver or Eco mode is active.",
    ),
    PAUSED_PRIVACY_MODE(
        label = "Paused (Privacy Mode)",
        detail = "All optional listening and background observation are paused by Privacy Mode.",
    ),
    PAUSED_OS_RESTRICTION(
        label = "Paused (OS Restriction)",
        detail = "Android or manufacturer background limits paused listening.",
    ),
    MIC_PERMISSION_REQUIRED(
        label = "Microphone permission required",
        detail = "Grant RECORD_AUDIO permission to enable voice or wake-word detection.",
    ),
    UNAVAILABLE(
        label = "Unavailable on this device/build",
        detail = "Speech or audio capture is not available on this device.",
    ),
}

enum class GojoLanguage(val displayName: String, val speechLocaleTag: String) {
    AUTO("English / Hinglish / Hindi", "en-IN"),
    ENGLISH("English (India)", "en-IN"),
    HINDI("Hindi (हिन्दी)", "hi-IN"),
    HINGLISH("Hinglish", "en-IN"),
}

data class WakeWordConfig(
    val enabled: Boolean = false,
    val backgroundServiceRequested: Boolean = false,
    val sensitivity: Float = 0.6f,
    val language: GojoLanguage = GojoLanguage.AUTO,
    val quietHoursEnabled: Boolean = false,
    val quietHoursStartHour: Int = 23,
    val quietHoursEndHour: Int = 7,
)
