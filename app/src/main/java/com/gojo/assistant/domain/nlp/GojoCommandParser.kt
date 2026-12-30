package com.gojo.assistant.domain.nlp

import com.gojo.assistant.domain.model.AssistantIntent
import com.gojo.assistant.domain.model.GojoLanguage
import com.gojo.assistant.domain.model.ResourceProfile
import com.gojo.assistant.domain.model.SettingsTarget
import java.util.Locale

object GojoCommandParser {

    private val wakePrefixRegex = Regex(
        pattern = "^(?:hey\\s+gojo|ok\\s+gojo|hi\\s+gojo|hello\\s+gojo|gojo|हे\\s+गोजो|गोजो)[\\s,:-]*",
        option = RegexOption.IGNORE_CASE,
    )

    private val devanagariRegex = Regex("[\\u0900-\\u097F]")

    private val hinglishKeywords = setOf(
        "karo", "kardo", "kar", "band", "chalu", "batao", "bata", "kitna", "kitni",
        "garam", "thanda", "kholo", "khol", "yaad", "rakhna", "rakho", "madad",
        "kaise", "kya", "mera", "meri", "haan", "nahi", "bhai", "chup", "ruko",
    )

    fun containsWakePhrase(rawText: String): Boolean {
        val normalized = rawText.trim().lowercase(Locale.ROOT)
        return normalized.contains("hey gojo") ||
            normalized.contains("gojo, hollow purple") ||
            normalized.contains("gojo hollow purple") ||
            normalized.contains("हे गोजो")
    }

    fun stripWakePhrase(rawText: String): String {
        return rawText.trim().replace(wakePrefixRegex, "").trim()
    }

    fun detectLanguage(text: String): GojoLanguage {
        if (devanagariRegex.containsMatchIn(text)) return GojoLanguage.HINDI
        val tokens = text.lowercase(Locale.ROOT)
            .split(Regex("[^a-zA-Z0-9]+"))
            .filter { it.isNotBlank() }
        if (tokens.any { it in hinglishKeywords }) return GojoLanguage.HINGLISH
        return GojoLanguage.ENGLISH
    }

    fun parse(rawInput: String): AssistantIntent {
        val trimmed = rawInput.trim()
        val stripped = stripWakePhrase(trimmed)
        val lower = stripped.lowercase(Locale.ROOT)
        val lang = detectLanguage(stripped.ifBlank { trimmed })

        // 1. Exit Hollow Purple
        if (
            lower.contains("exit hollow purple") ||
            lower.contains("stop hollow purple") ||
            lower.contains("disable hollow purple") ||
            lower.contains("hollow purple off") ||
            lower.contains("hollow purple band") ||
            lower.contains("हॉलो पर्पल बंद")
        ) {
            return AssistantIntent.ExitHollowPurple(trimmed)
        }

        // 2. Activate Hollow Purple
        if (
            lower.contains("hollow purple") ||
            lower.contains("हॉलो पर्पल")
        ) {
            return AssistantIntent.ActivateHollowPurple(trimmed)
        }

        // 3. Resource profiles
        when {
            lower == "normal mode" || lower.contains("normal mode") ||
                lower.contains("balanced mode") || lower.contains("नॉर्मल मोड") ->
                return AssistantIntent.SwitchProfile(ResourceProfile.BALANCED, trimmed)

            lower.contains("gaming mode") || lower.contains("game mode") ||
                lower.contains("गेमिंग मोड") ->
                return AssistantIntent.SwitchProfile(ResourceProfile.GAMING, trimmed)

            lower.contains("heavy task mode") || lower.contains("heavy mode") ||
                lower.contains("multitasking mode") ->
                return AssistantIntent.SwitchProfile(ResourceProfile.HEAVY_TASK, trimmed)

            lower.contains("performance mode") || lower.contains("परफॉर्मेंस मोड") ->
                return AssistantIntent.SwitchProfile(ResourceProfile.PERFORMANCE, trimmed)

            lower.contains("eco mode") || lower.contains("battery saver profile") ||
                lower.contains("इको मोड") ->
                return AssistantIntent.SwitchProfile(ResourceProfile.ECO, trimmed)
        }

        // 4. Stop speaking
        if (
            lower == "stop" || lower == "stop speaking" || lower == "quiet" ||
            lower == "chup" || lower == "ruko" || lower.contains("stop talking")
        ) {
            return AssistantIntent.StopSpeaking(trimmed)
        }

        // 5. Device status / battery / thermal check
        if (
            lower.contains("battery") || lower.contains("thermal") ||
            lower.contains("temperature") || lower.contains("temp") ||
            lower.contains("garam") || lower.contains("ram") ||
            lower.contains("storage") || lower.contains("device status") ||
            lower.contains("phone status") || lower.contains("बैटरी") ||
            lower.contains("तापमान")
        ) {
            return AssistantIntent.CheckDeviceStatus(trimmed)
        }

        // 6. Settings navigation
        if (lower.contains("default assistant") || lower.contains("assistant setting")) {
            return AssistantIntent.OpenSettings(SettingsTarget.DEFAULT_ASSISTANT, trimmed)
        }
        if (lower.contains("do not disturb") || lower.contains("dnd setting")) {
            return AssistantIntent.OpenSettings(SettingsTarget.DND_ACCESS, trimmed)
        }
        if (lower.contains("usage access")) {
            return AssistantIntent.OpenSettings(SettingsTarget.USAGE_ACCESS, trimmed)
        }

        // 7. Open installed app ("open youtube", "launch bgmi", "youtube kholo")
        val openEnglish = Regex("^(?:open|launch|start)\\s+(.+)$", RegexOption.IGNORE_CASE).find(stripped)
        if (openEnglish != null) {
            val target = openEnglish.groupValues[1].trim()
            if (target.isNotBlank()) return AssistantIntent.OpenApp(target, trimmed)
        }
        val openHinglish = Regex("^(.+?)\\s+(?:kholo|khol|chalu karo)$", RegexOption.IGNORE_CASE).find(stripped)
        if (openHinglish != null) {
            val target = openHinglish.groupValues[1].trim()
            if (target.isNotBlank()) return AssistantIntent.OpenApp(target, trimmed)
        }

        // 8. Reminder ("remind me in 15 minutes to drink water")
        val reminderMatch = Regex(
            "(?:remind me(?: in)?|reminder(?: in)?)\\s+(\\d+)\\s*(?:minutes|minute|mins|min|m)\\b\\s*(?:to|for|about)?\\s*(.+)",
            RegexOption.IGNORE_CASE,
        ).find(stripped)
        if (reminderMatch != null) {
            val mins = reminderMatch.groupValues[1].toLongOrNull()?.coerceIn(1L, 1440L) ?: 10L
            val title = reminderMatch.groupValues[2].trim().ifBlank { "GOJO Reminder" }
            return AssistantIntent.CreateReminder(title, mins, trimmed)
        }

        // 9. Memory ("remember that ...", "yaad rakhna ...")
        val memoryMatch = Regex(
            "^(?:remember(?: that)?|save to memory|yaad rakhna(?: ki)?|yaad rakho(?: ki)?)\\s+(.+)$",
            RegexOption.IGNORE_CASE,
        ).find(stripped)
        if (memoryMatch != null) {
            val fact = memoryMatch.groupValues[1].trim()
            if (fact.isNotBlank()) return AssistantIntent.SaveMemory(fact, trimmed)
        }

        // 10. Help / capabilities
        if (
            lower == "help" || lower.contains("what can you do") ||
            lower.contains("kya kar sakte") || lower.contains("madad")
        ) {
            return AssistantIntent.ShowHelp(trimmed)
        }

        return AssistantIntent.GeneralQuery(
            query = stripped.ifBlank { trimmed },
            detectedLanguage = lang,
        )
    }
}
