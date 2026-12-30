package com.gojo.assistant.domain.model

enum class HollowPurpleState {
    INACTIVE,
    PREPARING,
    ACTIVE,
    LIMITED,
}

data class HollowPurpleActionItem(
    val id: String,
    val title: String,
    val detail: String,
    val status: ActionStatus,
    val reversible: Boolean,
    val requiresUserAction: Boolean = false,
) {
    enum class ActionStatus {
        APPLIED,
        PENDING_USER,
        UNAVAILABLE,
        BLOCKED_THERMAL,
    }
}

data class HollowPurpleReport(
    val state: HollowPurpleState,
    val previousProfile: ResourceProfile,
    val summary: String,
    val thermalSafetyWarning: String? = null,
    val detectedForegroundApp: String? = null,
    val actions: List<HollowPurpleActionItem> = emptyList(),
    val timestampMillis: Long = System.currentTimeMillis(),
)
