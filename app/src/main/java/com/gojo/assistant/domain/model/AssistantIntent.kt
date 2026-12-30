package com.gojo.assistant.domain.model

sealed interface AssistantIntent {
    data class ActivateHollowPurple(val rawInput: String) : AssistantIntent
    data class ExitHollowPurple(val rawInput: String) : AssistantIntent
    data class SwitchProfile(val profile: ResourceProfile, val rawInput: String) : AssistantIntent
    data class CheckDeviceStatus(val rawInput: String) : AssistantIntent
    data class OpenApp(val appQuery: String, val rawInput: String) : AssistantIntent
    data class OpenSettings(val target: SettingsTarget, val rawInput: String) : AssistantIntent
    data class CreateReminder(val title: String, val delayMinutes: Long, val rawInput: String) : AssistantIntent
    data class SaveMemory(val fact: String, val rawInput: String) : AssistantIntent
    data class StopSpeaking(val rawInput: String) : AssistantIntent
    data class ShowHelp(val rawInput: String) : AssistantIntent
    data class GeneralQuery(val query: String, val detectedLanguage: GojoLanguage) : AssistantIntent
}

enum class SettingsTarget {
    DEFAULT_ASSISTANT,
    DND_ACCESS,
    USAGE_ACCESS,
    BATTERY_SAVER,
    APP_DETAILS,
}
