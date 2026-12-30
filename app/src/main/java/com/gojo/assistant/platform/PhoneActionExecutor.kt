package com.gojo.assistant.platform

import android.app.PendingIntent
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.gojo.assistant.R
import com.gojo.assistant.domain.model.SettingsTarget
import com.gojo.assistant.domain.provider.ActionPolicyValidator
import com.gojo.assistant.service.ReminderWorker
import com.gojo.assistant.ui.assist.AssistActivity
import java.util.concurrent.TimeUnit

data class InstalledAppEntry(
    val label: String,
    val packageName: String,
)

class PhoneActionExecutor(
    private val context: Context,
    private val telemetryCollector: DeviceTelemetryCollector,
) {

    fun queryLaunchableApps(): List<InstalledAppEntry> {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolved = pm.queryIntentActivities(mainIntent, PackageManager.MATCH_ALL)
        return resolved
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == context.packageName) return@mapNotNull null
                val label = info.loadLabel(pm)?.toString()?.trim().orEmpty().ifBlank { pkg }
                InstalledAppEntry(label = label, packageName = pkg)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun findAppByQuery(query: String): InstalledAppEntry? {
        val q = query.trim().lowercase()
        val apps = queryLaunchableApps()
        return apps.firstOrNull { it.label.lowercase() == q }
            ?: apps.firstOrNull { it.label.lowercase().contains(q) }
            ?: apps.firstOrNull { it.packageName.lowercase().contains(q) }
    }

    fun launchApp(packageName: String): Result<String> {
        if (!ActionPolicyValidator.isSafeAppPackageName(packageName)) {
            return Result.failure(IllegalArgumentException("Invalid package identifier."))
        }
        val intent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return Result.failure(IllegalStateException("App is not launchable or not installed."))
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            packageName
        }
    }

    fun openGameUtility(): Result<String> {
        val utility = telemetryCollector.findGameUtility()
            ?: return openSettings(SettingsTarget.BATTERY_SAVER).map { "Android Battery Saver Settings" }
        val (intent, label) = utility
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            label
        }
    }

    fun buildDefaultAssistantSettingsIntent(): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_ASSISTANT) &&
                !roleManager.isRoleHeld(RoleManager.ROLE_ASSISTANT)
            ) {
                return roleManager.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT)
            }
        }
        return Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)
    }

    fun openSettings(target: SettingsTarget): Result<String> {
        val intent = when (target) {
            SettingsTarget.DEFAULT_ASSISTANT -> Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)
            SettingsTarget.DND_ACCESS -> Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            SettingsTarget.USAGE_ACCESS -> Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
            SettingsTarget.BATTERY_SAVER -> Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
            SettingsTarget.APP_DETAILS -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = android.net.Uri.fromParts("package", context.packageName, null)
            }
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            target.name
        }.recoverCatching {
            val fallback = Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(fallback)
            "SETTINGS"
        }
    }

    fun shareText(text: String) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(shareIntent, "Share via").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun scheduleReminder(reminderId: Long, title: String, delayMinutes: Long) {
        val data = Data.Builder()
            .putLong(ReminderWorker.KEY_REMINDER_ID, reminderId)
            .putString(ReminderWorker.KEY_TITLE, title)
            .build()
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delayMinutes.coerceAtLeast(1L), TimeUnit.MINUTES)
            .setInputData(data)
            .addTag("gojo_reminder_$reminderId")
            .build()
        WorkManager.getInstance(context).enqueue(request)
    }

    fun pinSummonShortcut(): Boolean {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
            return false
        }
        val launchIntent = Intent(context, AssistActivity::class.java).apply {
            action = AssistActivity.ACTION_SUMMON
        }
        val shortcut = ShortcutInfoCompat.Builder(context, "gojo_pinned_summon")
            .setShortLabel(context.getString(R.string.shortcut_summon_short))
            .setLongLabel(context.getString(R.string.shortcut_summon_long))
            .setIcon(IconCompat.createWithResource(context, R.drawable.ic_gojo_tile))
            .setIntent(launchIntent)
            .build()
        val callback = PendingIntent.getBroadcast(
            context,
            1001,
            Intent("com.gojo.assistant.SHORTCUT_PINNED"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return ShortcutManagerCompat.requestPinShortcut(context, shortcut, callback.intentSender)
    }
}
