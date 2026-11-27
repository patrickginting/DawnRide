package com.example.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

// Single fixed dark color scheme, no dynamic color (Blueprint Section 7.5 & D-04/D-18)
val SunriseColorScheme = darkColorScheme(
    primary = SoftCrimson,
    onPrimary = MidnightLapis,
    secondary = DuskIndigo,
    onSecondary = IvoryMist,
    tertiary = PlumSmoke,
    onTertiary = MidnightLapis,
    background = MidnightLapis,
    onBackground = IvoryMist,
    surface = MidnightLapis,
    onSurface = IvoryMist,
    surfaceContainer = DuskIndigo,
    surfaceContainerLow = DuskIndigo,
    surfaceContainerHigh = DuskIndigo,
    surfaceContainerHighest = DuskIndigo,
    surfaceContainerLowest = MidnightLapis,
    surfaceVariant = DuskIndigo,
    onSurfaceVariant = IvoryMistSecondary,
    outline = SkyHaze,
    outlineVariant = WaterSilkHairline,
    error = PlumBloomErr,
    onError = MidnightLapis,
)

@Composable
fun SunriseTheme(
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                // Keep system bar icons light on the dark Midnight Lapis surface
                controller.isAppearanceLightStatusBars = false
                controller.isAppearanceLightNavigationBars = false
            }
        }
    }

    MaterialTheme(
        colorScheme = SunriseColorScheme,
        shapes = SunriseShapes,
        typography = SunriseTypography,
        content = content,
    )
}
