package com.example.ui.components

import android.provider.Settings
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.TextPrimary

/**
 * Accessible focus ring for keyboard and D-pad navigation.
 */
fun Modifier.ivoryFocusRing(
    shape: Shape,
    width: Dp = 2.dp,
): Modifier = composed {
    var isFocused by remember { mutableStateOf(false) }
    this
        .onFocusChanged { focusState ->
            isFocused = focusState.isFocused
        }
        .then(
            if (isFocused) {
                Modifier.border(
                    width = width,
                    color = TextPrimary,
                    shape = shape,
                )
            } else {
                Modifier
            },
        )
}

/**
 * Reads system animator duration scale for reduced motion compliance.
 */
@Composable
fun rememberReducedMotion(): Boolean {
    if (LocalInspectionMode.current) return false
    val context = LocalContext.current
    return remember(context) {
        val scale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        )
        scale == 0f
    }
}
