package com.gojo.assistant.data

import android.content.Context
import com.gojo.assistant.domain.model.GojoLanguage
import com.gojo.assistant.domain.model.ResourceProfile
import com.gojo.assistant.domain.model.WakeWordConfig
import com.gojo.assistant.domain.provider.ProviderConfig

enum class ThemePreference {
    SYSTEM,
    DARK,
    LIGHT,
}

class GojoPreferences(context: Context) {

    private val prefs = context.getSharedPreferences("gojo_settings", Context.MODE_PRIVATE)

    var activeProfile: ResourceProfile
        get() = runCatching {
            ResourceProfile.valueOf(prefs.getString(KEY_PROFILE, ResourceProfile.BALANCED.name)!!)
        }.getOrDefault(ResourceProfile.BALANCED)
        set(value) = prefs.edit().putString(KEY_PROFILE, value.name).apply()

    var previousNonHollowProfile: ResourceProfile
        get() = runCatching {
            ResourceProfile.valueOf(prefs.getString(KEY_PREV_PROFILE, ResourceProfile.BALANCED.name)!!)
        }.getOrDefault(ResourceProfile.BALANCED)
        set(value) = prefs.edit().putString(KEY_PREV_PROFILE, value.name).apply()

    var privacyMode: Boolean
        get() = prefs.getBoolean(KEY_PRIVACY_MODE, false)
        set(value) = prefs.edit().putBoolean(KEY_PRIVACY_MODE, value).apply()

    var conciseVoiceReplies: Boolean
        get() = prefs.getBoolean(KEY_CONCISE_VOICE, true)
        set(value) = prefs.edit().putBoolean(KEY_CONCISE_VOICE, value).apply()

    var speakRepliesEnabled: Boolean
        get() = prefs.getBoolean(KEY_SPEAK_REPLIES, true)
        set(value) = prefs.edit().putBoolean(KEY_SPEAK_REPLIES, value).apply()

    var themePreference: ThemePreference
        get() = runCatching {
            ThemePreference.valueOf(prefs.getString(KEY_THEME, ThemePreference.SYSTEM.name)!!)
        }.getOrDefault(ThemePreference.SYSTEM)
        set(value) = prefs.edit().putString(KEY_THEME, value.name).apply()

    var firstLaunchRecorded: Boolean
        get() = prefs.getBoolean(KEY_FIRST_LAUNCH_RECORDED, false)
        set(value) = prefs.edit().putBoolean(KEY_FIRST_LAUNCH_RECORDED, value).apply()

    fun getWakeWordConfig(): WakeWordConfig {
        val lang = runCatching {
            GojoLanguage.valueOf(prefs.getString(KEY_WAKE_LANGUAGE, GojoLanguage.AUTO.name)!!)
        }.getOrDefault(GojoLanguage.AUTO)
        return WakeWordConfig(
            enabled = prefs.getBoolean(KEY_WAKE_ENABLED, false),
            backgroundServiceRequested = prefs.getBoolean(KEY_WAKE_BG, false),
            sensitivity = prefs.getFloat(KEY_WAKE_SENSITIVITY, 0.6f),
            language = lang,
            quietHoursEnabled = prefs.getBoolean(KEY_WAKE_QUIET, false),
        )
    }

    fun saveWakeWordConfig(config: WakeWordConfig) {
        prefs.edit()
            .putBoolean(KEY_WAKE_ENABLED, config.enabled)
            .putBoolean(KEY_WAKE_BG, config.backgroundServiceRequested)
            .putFloat(KEY_WAKE_SENSITIVITY, config.sensitivity)
            .putString(KEY_WAKE_LANGUAGE, config.language.name)
            .putBoolean(KEY_WAKE_QUIET, config.quietHoursEnabled)
            .apply()
    }

    fun getProviderConfig(hasApiKey: Boolean): ProviderConfig {
        return ProviderConfig(
            enabled = prefs.getBoolean(KEY_PROVIDER_ENABLED, false),
            baseUrl = prefs.getString(KEY_PROVIDER_URL, "").orEmpty(),
            modelId = prefs.getString(KEY_PROVIDER_MODEL, "").orEmpty(),
            apiKeyPresent = hasApiKey,
        )
    }

    fun saveProviderConfig(enabled: Boolean, baseUrl: String, modelId: String) {
        prefs.edit()
            .putBoolean(KEY_PROVIDER_ENABLED, enabled)
            .putString(KEY_PROVIDER_URL, baseUrl.trim())
            .putString(KEY_PROVIDER_MODEL, modelId.trim())
            .apply()
    }

    fun clearAllSettings() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val KEY_PROFILE = "active_profile"
        private const val KEY_PREV_PROFILE = "prev_non_hollow_profile"
        private const val KEY_PRIVACY_MODE = "privacy_mode"
        private const val KEY_CONCISE_VOICE = "concise_voice"
        private const val KEY_SPEAK_REPLIES = "speak_replies"
        private const val KEY_THEME = "theme_pref"
        private const val KEY_FIRST_LAUNCH_RECORDED = "first_launch_recorded"
        private const val KEY_WAKE_ENABLED = "wake_enabled"
        private const val KEY_WAKE_BG = "wake_bg"
        private const val KEY_WAKE_SENSITIVITY = "wake_sensitivity"
        private const val KEY_WAKE_LANGUAGE = "wake_language"
        private const val KEY_WAKE_QUIET = "wake_quiet"
        private const val KEY_PROVIDER_ENABLED = "provider_enabled"
        private const val KEY_PROVIDER_URL = "provider_url"
        private const val KEY_PROVIDER_MODEL = "provider_model"
    }
}
