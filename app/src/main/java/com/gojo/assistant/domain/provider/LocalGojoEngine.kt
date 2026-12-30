package com.gojo.assistant.domain.provider

import com.gojo.assistant.domain.model.GojoLanguage

class LocalGojoEngine : AssistantProvider {
    override val id: String = "local_gojo"
    override val displayName: String = "GOJO On-Device Fallback"

    override suspend fun generateReply(
        userMessage: String,
        history: List<Pair<String, String>>,
        context: AssistantContext,
    ): Result<ProviderReply> {
        val lower = userMessage.trim().lowercase()
        val lang = context.language

        val (text, spoken) = when {
            lower in setOf("hi", "hello", "hey", "namaste", "नमस्ते") -> when (lang) {
                GojoLanguage.HINDI ->
                    "नमस्ते, मैं GOJO हूँ। बताइए क्या मदद करूँ—डिवाइस चेक, Hollow Purple मोड, रिमाइंडर या स्टडी हेल्प?" to
                        "नमस्ते, मैं GOJO हूँ। बताइए क्या मदद करूँ?"
                GojoLanguage.HINGLISH ->
                    "Hey! Main GOJO hoon. Bolo kya help chahiye—Hollow Purple, battery/thermal check, app open karna, ya study notes?" to
                        "Hey! Main GOJO hoon. Bolo kya help chahiye?"
                else ->
                    "Hey, I'm GOJO. Ready when you are—ask for a device check, Hollow Purple mode, reminders, app launch, or connect an AI provider in Settings for open-ended research." to
                        "Hey, I'm GOJO. Ready when you are."
            }

            lower.contains("study") || lower.contains("explain") || lower.contains("notes") -> {
                val reply = buildString {
                    append("Here is a structured study framework you can fill or send to a connected AI model:\n")
                    append("• Core concept: Identify the definition in 1 sentence.\n")
                    append("• Key mechanism: How it works step-by-step.\n")
                    append("• Practical example: Apply it to one real case.\n")
                    append("• Self-test: Write 2 recall questions without looking.\n\n")
                    append("Tip: Configure a verified AI provider endpoint and API key in Settings for live deep-dive explanations.")
                }
                reply to "I put a structured study framework on screen. Connect a provider in Settings for full explanations."
            }

            lower.contains("creator") || lower.contains("script") || lower.contains("video") -> {
                val reply = buildString {
                    append("Creator quick outline (offline template):\n")
                    append("1. Hook (0–5s): State the exact problem or payoff.\n")
                    append("2. Setup (5–20s): Context and stakes.\n")
                    append("3. Core Value (20–50s): 3 clear steps or demos.\n")
                    append("4. Call to Action: One specific next step.\n\n")
                    append("Add an AI provider in Settings when you want full script drafting.")
                }
                reply to "Here is a quick creator outline on screen."
            }

            else -> {
                val memoryHint = if (context.confirmedMemories.isNotEmpty()) {
                    "\n\nConfirmed memories active: ${context.confirmedMemories.size} item(s)."
                } else {
                    ""
                }
                val reply = when (lang) {
                    GojoLanguage.HINDI ->
                        "मैं अभी ऑफ़लाइन लोकल मोड में हूँ। मैं फोन के सुरक्षित कमांड (Hollow Purple, बैटरी/थर्मल चेक, ऐप खोलना, रिमाइंडर और मेमोरी) तुरंत चला सकता हूँ। ओपन-एंडेड सवालों के लिए Settings में अपना AI प्रोवाइडर और API key जोड़ें।$memoryHint"
                    GojoLanguage.HINGLISH ->
                        "Abhi main offline local mode mein hoon. Phone actions jaise \"Gojo, Hollow Purple\", battery/thermal check, app launch, reminders aur memory turant kaam karte hain. Open-ended AI answers ke liye Settings mein apna AI provider aur API key add karein.$memoryHint"
                    else ->
                        "I'm running in offline local mode (Profile: ${context.profile.displayName}). Built-in commands—Hollow Purple, battery & thermal checks, app launching, reminders, and memory—work right away. For open-ended AI answers or web-backed research, configure your own AI provider endpoint, model ID, and API key in Settings.$memoryHint"
                }
                val spokenText = when (lang) {
                    GojoLanguage.HINDI -> "मैं अभी ऑफ़लाइन लोकल मोड में हूँ। ओपन-एंडेड जवाब के लिए Settings में AI प्रोवाइडर जोड़ें।"
                    GojoLanguage.HINGLISH -> "Main offline local mode mein hoon. Open-ended answers ke liye Settings mein AI provider add karein."
                    else -> "I'm in offline local mode. Phone commands work now, and you can connect an AI provider in Settings for open-ended queries."
                }
                reply to spokenText
            }
        }

        return Result.success(
            ProviderReply(
                text = text,
                spokenSummary = spoken,
                providerLabel = displayName,
            ),
        )
    }
}
