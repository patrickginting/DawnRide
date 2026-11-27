package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

// Radius scale from Blueprint Section 7.8:
// Controls 8.dp, cards/list entries 12.dp, dialogs/sheets 24.dp, status badges pill.
val SunriseShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
)

val StatusBadgeShape = RoundedCornerShape(percent = 50)
