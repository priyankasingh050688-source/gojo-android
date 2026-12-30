package com.gojo.assistant.platform

import android.Manifest
import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.NotificationManager
import android.app.role.RoleManager
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.Process
import android.os.StatFs
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.gojo.assistant.domain.model.RuntimeDeviceSnapshot
import com.gojo.assistant.domain.model.ThermalLevel
import com.gojo.assistant.service.GojoVoiceInteractionService

class DeviceTelemetryCollector(private val context: Context) {

    fun collect(): RuntimeDeviceSnapshot {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)

        val statFs = StatFs(Environment.getDataDirectory().path)
        val totalStorageGb = statFs.totalBytes / (1024.0 * 1024.0 * 1024.0)
        val availStorageGb = statFs.availableBytes / (1024.0 * 1024.0 * 1024.0)

        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) (level * 100) / scale else -1
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val rawTemp = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
        val tempCelsius = if (rawTemp != Int.MIN_VALUE && rawTemp > 0) rawTemp / 10f else null

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val batterySaver = powerManager.isPowerSaveMode
        val thermalLevel = readThermalLevel(powerManager)

        val audioRoutes = readAudioRoutes()
        val isDefaultAssistant = checkIsDefaultAssistant()

        val hasMic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED

        val hasNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val hasDndAccess = notificationManager.isNotificationPolicyAccessGranted
        val hasUsageAccess = checkUsageStatsAccess()
        val gameUtility = findGameUtility()

        return RuntimeDeviceSnapshot(
            manufacturer = Build.MANUFACTURER.orEmpty().ifBlank { "Unknown" },
            model = Build.MODEL.orEmpty().ifBlank { "Unknown" },
            androidVersion = Build.VERSION.RELEASE.orEmpty().ifBlank { "Unknown" },
            apiLevel = Build.VERSION.SDK_INT,
            totalRamMb = memInfo.totalMem / (1024L * 1024L),
            availableRamMb = memInfo.availMem / (1024L * 1024L),
            lowMemory = memInfo.lowMemory,
            totalStorageGb = totalStorageGb,
            availableStorageGb = availStorageGb,
            batteryPercent = batteryPct,
            isCharging = isCharging,
            batteryTempCelsius = tempCelsius,
            isBatterySaverOn = batterySaver,
            thermalLevel = thermalLevel,
            audioRoutes = audioRoutes,
            isDefaultAssistant = isDefaultAssistant,
            hasMicPermission = hasMic,
            hasNotificationPermission = hasNotif,
            hasDndPolicyAccess = hasDndAccess,
            hasUsageStatsAccess = hasUsageAccess,
            hasGameUtilityIntent = gameUtility != null,
            gameUtilityLabel = gameUtility?.second,
        )
    }

    private fun readThermalLevel(powerManager: PowerManager): ThermalLevel {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return ThermalLevel.UNAVAILABLE
        }
        return when (powerManager.currentThermalStatus) {
            PowerManager.THERMAL_STATUS_NONE -> ThermalLevel.NONE
            PowerManager.THERMAL_STATUS_LIGHT -> ThermalLevel.LIGHT
            PowerManager.THERMAL_STATUS_MODERATE -> ThermalLevel.MODERATE
            PowerManager.THERMAL_STATUS_SEVERE -> ThermalLevel.SEVERE
            PowerManager.THERMAL_STATUS_CRITICAL -> ThermalLevel.CRITICAL
            PowerManager.THERMAL_STATUS_EMERGENCY -> ThermalLevel.EMERGENCY
            PowerManager.THERMAL_STATUS_SHUTDOWN -> ThermalLevel.SHUTDOWN
            else -> ThermalLevel.UNAVAILABLE
        }
    }

    private fun readAudioRoutes(): List<String> {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val labels = outputs.mapNotNull { device ->
            when (device.type) {
                AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Speaker"
                AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "Earpiece"
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                -> "Wired Audio"
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                AudioDeviceInfo.TYPE_BLE_HEADSET,
                AudioDeviceInfo.TYPE_BLE_SPEAKER,
                -> "Bluetooth (${device.productName})"
                AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_USB_DEVICE,
                -> "USB Audio"
                else -> null
            }
        }.distinct()
        return labels.ifEmpty { listOf("Default Device Audio") }
    }

    fun checkIsDefaultAssistant(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_ASSISTANT)) {
                return roleManager.isRoleHeld(RoleManager.ROLE_ASSISTANT)
            }
        }
        val assistantSetting = runCatching {
            Settings.Secure.getString(context.contentResolver, "assistant")
        }.getOrNull().orEmpty()
        val expectedComponent = ComponentName(context, GojoVoiceInteractionService::class.java).flattenToString()
        return assistantSetting == expectedComponent || assistantSetting.startsWith("${context.packageName}/")
    }

    fun checkUsageStatsAccess(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun getRecentForegroundAppLabelIfPermitted(): String? {
        if (!checkUsageStatsAccess()) return null
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null
        val now = System.currentTimeMillis()
        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 120_000L, now)
        val latest = stats
            ?.filter { it.packageName != context.packageName && it.lastTimeUsed > now - 120_000L }
            ?.maxByOrNull { it.lastTimeUsed }
            ?: return null

        return runCatching {
            val appInfo = context.packageManager.getApplicationInfo(latest.packageName, 0)
            context.packageManager.getApplicationLabel(appInfo).toString()
        }.getOrNull() ?: latest.packageName
    }

    fun findGameUtility(): Pair<Intent, String>? {
        val pm = context.packageManager
        val candidates = listOf(
            "com.samsung.android.game.gamehome" to "Samsung Gaming Hub",
            "com.samsung.android.game.gametools" to "Samsung Game Booster",
            "com.samsung.android.lool" to "Samsung Device Care",
        )
        for ((pkg, label) in candidates) {
            val launchIntent = pm.getLaunchIntentForPackage(pkg)
            if (launchIntent != null) {
                return launchIntent to label
            }
        }
        return null
    }
}
