package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Owner palette from January_sunrise.css (Blueprint Section 7.2 & 7.5)
val MidnightLapis = Color(0xFF2B3349)
val DuskIndigo = Color(0xFF405371)
val WaterSilk = Color(0xFF6E7D99)
val SkyHaze = Color(0xFF9AA6C3)
val PlumSmoke = Color(0xFFCBA9C8)
val PlumBloom = Color(0xFFF9A5BD)
val PlumBloomErr = Color(0xFFFE7C95) // Errors only
val SoftCrimson = Color(0xFFFD7256)
val IvoryMist = Color(0xFFF4F1F8) // Added neutral for accessible text contrast

// Derived semantic alpha tokens (Blueprint Section 7.4 & 7.5)
val IvoryMistSecondary = IvoryMist.copy(alpha = 0.78f)
val WaterSilkHairline = WaterSilk.copy(alpha = 0.40f)

// Map layer roles (Blueprint Section 7.6). Kept out of ColorScheme intentionally.
object MapColors {
    val NewRoad = SoftCrimson
    val Explored = SkyHaze
    val Vehicles = listOf(SkyHaze, PlumSmoke, PlumBloom) // Vehicle 1, 2, 3
}

// Verbatim color stops from January_sunrise.css (Blueprint Section 7.2)
// Used only for the decorative sunrise band on S8 (no text placed on top).
val SunriseBandStops: Array<Pair<Float, Color>> = arrayOf(
    0.0005f to Color(0xFF2B3349),
    0.0781f to Color(0xFF303B53),
    0.1563f to Color(0xFF3F506D),
    0.2344f to Color(0xFF596A87),
    0.3125f to Color(0xFF7886A3),
    0.3906f to Color(0xFF9CA2C0),
    0.4844f to Color(0xFFCCA9C6),
    0.5781f to Color(0xFFF4A4BC),
    0.6563f to Color(0xFFFC91A8),
    0.7344f to Color(0xFFFE7D92),
    0.8125f to Color(0xFFFD7878),
    0.8906f to Color(0xFFFD735D),
    0.9531f to Color(0xFFFD7256),
    0.9995f to Color(0xFFFD7256),
)
