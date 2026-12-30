package com.gojo.assistant.domain.provider

import com.gojo.assistant.domain.model.GojoLanguage
import com.gojo.assistant.domain.model.ResourceProfile
import com.gojo.assistant.domain.model.RuntimeDeviceSnapshot

data class ProviderConfig(
    val enabled: Boolean = false,
    val baseUrl: String = "",
    val modelId: String = "",
    val apiKeyPresent: Boolean = false,
) {
    val isReady: Boolean
        get() = enabled && baseUrl.isNotBlank() && modelId.isNotBlank() && apiKeyPresent
}

data class ProviderReply(
    val text: String,
    val spokenSummary: String,
    val providerLabel: String,
    val usedFallback: Boolean = false,
    val warning: String? = null,
)

data class AssistantContext(
    val profile: ResourceProfile,
    val language: GojoLanguage,
    val deviceSnapshot: RuntimeDeviceSnapshot?,
    val confirmedMemories: List<String>,
    val conciseVoice: Boolean,
)

interface AssistantProvider {
    val id: String
    val displayName: String
    suspend fun generateReply(
        userMessage: String,
        history: List<Pair<String, String>>,
        context: AssistantContext,
    ): Result<ProviderReply>
}
