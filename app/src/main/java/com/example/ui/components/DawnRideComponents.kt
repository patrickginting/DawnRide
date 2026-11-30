package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AccentCrimson
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.NestedCardShape
import com.example.ui.theme.PrimaryActionButtonShape
import com.example.ui.theme.PrimaryCardShape
import com.example.ui.theme.StatusBadgeShape
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceGraphite
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun DawnRidePrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    leadingContent: (@Composable RowScope.() -> Unit)? = null,
) {
    Button(
        onClick = onClick,
        enabled = enabled && !isLoading,
        shape = PrimaryActionButtonShape,
        contentPadding = contentPadding,
        colors = ButtonDefaults.buttonColors(
            containerColor = AccentCrimson,
            contentColor = TextPrimary,
            disabledContainerColor = AccentCrimson.copy(alpha = 0.45f),
            disabledContentColor = TextPrimary.copy(alpha = 0.65f),
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .minimumInteractiveComponentSize()
            .ivoryFocusRing(PrimaryActionButtonShape),
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier
                    .padding(end = 8.dp)
                    .size(18.dp),
                color = TextPrimary,
                strokeWidth = 2.dp,
            )
        } else if (leadingContent != null) {
            leadingContent()
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
        )
    }
}

@Composable
fun DawnRideSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = SurfaceElevated,
    borderColor: Color = BorderHairline,
    contentColor: Color = TextPrimary,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    leadingContent: (@Composable RowScope.() -> Unit)? = null,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = PrimaryActionButtonShape,
        contentPadding = contentPadding,
        border = BorderStroke(1.dp, if (enabled) borderColor else borderColor.copy(alpha = 0.5f)),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContentColor = TextSecondary.copy(alpha = 0.6f),
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .minimumInteractiveComponentSize()
            .ivoryFocusRing(PrimaryActionButtonShape),
    ) {
        if (leadingContent != null) {
            leadingContent()
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
        )
    }
}

@Composable
fun DawnRideCard(
    modifier: Modifier = Modifier,
    nested: Boolean = false,
    borderColor: Color = BorderHairline,
    borderWidth: Dp = 1.dp,
    shape: Shape = if (nested) NestedCardShape else PrimaryCardShape,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = if (nested) SurfaceElevated else SurfaceGraphite,
        border = BorderStroke(borderWidth, borderColor),
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

@Composable
fun DawnRideBadge(
    text: String,
    highlighted: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = StatusBadgeShape,
        color = if (highlighted) AccentCrimson else SurfaceElevated,
        border = if (highlighted) null else BorderStroke(1.dp, BorderHairline),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = TextPrimary,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun DawnRideLoadingSkeleton(
    modifier: Modifier = Modifier,
    itemCount: Int = 2,
    itemHeight: Dp = 88.dp,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        repeat(itemCount) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(itemHeight),
                shape = PrimaryCardShape,
                color = SurfaceGraphite,
                border = BorderStroke(1.dp, BorderHairline),
            ) {}
        }
    }
}

@Composable
fun DawnRideEmptyState(
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    actionTestTag: String? = null,
) {
    DawnRideCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(20.dp),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
        )
        if (actionLabel != null && onAction != null) {
            DawnRidePrimaryButton(
                text = actionLabel,
                onClick = onAction,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (actionTestTag != null) Modifier.testTag(actionTestTag) else Modifier),
            )
        }
    }
}

@Composable
fun DawnRideErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    retryLabel: String = stringResource(R.string.action_retry),
    retryTestTag: String = "retry_button",
) {
    DawnRideCard(
        modifier = modifier.fillMaxWidth(),
        borderColor = ErrorCoral,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
        )
        DawnRideSecondaryButton(
            text = retryLabel,
            onClick = onRetry,
            borderColor = ErrorCoral,
            modifier = Modifier.testTag(retryTestTag),
        )
    }
}

@Composable
fun DawnRideMicroEyebrow(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
        color = TextSecondary,
        modifier = modifier,
    )
}
