package com.gojo.assistant.domain.model

enum class ResourceProfile(
    val displayName: String,
    val subtitle: String,
    val allowsBackgroundSync: Boolean,
    val allowsModelPreload: Boolean,
    val deferNonUrgentNotifications: Boolean,
    val reduceAnimations: Boolean,
) {
    ECO(
        displayName = "Eco",
        subtitle = "Minimizes GOJO background work and favors battery life.",
        allowsBackgroundSync = false,
        allowsModelPreload = false,
        deferNonUrgentNotifications = true,
        reduceAnimations = true,
    ),
    BALANCED(
        displayName = "Balanced",
        subtitle = "Default everyday profile with normal responsiveness.",
        allowsBackgroundSync = true,
        allowsModelPreload = true,
        deferNonUrgentNotifications = false,
        reduceAnimations = false,
    ),
    PERFORMANCE(
        displayName = "Performance",
        subtitle = "Prioritizes GOJO responsiveness while pausing competing GOJO background jobs.",
        allowsBackgroundSync = false,
        allowsModelPreload = true,
        deferNonUrgentNotifications = false,
        reduceAnimations = false,
    ),
    GAMING(
        displayName = "Gaming",
        subtitle = "Minimizes GOJO background jobs, notifications, and animation overhead during games.",
        allowsBackgroundSync = false,
        allowsModelPreload = false,
        deferNonUrgentNotifications = true,
        reduceAnimations = true,
    ),
    HEAVY_TASK(
        displayName = "Heavy Task",
        subtitle = "Conserves memory and schedules GOJO tasks conservatively for multitasking.",
        allowsBackgroundSync = false,
        allowsModelPreload = false,
        deferNonUrgentNotifications = true,
        reduceAnimations = true,
    ),
    HOLLOW_PURPLE(
        displayName = "Hollow Purple",
        subtitle = "Safe high-focus workload preparation with thermal safety and reversible changes.",
        allowsBackgroundSync = false,
        allowsModelPreload = false,
        deferNonUrgentNotifications = true,
        reduceAnimations = true,
    ),
}
