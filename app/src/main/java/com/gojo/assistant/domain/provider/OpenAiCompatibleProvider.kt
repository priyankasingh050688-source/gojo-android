package com.gojo.assistant.domain.provider

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

class OpenAiCompatibleProvider(
    private val configProvider: () -> ProviderConfig,
    private val apiKeyProvider: () -> String?,
) : AssistantProvider {

    override val id: String = "openai_compatible"
    override val displayName: String = "Configured Cloud AI Provider"

    override suspend fun generateReply(
        userMessage: String,
        history: List<Pair<String, String>>,
        context: AssistantContext,
    ): Result<ProviderReply> = withContext(Dispatchers.IO) {
        val config = configProvider()
        val apiKey = apiKeyProvider()
        if (!config.isReady || apiKey.isNullOrBlank()) {
            return@withContext Result.failure(
                IllegalStateException("Cloud AI provider is not configured (base URL, model ID, and API key are required)."),
            )
        }

        val normalizedBase = config.baseUrl.trim().trimEnd('/')
        if (!normalizedBase.startsWith("https://")) {
            return@withContext Result.failure(
                IllegalArgumentException("Only HTTPS provider endpoints are permitted for security."),
            )
        }

        val endpoint = if (normalizedBase.endsWith("/chat/completions")) {
            normalizedBase
        } else {
            "$normalizedBase/chat/completions"
        }

        val systemPrompt = buildString {
            append("You are GOJO, a calm, concise, intelligent, respectful mobile-first Android assistant. ")
            append("Understand English, Hindi, and Indian Hinglish naturally. ")
            append("Never pretend an action succeeded when it did not, and never fabricate device telemetry or permissions. ")
            append("Current GOJO profile: ${context.profile.displayName}. ")
            context.deviceSnapshot?.let { snap ->
                append("Verified device context: ${snap.manufacturer} ${snap.model}, Android ${snap.androidVersion}, ")
                append("Battery ${snap.batteryPercent}%${if (snap.isCharging) " (charging)" else ""}, ")
                append("Thermal: ${snap.thermalLevel.label}, RAM free: ${snap.availableRamMb} MB. ")
            }
            if (context.confirmedMemories.isNotEmpty()) {
                append("User-confirmed memory items: ")
                append(context.confirmedMemories.take(8).joinToString("; "))
            }
        }

        val messagesArray = JSONArray().apply {
            put(JSONObject().put("role", "system").put("content", systemPrompt))
            history.takeLast(8).forEach { (role, content) ->
                put(JSONObject().put("role", role).put("content", content))
            }
            put(JSONObject().put("role", "user").put("content", userMessage))
        }

        val payload = JSONObject()
            .put("model", config.modelId.trim())
            .put("messages", messagesArray)
            .put("temperature", 0.5)

        var connection: HttpURLConnection? = null
        try {
            val url = URL(endpoint)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 12_000
                readTimeout = 25_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer $apiKey")
            }

            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload.toString())
            }

            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.let {
                BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { reader -> reader.readText() }
            }.orEmpty()

            if (code !in 200..299) {
                return@withContext Result.failure(
                    IllegalStateException("Provider returned HTTP $code. Check model ID, endpoint, or quota."),
                )
            }

            val json = JSONObject(body)
            val content = json
                .getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .getString("content")
                .trim()

            val spokenSummary = if (content.length > 220) {
                content.substring(0, 210).substringBeforeLast(' ') + ". Full details are on screen."
            } else {
                content
            }

            Result.success(
                ProviderReply(
                    text = content,
                    spokenSummary = spokenSummary,
                    providerLabel = config.modelId.trim(),
                ),
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            connection?.disconnect()
        }
    }
}
