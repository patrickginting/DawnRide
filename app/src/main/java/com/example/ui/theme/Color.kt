package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Dark Obsidian + Crimson design tokens (DawnRide v4 Blueprint Section 1)
val BackgroundObsidian = Color(0xFF0F1013)
val SurfaceGraphite = Color(0xFF17181D)
val SurfaceElevated = Color(0xFF24252A)
val BorderHairline = Color(0xFF2A2D36)
val AccentCrimson = Color(0xFFFA3E32)
val TextPrimary = Color(0xFFF5F6FA)
val TextSecondary = Color(0xFF8E939E)
val MapExplored = Color(0xFF8A94A6)
val ErrorCoral = Color(0xFFFF5A52)

// Map layer roles. Kept out of ColorScheme intentionally.
object MapColors {
    val NewRoad = AccentCrimson
    val Explored = MapExplored
    val HintMarker = AccentCrimson

    // Distinct non-crimson colors for PRO multi-vehicle route history
    val Vehicles = listOf(
        Color(0xFF5C9CE6), // Steel Blue
        Color(0xFFE6A15C), // Warm Amber
        Color(0xFF4ECDC4), // Slate Teal
        Color(0xFFC084FC), // Soft Violet
    )

    fun vehicleColorName(index: Int): String {
        return when (index.coerceAtLeast(0) % Vehicles.size) {
            0 -> "Steel Blue"
            1 -> "Warm Amber"
            2 -> "Slate Teal"
            else -> "Soft Violet"
        }
    }
}
