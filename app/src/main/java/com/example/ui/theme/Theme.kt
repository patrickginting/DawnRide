package com.example.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

val DawnRideColorScheme = darkColorScheme(
    primary = AccentCrimson,
    onPrimary = TextPrimary,
    secondary = SurfaceElevated,
    onSecondary = TextPrimary,
    tertiary = MapExplored,
    onTertiary = BackgroundObsidian,
    background = BackgroundObsidian,
    onBackground = TextPrimary,
    surface = SurfaceGraphite,
    onSurface = TextPrimary,
    surfaceContainer = SurfaceElevated,
    surfaceContainerLow = SurfaceGraphite,
    surfaceContainerHigh = SurfaceElevated,
    surfaceContainerHighest = SurfaceElevated,
    surfaceContainerLowest = BackgroundObsidian,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = TextSecondary,
    outlineVariant = BorderHairline,
    error = ErrorCoral,
    onError = TextPrimary,
)

@Composable
fun DawnRideTheme(
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = false
                controller.isAppearanceLightNavigationBars = false
            }
        }
    }

    MaterialTheme(
        colorScheme = DawnRideColorScheme,
        shapes = DawnRideShapes,
        typography = SunriseTypography,
        content = content,
    )
}

@Composable
fun SunriseTheme(
    content: @Composable () -> Unit,
) {
    DawnRideTheme(content = content)
}
