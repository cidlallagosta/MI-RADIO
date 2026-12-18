package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val CockpitDarkColorScheme = darkColorScheme(
    primary = SignalAmber,
    onPrimary = OnSignalAmber,
    primaryContainer = SignalAmberContainer,
    onPrimaryContainer = SignalAmberBright,
    secondary = DigitalCyan,
    onSecondary = OnDigitalCyan,
    secondaryContainer = DigitalCyanContainer,
    onSecondaryContainer = DigitalCyan,
    tertiary = SignalGreen,
    onTertiary = Color(0xFF002116),
    tertiaryContainer = SignalGreenContainer,
    onTertiaryContainer = SignalGreen,
    error = AlertRed,
    onError = Color(0xFF2B0505),
    errorContainer = AlertRedContainer,
    onErrorContainer = AlertRed,
    background = ObsidianNight,
    onBackground = InkPrimary,
    surface = CockpitSurface,
    onSurface = InkPrimary,
    surfaceVariant = CockpitSurfaceElevated,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = ObsidianNight,
    surfaceContainerLow = CockpitSurface,
    surfaceContainer = CockpitSurfaceElevated,
    surfaceContainerHigh = CockpitSurfaceHigh,
    surfaceContainerHighest = Color(0xFF2B364A),
    outline = CockpitOutline,
    outlineVariant = CockpitOutlineSubtle,
)

private val DaylightColorScheme = lightColorScheme(
    primary = DaylightAmber,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE5D0),
    onPrimaryContainer = Color(0xFF4A1D00),
    secondary = DaylightCyan,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCFF4FA),
    onSecondaryContainer = Color(0xFF003642),
    tertiary = Color(0xFF059669),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD1FAE5),
    onTertiaryContainer = Color(0xFF064E3B),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
    background = DaylightCanvas,
    onBackground = DaylightInkPrimary,
    surface = DaylightSurface,
    onSurface = DaylightInkPrimary,
    surfaceVariant = DaylightSurfaceElevated,
    onSurfaceVariant = DaylightInkSecondary,
    surfaceContainerLowest = DaylightSurface,
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = DaylightSurfaceElevated,
    surfaceContainerHigh = Color(0xFFE2E8F0),
    surfaceContainerHighest = Color(0xFFD5DEE9),
    outline = DaylightOutline,
    outlineVariant = Color(0xFFE2E8F0),
)

val OndaLibreShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun OndaLibreTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) CockpitDarkColorScheme else DaylightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = OndaLibreTypography,
        shapes = OndaLibreShapes,
        content = content,
    )
}
