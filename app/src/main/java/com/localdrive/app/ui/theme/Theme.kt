package com.localdrive.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val MtBgDark = Color(0xFF1E1E1E)
val MtSurfaceDark = Color(0xFF252526)
val MtToolbarDark = Color(0xFF2D2D30)
val MtDividerDark = Color(0xFF3C3F41)
val MtAccentBlue = Color(0xFF4A9EFF)

val DriveBlue = MtAccentBlue
val DriveBlueDark = MtAccentBlue
val DriveGreen = Color(0xFF4EC9B0)
val DriveYellow = Color(0xFFDCDCAA)
val DriveRed = Color(0xFFF44747)
val DrivePurple = Color(0xFFC586C0)
val DriveOrange = Color(0xFFCE9178)

private val DarkColors = darkColorScheme(
    primary = MtAccentBlue,
    onPrimary = Color(0xFF0A192F),
    primaryContainer = Color(0xFF1B3A5C),
    onPrimaryContainer = Color(0xFFD6E9FF),
    secondary = Color(0xFF9CDCFE),
    secondaryContainer = MtToolbarDark,
    onSecondaryContainer = Color(0xFFE6E6E6),
    background = MtBgDark,
    onBackground = Color(0xFFE6E6E6),
    surface = MtSurfaceDark,
    onSurface = Color(0xFFE6E6E6),
    surfaceVariant = MtToolbarDark,
    onSurfaceVariant = Color(0xFF9E9E9E),
    outlineVariant = MtDividerDark,
    error = DriveRed
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF1976D2),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD8E8FA),
    onPrimaryContainer = Color(0xFF0D2D52),
    secondary = Color(0xFF455A64),
    secondaryContainer = Color(0xFFECEFF1),
    onSecondaryContainer = Color(0xFF1E293B),
    background = Color(0xFFF5F6F7),
    onBackground = Color(0xFF1F2937),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1F2937),
    surfaceVariant = Color(0xFFEBEEF0),
    onSurfaceVariant = Color(0xFF606770),
    outlineVariant = Color(0xFFD8DCE0),
    error = Color(0xFFD32F2F)
)

private val AppTypography = Typography(
    headlineSmall = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.Normal),
    labelMedium = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 10.5.sp, fontWeight = FontWeight.Normal)
)

@Composable
fun LocalDriveTheme(
    themeMode: String = "DARK",
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        "LIGHT" -> false
        "SYSTEM" -> isSystemInDarkTheme()
        else -> true
    }
    val context = LocalContext.current
    val scheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = scheme, typography = AppTypography, content = content)
}
