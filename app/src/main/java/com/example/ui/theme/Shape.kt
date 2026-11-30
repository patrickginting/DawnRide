package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

// Corner radius hierarchy (DawnRide v4 Blueprint Section 1):
// Primary action buttons: 10.dp, nested/selection cards: 12.dp, primary cards: 16.dp, bottom sheet top: 24.dp
val PrimaryActionButtonShape = RoundedCornerShape(10.dp)
val NestedCardShape = RoundedCornerShape(12.dp)
val PrimaryCardShape = RoundedCornerShape(16.dp)
val BottomSheetTopShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
val StatusBadgeShape = RoundedCornerShape(percent = 50)

val DawnRideShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = PrimaryActionButtonShape,
    medium = NestedCardShape,
    large = PrimaryCardShape,
    extraLarge = BottomSheetTopShape,
)

val SunriseShapes = DawnRideShapes
