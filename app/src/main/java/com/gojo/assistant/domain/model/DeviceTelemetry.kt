package com.gojo.assistant.domain.model

enum class ThermalLevel(val label: String, val isElevated: Boolean, val isDangerous: Boolean) {
    NONE("Nominal", isElevated = false, isDangerous = false),
    LIGHT("Warm (Light)", isElevated = false, isDangerous = false),
    MODERATE("Moderate Thermal Load", isElevated = true, isDangerous = false),
    SEVERE("Severe Thermal Pressure", isElevated = true, isDangerous = true),
    CRITICAL("Critical Thermal State", isElevated = true, isDangerous = true),
    EMERGENCY("Emergency Thermal Shutdown Risk", isElevated = true, isDangerous = true),
    SHUTDOWN("Thermal Shutdown Imminent", isElevated = true, isDangerous = true),
    UNAVAILABLE("Thermal API Unavailable", isElevated = false, isDangerous = false),
}

data class RuntimeDeviceSnapshot(
    val manufacturer: String,
    val model: String,
    val androidVersion: String,
    val apiLevel: Int,
    val totalRamMb: Long,
    val availableRamMb: Long,
    val lowMemory: Boolean,
    val totalStorageGb: Double,
    val availableStorageGb: Double,
    val batteryPercent: Int,
    val isCharging: Boolean,
    val batteryTempCelsius: Float?,
    val isBatterySaverOn: Boolean,
    val thermalLevel: ThermalLevel,
    val audioRoutes: List<String>,
    val isDefaultAssistant: Boolean,
    val hasMicPermission: Boolean,
    val hasNotificationPermission: Boolean,
    val hasDndPolicyAccess: Boolean,
    val hasUsageStatsAccess: Boolean,
    val hasGameUtilityIntent: Boolean,
    val gameUtilityLabel: String?,
    val capturedAtMillis: Long = System.currentTimeMillis(),
)
