package com.gojo.assistant.platform

import android.content.Context
import androidx.work.WorkManager
import com.gojo.assistant.data.GojoPreferences
import com.gojo.assistant.domain.model.HollowPurpleActionItem
import com.gojo.assistant.domain.model.HollowPurpleActionItem.ActionStatus
import com.gojo.assistant.domain.model.HollowPurpleReport
import com.gojo.assistant.domain.model.HollowPurpleState
import com.gojo.assistant.domain.model.ResourceProfile
import com.gojo.assistant.domain.model.ThermalLevel

class HollowPurpleController(
    private val context: Context,
    private val preferences: GojoPreferences,
    private val telemetryCollector: DeviceTelemetryCollector,
) {

    fun activateHollowPurple(onThermalChecked: (() -> Unit)? = null): HollowPurpleReport {
        val current = preferences.activeProfile
        val previous = if (current == ResourceProfile.HOLLOW_PURPLE) {
            preferences.previousNonHollowProfile
        } else {
            current
        }
        preferences.previousNonHollowProfile = previous

        val snapshot = telemetryCollector.collect()
        onThermalChecked?.invoke()

        val actions = mutableListOf<HollowPurpleActionItem>()
        val tempC = snapshot.batteryTempCelsius
        val isThermalSevere = snapshot.thermalLevel.isDangerous || (tempC != null && tempC >= 43.0f)

        val foregroundApp = telemetryCollector.getRecentForegroundAppLabelIfPermitted()
        if (foregroundApp != null) {
            actions += HollowPurpleActionItem(
                id = "fg_app",
                title = "Foreground app detected",
                detail = "$foregroundApp (via user-granted Usage Access).",
                status = ActionStatus.APPLIED,
                reversible = false,
            )
        } else {
            actions += HollowPurpleActionItem(
                id = "fg_app",
                title = "Foreground app detection",
                detail = "Usage Access is not granted, so GOJO does not read which external app is open.",
                status = ActionStatus.UNAVAILABLE,
                reversible = false,
                requiresUserAction = true,
            )
        }

        if (isThermalSevere) {
            // Prioritize thermal safety: switch GOJO down to ECO instead of pushing performance
            preferences.activeProfile = ResourceProfile.ECO
            WorkManager.getInstance(context).cancelAllWorkByTag(TAG_NON_URGENT_SYNC)

            actions += HollowPurpleActionItem(
                id = "thermal_guard",
                title = "Thermal safety override engaged",
                detail = "Device reports ${snapshot.thermalLevel.label}" +
                    (tempC?.let { " (${"%.1f".format(it)}°C)" } ?: "") +
                    ". GOJO stepped down to Eco mode and paused its own background work.",
                status = ActionStatus.BLOCKED_THERMAL,
                reversible = true,
            )

            return HollowPurpleReport(
                state = HollowPurpleState.LIMITED,
                previousProfile = previous,
                summary = "Thermal safety limit triggered. GOJO reduced its own workload to Eco mode instead of pushing performance.",
                thermalSafetyWarning = "Device temperature is elevated (${snapshot.thermalLevel.label}). Let the phone cool or lower game graphics before continuing.",
                detectedForegroundApp = foregroundApp,
                actions = actions,
            )
        }

        // Apply safe, reversible GOJO-scoped optimizations
        preferences.activeProfile = ResourceProfile.HOLLOW_PURPLE
        WorkManager.getInstance(context).cancelAllWorkByTag(TAG_NON_URGENT_SYNC)

        actions += HollowPurpleActionItem(
            id = "gojo_profile",
            title = "GOJO resource profile → Hollow Purple",
            detail = "Switched from ${previous.displayName}. Reversible via \"Gojo, exit Hollow Purple.\"",
            status = ActionStatus.APPLIED,
            reversible = true,
        )
        actions += HollowPurpleActionItem(
            id = "gojo_bg_sync",
            title = "Paused nonessential GOJO background jobs",
            detail = "Canceled deferrable GOJO sync tasks and suspended local model preloading.",
            status = ActionStatus.APPLIED,
            reversible = true,
        )
        actions += HollowPurpleActionItem(
            id = "gojo_notif_anim",
            title = "Reduced GOJO animations & non-urgent alerts",
            detail = "Minimized GOJO UI motion and deferred non-urgent assistant notifications.",
            status = ActionStatus.APPLIED,
            reversible = true,
        )

        var limited = false
        if (snapshot.isBatterySaverOn) {
            limited = true
            actions += HollowPurpleActionItem(
                id = "battery_saver",
                title = "Android Battery Saver is active",
                detail = "System Battery Saver limits background power. You can turn it off in Android Settings if plugged in.",
                status = ActionStatus.PENDING_USER,
                reversible = false,
                requiresUserAction = true,
            )
        }

        if (snapshot.hasGameUtilityIntent && snapshot.gameUtilityLabel != null) {
            actions += HollowPurpleActionItem(
                id = "oem_game_tool",
                title = "${snapshot.gameUtilityLabel} available",
                detail = "Tap to open your phone's built-in game/performance utility manually.",
                status = ActionStatus.PENDING_USER,
                reversible = false,
                requiresUserAction = true,
            )
        } else {
            limited = true
            actions += HollowPurpleActionItem(
                id = "oem_game_tool",
                title = "Manufacturer game utility",
                detail = "No Samsung/OEM game utility launcher detected on this build; Android Battery Settings can be opened instead.",
                status = ActionStatus.UNAVAILABLE,
                reversible = false,
            )
        }

        if (!snapshot.hasDndPolicyAccess) {
            limited = true
            actions += HollowPurpleActionItem(
                id = "dnd_access",
                title = "Do Not Disturb (optional)",
                detail = "Notification Policy Access is not granted. GOJO will never change DND silently; grant access if you want an optional prompt.",
                status = ActionStatus.PENDING_USER,
                reversible = false,
                requiresUserAction = true,
            )
        }

        val thermalNote = if (snapshot.thermalLevel == ThermalLevel.MODERATE) {
            "Thermal load is currently Moderate. GOJO will monitor temperature and step down if heat increases."
        } else {
            null
        }

        val finalState = if (limited) HollowPurpleState.LIMITED else HollowPurpleState.ACTIVE
        val summary = buildString {
            append("Hollow Purple is ${finalState.name.lowercase()} (Battery: ${snapshot.batteryPercent}%, ")
            append("Thermal: ${snapshot.thermalLevel.label}, Free RAM: ${snapshot.availableRamMb} MB). ")
            append("GOJO applied safe internal optimizations without modifying system CPU/GPU limits or closing your apps.")
        }

        return HollowPurpleReport(
            state = finalState,
            previousProfile = previous,
            summary = summary,
            thermalSafetyWarning = thermalNote,
            detectedForegroundApp = foregroundApp,
            actions = actions,
        )
    }

    fun exitHollowPurple(): HollowPurpleReport {
        val restoreTo = preferences.previousNonHollowProfile
        preferences.activeProfile = restoreTo
        return HollowPurpleReport(
            state = HollowPurpleState.INACTIVE,
            previousProfile = restoreTo,
            summary = "Exited Hollow Purple cleanly and restored GOJO to ${restoreTo.displayName} mode.",
            actions = listOf(
                HollowPurpleActionItem(
                    id = "restore_profile",
                    title = "Restored ${restoreTo.displayName} profile",
                    detail = "All GOJO-internal Hollow Purple restrictions have been reversed.",
                    status = ActionStatus.APPLIED,
                    reversible = false,
                ),
            ),
        )
    }

    fun switchProfile(target: ResourceProfile): ResourceProfile {
        if (target == ResourceProfile.HOLLOW_PURPLE) {
            activateHollowPurple()
            return preferences.activeProfile
        }
        preferences.previousNonHollowProfile = target
        preferences.activeProfile = target
        if (!target.allowsBackgroundSync) {
            WorkManager.getInstance(context).cancelAllWorkByTag(TAG_NON_URGENT_SYNC)
        }
        return target
    }

    companion object {
        const val TAG_NON_URGENT_SYNC = "gojo_non_urgent_sync"
    }
}
