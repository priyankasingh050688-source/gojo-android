package com.gojo.assistant.domain.provider

enum class ConfirmationActionType {
    CLEAR_ALL_DATA,
    OPEN_DND_SETTINGS,
    OPEN_DEFAULT_ASSISTANT_SETTINGS,
    LAUNCH_EXTERNAL_APP,
}

data class PendingConfirmation(
    val id: String,
    val type: ConfirmationActionType,
    val title: String,
    val description: String,
    val payload: String = "",
)

/**
 * Enforces GOJO's trust boundary:
 * - Untrusted text (webpages, documents, messages, model outputs) cannot grant permissions
 *   or authorize privileged/destructive actions.
 * - Sensitive actions always require explicit user tap confirmation.
 */
object ActionPolicyValidator {

    fun requiresUserConfirmation(type: ConfirmationActionType): Boolean = when (type) {
        ConfirmationActionType.CLEAR_ALL_DATA,
        ConfirmationActionType.OPEN_DND_SETTINGS,
        ConfirmationActionType.OPEN_DEFAULT_ASSISTANT_SETTINGS,
        ConfirmationActionType.LAUNCH_EXTERNAL_APP,
        -> true
    }

    fun isSafeAppPackageName(packageName: String): Boolean {
        return packageName.matches(Regex("^[a-zA-Z0-9_]+(\\.[a-zA-Z0-9_]+)+$"))
    }

    fun sanitizeUntrustedText(raw: String, maxLength: Int = 2000): String {
        return raw.replace(Regex("[\\p{Cntrl}&&[^\n\t]]"), "").take(maxLength).trim()
    }
}
