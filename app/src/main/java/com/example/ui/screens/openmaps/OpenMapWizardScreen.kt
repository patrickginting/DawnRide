package com.example.ui.screens.openmaps

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.DawnRideApplication
import com.example.R
import com.example.ui.components.ivoryFocusRing
import com.example.ui.components.rememberReducedMotion
import com.example.ui.components.sunriseRim
import com.example.ui.theme.withTabularFigures
import java.text.DateFormat
import java.util.Date

@Composable
fun OpenMapWizardScreen(
    onBack: () -> Unit,
    onPublished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val app = context.applicationContext as DawnRideApplication
    val viewModel: OpenMapWizardViewModel = viewModel(
        factory = OpenMapWizardViewModel.Factory(app.container),
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val reducedMotion = rememberReducedMotion()

    BackHandler {
        if (!viewModel.previousStep()) {
            onBack()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(
                    onClick = {
                        if (!viewModel.previousStep()) {
                            onBack()
                        }
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .ivoryFocusRing(MaterialTheme.shapes.small)
                        .testTag("wizard_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Text(
                    text = stringResource(R.string.screen_title_open_map_wizard),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.semantics { heading() },
                )
            }

            // Step indicator for Route -> Hints -> Price (Blueprint Section 6.5 & 8.3)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StepChip(
                    label = stringResource(R.string.wizard_step_route),
                    active = uiState.step == WizardStep.ROUTE,
                    modifier = Modifier.weight(1f),
                )
                StepChip(
                    label = stringResource(R.string.wizard_step_hints),
                    active = uiState.step == WizardStep.HINTS,
                    modifier = Modifier.weight(1f),
                )
                StepChip(
                    label = stringResource(R.string.wizard_step_price),
                    active = uiState.step == WizardStep.PRICE,
                    modifier = Modifier.weight(1f),
                )
            }

            AnimatedContent(
                targetState = uiState.step,
                transitionSpec = {
                    val duration = if (reducedMotion) 0 else 220
                    fadeIn(tween(duration)) togetherWith fadeOut(tween(duration))
                },
                label = "open_map_wizard_step",
            ) { step ->
                when (step) {
                    WizardStep.ROUTE -> RouteStepContent(
                        uiState = uiState,
                        onSelectRide = viewModel::selectRide,
                        onTitleChange = viewModel::onTitleChange,
                        onNext = viewModel::nextStep,
                    )

                    WizardStep.HINTS -> HintsStepContent(
                        uiState = uiState,
                        onSelectPointIndex = viewModel::selectPointIndex,
                        onHintDraftChange = viewModel::onHintDraftChange,
                        onAddHint = viewModel::addHint,
                        onRemoveHint = viewModel::removeHint,
                        onPrevious = { viewModel.previousStep() },
                        onNext = viewModel::nextStep,
                    )

                    WizardStep.PRICE -> PriceStepContent(
                        uiState = uiState,
                        onPriceChange = viewModel::onPriceChange,
                        onPrevious = { viewModel.previousStep() },
                        onPublish = { viewModel.publish(onPublished) },
                    )
                }
            }
        }
    }
}

@Composable
private fun StepChip(
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.semantics { selected = active },
        shape = MaterialTheme.shapes.small,
        color = if (active) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = if (active) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (active) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun RouteStepContent(
    uiState: OpenMapWizardUiState,
    onSelectRide: (Long) -> Unit,
    onTitleChange: (String) -> Unit,
    onNext: () -> Unit,
) {
    val dateFormatter = remember {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (uiState.isLoadingRides) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onSurface,
                        strokeWidth = 2.dp,
                    )
                    Text(
                        text = "Loading recorded rides",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        } else if (uiState.availableRides.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Text(
                    text = stringResource(R.string.wizard_empty_rides),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(20.dp),
                )
            }
        } else {
            OutlinedTextField(
                value = uiState.titleInput,
                onValueChange = onTitleChange,
                label = { Text(text = stringResource(R.string.wizard_title_label)) },
                supportingText = {
                    Text(text = stringResource(R.string.wizard_title_hint))
                },
                isError = uiState.stepValidationError != null && uiState.titleInput.isBlank(),
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.onBackground,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    errorBorderColor = MaterialTheme.colorScheme.error,
                    focusedLabelColor = MaterialTheme.colorScheme.onBackground,
                    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    focusedTextColor = MaterialTheme.colorScheme.onBackground,
                    unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                    cursorColor = MaterialTheme.colorScheme.primary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .ivoryFocusRing(MaterialTheme.shapes.small)
                    .testTag("wizard_title_input"),
            )

            Text(
                text = "Select recorded ride",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )

            uiState.availableRides.forEach { rideWithPoints ->
                val ride = rideWithPoints.ride
                val selected = ride.id == uiState.selectedRideId
                val cardShape = MaterialTheme.shapes.medium
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .ivoryFocusRing(cardShape)
                        .clickable { onSelectRide(ride.id) }
                        .testTag("wizard_ride_option_${ride.id}"),
                    shape = cardShape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        },
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = dateFormatter.format(Date(ride.startedAtMillis)),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${ride.vehicleName} (${rideWithPoints.points.size} points)",
                            style = MaterialTheme.typography.bodyMedium.withTabularFigures(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (uiState.stepValidationError != null) {
                ValidationErrorBanner(message = uiState.stepValidationError)
            }

            Button(
                onClick = onNext,
                shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .height(48.dp)
                    .ivoryFocusRing(MaterialTheme.shapes.small)
                    .testTag("wizard_route_next_button"),
            ) {
                Text(text = stringResource(R.string.wizard_next))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HintsStepContent(
    uiState: OpenMapWizardUiState,
    onSelectPointIndex: (Int) -> Unit,
    onHintDraftChange: (String) -> Unit,
    onAddHint: () -> Unit,
    onRemoveHint: (Long) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    val ridePoints = uiState.selectedRide?.points.orEmpty().sortedBy { it.sequenceIndex }
    val checkpointIndices = remember(ridePoints.size) {
        when {
            ridePoints.isEmpty() -> emptyList()
            ridePoints.size <= 4 -> ridePoints.indices.toList()
            else -> listOf(
                0,
                ridePoints.size / 3,
                (ridePoints.size * 2) / 3,
                ridePoints.lastIndex,
            ).distinct()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (checkpointIndices.isNotEmpty()) {
            Text(
                text = "Route checkpoint for hint",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                checkpointIndices.forEach { idx ->
                    val selected = idx == uiState.selectedPointIndex
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectPointIndex(idx) },
                        label = {
                            Text(
                                text = "Point ${idx + 1}",
                                style = MaterialTheme.typography.labelMedium.withTabularFigures(),
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            labelColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .ivoryFocusRing(MaterialTheme.shapes.small)
                            .testTag("wizard_checkpoint_$idx"),
                    )
                }
            }
        }

        OutlinedTextField(
            value = uiState.hintDraftInput,
            onValueChange = onHintDraftChange,
            label = { Text(text = stringResource(R.string.wizard_hint_label)) },
            supportingText = {
                Text(text = stringResource(R.string.wizard_hint_example))
            },
            isError = uiState.stepValidationError != null && uiState.addedHints.isEmpty(),
            shape = MaterialTheme.shapes.small,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.onBackground,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                errorBorderColor = MaterialTheme.colorScheme.error,
                focusedLabelColor = MaterialTheme.colorScheme.onBackground,
                unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                focusedTextColor = MaterialTheme.colorScheme.onBackground,
                unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                cursorColor = MaterialTheme.colorScheme.primary,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .ivoryFocusRing(MaterialTheme.shapes.small)
                .testTag("wizard_hint_input"),
        )

        OutlinedButton(
            onClick = onAddHint,
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .height(48.dp)
                .ivoryFocusRing(MaterialTheme.shapes.small)
                .testTag("wizard_add_hint_button"),
        ) {
            Text(
                text = stringResource(R.string.wizard_add_hint),
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        uiState.addedHints.forEach { hint ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = hint.checkpointLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = hint.hintText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    IconButton(
                        onClick = { onRemoveHint(hint.localId) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .ivoryFocusRing(MaterialTheme.shapes.small)
                            .testTag("wizard_remove_hint_${hint.localId}"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Remove hint",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (uiState.stepValidationError != null) {
            ValidationErrorBanner(message = uiState.stepValidationError)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedButton(
                onClick = onPrevious,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .height(48.dp)
                    .ivoryFocusRing(MaterialTheme.shapes.small)
                    .testTag("wizard_hints_back_button"),
            ) {
                Text(
                    text = stringResource(R.string.wizard_previous),
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            Button(
                onClick = onNext,
                shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .height(48.dp)
                    .ivoryFocusRing(MaterialTheme.shapes.small)
                    .testTag("wizard_hints_next_button"),
            ) {
                Text(text = stringResource(R.string.wizard_next))
            }
        }
    }
}

@Composable
private fun PriceStepContent(
    uiState: OpenMapWizardUiState,
    onPriceChange: (String) -> Unit,
    onPrevious: () -> Unit,
    onPublish: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = uiState.priceInput,
            onValueChange = onPriceChange,
            label = { Text(text = stringResource(R.string.wizard_price_label)) },
            supportingText = {
                Text(text = stringResource(R.string.wizard_price_hint))
            },
            isError = uiState.stepValidationError != null,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = MaterialTheme.shapes.small,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.onBackground,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                errorBorderColor = MaterialTheme.colorScheme.error,
                focusedLabelColor = MaterialTheme.colorScheme.onBackground,
                unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                focusedTextColor = MaterialTheme.colorScheme.onBackground,
                unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                cursorColor = MaterialTheme.colorScheme.primary,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .ivoryFocusRing(MaterialTheme.shapes.small)
                .testTag("wizard_price_input"),
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(R.string.wizard_tax_preview),
                    style = MaterialTheme.typography.bodyMedium.withTabularFigures(),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Buyers pay your price plus the app tax.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (uiState.stepValidationError != null) {
            ValidationErrorBanner(message = uiState.stepValidationError)
        }
        if (uiState.publishError != null) {
            ValidationErrorBanner(message = uiState.publishError)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedButton(
                onClick = onPrevious,
                enabled = !uiState.isPublishing,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .height(48.dp)
                    .ivoryFocusRing(MaterialTheme.shapes.small)
                    .testTag("wizard_price_back_button"),
            ) {
                Text(
                    text = stringResource(R.string.wizard_previous),
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            // Single rimmed primary publish button on S5 (Blueprint Section 8.3 & D-09)
            val shape = MaterialTheme.shapes.small
            Button(
                onClick = onPublish,
                enabled = !uiState.isPublishing,
                shape = shape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .weight(1.4f)
                    .minimumInteractiveComponentSize()
                    .height(48.dp)
                    .sunriseRim(shape)
                    .ivoryFocusRing(shape)
                    .testTag("wizard_publish_button"),
            ) {
                if (uiState.isPublishing) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                }
                Text(
                    text = stringResource(R.string.action_publish_open_map),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun ValidationErrorBanner(message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(12.dp),
        )
    }
}
