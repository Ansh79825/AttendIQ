package com.attendiq.core.designsystem

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val LocalReducedMotion = staticCompositionLocalOf { false }
val LocalIsDarkTheme = staticCompositionLocalOf { false }

data class AccentPaletteSpec(
    val key: String,
    val label: String,
    val primaryLight: Color,
    val primaryContainerLight: Color,
    val primaryDark: Color,
    val primaryContainerDark: Color,
    val secondary: Color
)

object AttendIQColors {
    val IndigoPrimary = Color(0xFF3949AB)
    val IndigoDark = Color(0xFF1A237E)
    val TealAccent = Color(0xFF00897B)
    val AmberAccent = Color(0xFFF59E0B)

    val SafeGreen = Color(0xFF16A34A)
    val SafeGreenLight = Color(0xFF86EFAC)
    val SafeGreenContainer = Color(0xFFDCFCE7)
    val SafeGreenDarkContainer = Color(0xFF143522)

    val WarningAmber = Color(0xFFD97706)
    val WarningAmberContainer = Color(0xFFFEF3C7)
    val WarningAmberDarkContainer = Color(0xFF3A2A0A)

    val DangerRed = Color(0xFFDC2626)
    val DangerRedContainer = Color(0xFFFEE2E2)
    val DangerRedDarkContainer = Color(0xFF3D1717)

    val NeutralGrey = Color(0xFF64748B)
    val NeutralGreyContainer = Color(0xFFE2E8F0)
    val NeutralGreyDarkContainer = Color(0xFF283244)

    val AccentPalettes = listOf(
        AccentPaletteSpec("INDIGO", "Indigo", Color(0xFF3949AB), Color(0xFFE0E7FF), Color(0xFF9FA8DA), Color(0xFF283593), Color(0xFF00897B)),
        AccentPaletteSpec("TEAL", "Teal", Color(0xFF0F766E), Color(0xFFCCFBF1), Color(0xFF5EEAD4), Color(0xFF115E59), Color(0xFF6366F1)),
        AccentPaletteSpec("EMERALD", "Emerald", Color(0xFF047857), Color(0xFFD1FAE5), Color(0xFF6EE7B7), Color(0xFF065F46), Color(0xFF0EA5E9)),
        AccentPaletteSpec("CRIMSON", "Crimson", Color(0xFFBE123C), Color(0xFFFFE4E6), Color(0xFFFDA4AF), Color(0xFF881337), Color(0xFFF59E0B)),
        AccentPaletteSpec("AMBER", "Amber", Color(0xFFB45309), Color(0xFFFEF3C7), Color(0xFFFCD34D), Color(0xFF78350F), Color(0xFF0D9488)),
        AccentPaletteSpec("VIOLET", "Violet", Color(0xFF6D28D9), Color(0xFFEDE9FE), Color(0xFFC4B5FD), Color(0xFF4C1D95), Color(0xFFEC4899))
    )
}

private fun buildLightScheme(accent: AccentPaletteSpec): ColorScheme = lightColorScheme(
    primary = accent.primaryLight,
    onPrimary = Color.White,
    primaryContainer = accent.primaryContainerLight,
    onPrimaryContainer = Color(0xFF0F172A),
    secondary = accent.secondary,
    onSecondary = Color.White,
    secondaryContainer = accent.secondary.copy(alpha = 0.16f),
    onSecondaryContainer = Color(0xFF0F172A),
    tertiary = AttendIQColors.AmberAccent,
    background = Color(0xFFF5F7FC),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFECEFF6),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFE2E8F0),
    error = AttendIQColors.DangerRed
)

private fun buildDarkScheme(accent: AccentPaletteSpec, amoled: Boolean): ColorScheme = darkColorScheme(
    primary = accent.primaryDark,
    onPrimary = Color(0xFF090D1F),
    primaryContainer = accent.primaryContainerDark,
    onPrimaryContainer = Color(0xFFF1F5F9),
    secondary = if (amoled) Color(0xFF5EEAD4) else accent.secondary,
    onSecondary = Color(0xFF042F2E),
    secondaryContainer = Color(0xFF115E59).copy(alpha = 0.55f),
    onSecondaryContainer = Color(0xFFCCFBF1),
    tertiary = Color(0xFFFBBF24),
    background = if (amoled) Color(0xFF000000) else Color(0xFF0B1120),
    onBackground = Color(0xFFF8FAFC),
    surface = if (amoled) Color(0xFF0A0A0E) else Color(0xFF131C31),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = if (amoled) Color(0xFF16161D) else Color(0xFF1E293B),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = if (amoled) Color(0xFF2B2B38) else Color(0xFF334155),
    outlineVariant = if (amoled) Color(0xFF1E1E28) else Color(0xFF263349),
    error = Color(0xFFF87171)
)

private val AttendIQTypography = Typography(
    displaySmall = TextStyle(fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.6).sp),
    headlineMedium = TextStyle(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.3).sp),
    headlineSmall = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 13.5.sp, lineHeight = 19.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 11.5.sp, lineHeight = 15.sp, fontWeight = FontWeight.SemiBold),
    labelSmall = TextStyle(fontSize = 10.5.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium)
)

private val BunkifyShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AttendIQTheme(
    darkThemeMode: String = "SYSTEM",
    dynamicColor: Boolean = false,
    accentPalette: String = "INDIGO",
    reducedMotion: Boolean = false,
    content: @Composable () -> Unit
) {
    val isAmoled = darkThemeMode == "AMOLED"
    val isDark = when (darkThemeMode) {
        "LIGHT" -> false
        "DARK", "AMOLED" -> true
        else -> isSystemInDarkTheme()
    }
    val accent = AttendIQColors.AccentPalettes.firstOrNull { it.key == accentPalette }
        ?: AttendIQColors.AccentPalettes.first()
    val context = LocalContext.current
    val scheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val base = if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            if (isAmoled) base.copy(background = Color.Black, surface = Color(0xFF0A0A0E)) else base
        }
        isDark -> buildDarkScheme(accent, isAmoled)
        else -> buildLightScheme(accent)
    }

    CompositionLocalProvider(
        LocalReducedMotion provides reducedMotion,
        LocalIsDarkTheme provides isDark
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = AttendIQTypography,
            shapes = BunkifyShapes,
            content = content
        )
    }
}
