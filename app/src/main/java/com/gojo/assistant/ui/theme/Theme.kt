package com.gojo.assistant.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.gojo.assistant.data.ThemePreference

object GojoColors {
    val DeepNavy = Color(0xFF0A0F1E)
    val GraphiteSurface = Color(0xFF121829)
    val ElevatedSlate = Color(0xFF1B243B)
    val BlueViolet = Color(0xFF5B8DEF)
    val HollowPurple = Color(0xFF8B5CF6)
    val HollowPurpleMuted = Color(0xFF33255E)
    val SoftText = Color(0xFFE6ECF7)
    val MutedText = Color(0xFF9AA8C7)
    val SafeGreen = Color(0xFF34D399)
    val AmberWarn = Color(0xFFFBBF24)
    val ThermalRed = Color(0xFFF87171)

    val LightBg = Color(0xFFF3F6FC)
    val LightSurface = Color(0xFFFFFFFF)
    val LightVariant = Color(0xFFE5ECF7)
    val LightBlueViolet = Color(0xFF2F5FD0)
    val LightPurple = Color(0xFF6D3FD6)
    val LightInk = Color(0xFF0F172A)
    val LightMutedInk = Color(0xFF475569)
}

private val DarkColors = darkColorScheme(
    primary = GojoColors.BlueViolet,
    onPrimary = Color(0xFF081226),
    primaryContainer = Color(0xFF1E325F),
    onPrimaryContainer = GojoColors.SoftText,
    secondary = GojoColors.HollowPurple,
    onSecondary = Color.White,
    secondaryContainer = GojoColors.HollowPurpleMuted,
    onSecondaryContainer = Color(0xFFEDE9FE),
    background = GojoColors.DeepNavy,
    onBackground = GojoColors.SoftText,
    surface = GojoColors.GraphiteSurface,
    onSurface = GojoColors.SoftText,
    surfaceVariant = GojoColors.ElevatedSlate,
    onSurfaceVariant = GojoColors.MutedText,
    error = GojoColors.ThermalRed,
    outline = Color(0xFF2A3654),
)

private val LightColors = lightColorScheme(
    primary = GojoColors.LightBlueViolet,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE6FF),
    onPrimaryContainer = GojoColors.LightInk,
    secondary = GojoColors.LightPurple,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE5FF),
    onSecondaryContainer = Color(0xFF241154),
    background = GojoColors.LightBg,
    onBackground = GojoColors.LightInk,
    surface = GojoColors.LightSurface,
    onSurface = GojoColors.LightInk,
    surfaceVariant = GojoColors.LightVariant,
    onSurfaceVariant = GojoColors.LightMutedInk,
    error = Color(0xFFDC2626),
    outline = Color(0xFFCBD5E1),
)

private val GojoTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleMedium = TextStyle(
        fontSize = 17.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 23.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
    ),
)

@Composable
fun GojoTheme(
    themePreference: ThemePreference = ThemePreference.SYSTEM,
    isHollowPurpleActive: Boolean = false,
    content: @Composable () -> Unit,
) {
    val useDark = when (themePreference) {
        ThemePreference.DARK -> true
        ThemePreference.LIGHT -> false
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
    }
    val baseScheme = if (useDark) DarkColors else LightColors
    val colorScheme = if (isHollowPurpleActive) {
        baseScheme.copy(
            primary = if (useDark) GojoColors.HollowPurple else GojoColors.LightPurple,
            primaryContainer = if (useDark) GojoColors.HollowPurpleMuted else Color(0xFFEDE5FF),
        )
    } else {
        baseScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = GojoTypography,
        content = content,
    )
}
