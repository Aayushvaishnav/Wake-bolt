package com.wakebolt.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.wakebolt.app.domain.model.ThemeMode

@Immutable
data class WakeBoltColors(
    val bgCanvas: Color,
    val bgSurface: Color,
    val bgSurfaceVariant: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accentCyan: Color,
    val accentCoral: Color,
    val accentDarkPill: Color,
    val accentDarkPillText: Color,
    val inactiveSwitchTrack: Color,
    val hairlineDivider: Color,
    val overlayScrim: Color,
    val isDark: Boolean
)

val LightWakeBoltColors = WakeBoltColors(
    bgCanvas = Color(0xFFF4F6FA),
    bgSurface = Color(0xFFFFFFFF),
    bgSurfaceVariant = Color(0xFFE9EDF5),
    textPrimary = Color(0xFF1C212B),
    textSecondary = Color(0xFF6E7787),
    textMuted = Color(0xFFA9B2C3),
    accentCyan = Color(0xFF21B8E0),
    accentCoral = Color(0xFFF23847),
    accentDarkPill = Color(0xFF1C212B),
    accentDarkPillText = Color(0xFFFFFFFF),
    inactiveSwitchTrack = Color(0xFFC2C8D4),
    hairlineDivider = Color(0xFFE3E8F0),
    overlayScrim = Color(0x80000000),
    isDark = false
)

val DarkWakeBoltColors = WakeBoltColors(
    bgCanvas = Color(0xFF0F1218),
    bgSurface = Color(0xFF1A1F29),
    bgSurfaceVariant = Color(0xFF242B38),
    textPrimary = Color(0xFFF4F6FA),
    textSecondary = Color(0xFF9BA5B8),
    textMuted = Color(0xFF5D6678),
    accentCyan = Color(0xFF2AC8F0),
    accentCoral = Color(0xFFFF4757),
    accentDarkPill = Color(0xFF2AC8F0),
    accentDarkPillText = Color(0xFF0F1218),
    inactiveSwitchTrack = Color(0xFF3A4354),
    hairlineDivider = Color(0xFF252C3A),
    overlayScrim = Color(0xB3000000),
    isDark = true
)

val LocalWakeBoltColors = staticCompositionLocalOf { LightWakeBoltColors }

object WakeBoltTypography {
    private val baseFamily = FontFamily.SansSerif

    val alarmCardTime = TextStyle(
        fontFamily = baseFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = "tnum"
    )

    val alarmCardPeriod = TextStyle(
        fontFamily = baseFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 18.sp,
        fontFeatureSettings = "tnum"
    )

    val activeRingClock = TextStyle(
        fontFamily = baseFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 56.sp,
        letterSpacing = (-1.0).sp,
        fontFeatureSettings = "tnum"
    )

    val mathEquation = TextStyle(
        fontFamily = baseFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 42.sp,
        fontFeatureSettings = "tnum"
    )

    val nextAlarmHeader = TextStyle(
        fontFamily = baseFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        fontFeatureSettings = "tnum"
    )

    val sectionTitle = TextStyle(
        fontFamily = baseFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp
    )

    val bodyItem = TextStyle(
        fontFamily = baseFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp
    )

    val microWeekday = TextStyle(
        fontFamily = baseFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        letterSpacing = 1.2.sp
    )

    val bottomNavLabel = TextStyle(
        fontFamily = baseFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp
    )
}

@Composable
fun WakeBoltTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    forceDark: Boolean = false,
    content: @Composable () -> Unit
) {
    val useDark = forceDark || when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val wbColors = if (useDark) DarkWakeBoltColors else LightWakeBoltColors

    val materialScheme = if (useDark) {
        darkColorScheme(
            primary = wbColors.accentCyan,
            onPrimary = Color(0xFF0F1218),
            secondary = wbColors.accentCoral,
            onSecondary = Color.White,
            background = wbColors.bgCanvas,
            onBackground = wbColors.textPrimary,
            surface = wbColors.bgSurface,
            onSurface = wbColors.textPrimary,
            surfaceVariant = wbColors.bgSurfaceVariant,
            onSurfaceVariant = wbColors.textSecondary,
            outline = wbColors.hairlineDivider
        )
    } else {
        lightColorScheme(
            primary = wbColors.accentCyan,
            onPrimary = Color.White,
            secondary = wbColors.accentCoral,
            onSecondary = Color.White,
            background = wbColors.bgCanvas,
            onBackground = wbColors.textPrimary,
            surface = wbColors.bgSurface,
            onSurface = wbColors.textPrimary,
            surfaceVariant = wbColors.bgSurfaceVariant,
            onSurfaceVariant = wbColors.textSecondary,
            outline = wbColors.hairlineDivider
        )
    }

    val typography = Typography(
        headlineMedium = WakeBoltTypography.nextAlarmHeader,
        titleMedium = WakeBoltTypography.sectionTitle,
        bodyLarge = WakeBoltTypography.bodyItem,
        labelSmall = WakeBoltTypography.bottomNavLabel
    )

    CompositionLocalProvider(LocalWakeBoltColors provides wbColors) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = typography,
            content = content
        )
    }
}

object WakeBoltThemeTokens {
    val colors: WakeBoltColors
        @Composable
        get() = LocalWakeBoltColors.current
}
