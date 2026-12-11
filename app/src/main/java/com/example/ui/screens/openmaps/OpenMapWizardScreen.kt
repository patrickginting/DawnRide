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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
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
import com.example.ui.components.DawnRideCard
import com.example.ui.components.DawnRideEmptyState
import com.example.ui.components.DawnRideLoadingSkeleton
import com.example.ui.components.DawnRidePrimaryButton
import com.example.ui.components.DawnRideSecondaryButton
import com.example.ui.components.ivoryFocusRing
import com.example.ui.components.rememberReducedMotion
import com.example.ui.theme.AccentCrimson
import com.example.ui.theme.BackgroundObsidian
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.NestedCardShape
import com.example.ui.theme.PrimaryActionButtonShape
import com.example.ui.theme.SurfaceGraphite
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.withTabularFigures
import java.text.DateFormat
import java.util.Date

@Composable
fun OpenMapWizardScreen(
    onBack: () -> Unit,
    onPublished: () -> Unit,
    modifier: Modifier = Modifier,
    preselectedRideId: Long? = null,
) {
    val context = LocalContext.current
    val app = context.applicationContext as DawnRideApplication
    val viewModel: OpenMapWizardViewModel = viewModel(
        key = "open_map_wizard_${preselectedRideId ?: "none"}",
        factory = OpenMapWizardViewModel.Factory(app.container, preselectedRideId),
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
            .background(BackgroundObsidian)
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
                        .ivoryFocusRing(PrimaryActionButtonShape)
                        .testTag("wizard_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                        tint = TextPrimary,
                    )
                }
                Text(
                    text = stringResource(R.string.screen_title_open_map_wizard),
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary,
                    modifier = Modifier.semantics { heading() },
                )
            }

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
        shape = PrimaryActionButtonShape,
        color = if (active) AccentCrimson else SurfaceGraphite,
        border = if (active) null else BorderStroke(1.dp, BorderHairline),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (active) TextPrimary else TextSecondary,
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
            DawnRideLoadingSkeleton(itemCount = 2)
        } else if (uiState.availableRides.isEmpty()) {
            DawnRideEmptyState(message = stringResource(R.string.wizard_empty_rides))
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
                shape = PrimaryActionButtonShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = TextPrimary,
                    unfocusedBorderColor = BorderHairline,
                    errorBorderColor = ErrorCoral,
                    focusedLabelColor = TextPrimary,
                    unfocusedLabelColor = TextSecondary,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    cursorColor = AccentCrimson,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .ivoryFocusRing(PrimaryActionButtonShape)
                    .testTag("wizard_title_input"),
            )

            Text(
                text = "Select recorded ride",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
            )

            uiState.availableRides.forEach { rideWithPoints ->
                val ride = rideWithPoints.ride
                val selected = ride.id == uiState.selectedRideId
                DawnRideCard(
                    nested = true,
                    borderColor = if (selected) AccentCrimson else BorderHairline,
                    borderWidth = if (selected) 1.5.dp else 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(NestedCardShape)
                        .clickable { onSelectRide(ride.id) }
                        .testTag("wizard_ride_option_${ride.id}"),
                ) {
                    Text(
                        text = dateFormatter.format(Date(ride.startedAtMillis)),
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                    )
                    Text(
                        text = "${ride.vehicleName} (${rideWithPoints.points.size} points)",
                        style = MaterialTheme.typography.bodyMedium.withTabularFigures(),
                        color = TextSecondary,
                    )
                }
            }

            if (uiState.stepValidationError != null) {
                ValidationErrorBanner(message = uiState.stepValidationError)
            }

            DawnRidePrimaryButton(
                text = stringResource(R.string.wizard_next),
                onClick = onNext,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wizard_route_next_button"),
            )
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
                color = TextPrimary,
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
                            selectedContainerColor = AccentCrimson,
                            selectedLabelColor = TextPrimary,
                            containerColor = SurfaceGraphite,
                            labelColor = TextSecondary,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = BorderHairline,
                            selectedBorderColor = AccentCrimson,
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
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
            shape = PrimaryActionButtonShape,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = TextPrimary,
                unfocusedBorderColor = BorderHairline,
                errorBorderColor = ErrorCoral,
                focusedLabelColor = TextPrimary,
                unfocusedLabelColor = TextSecondary,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
                cursorColor = AccentCrimson,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .ivoryFocusRing(PrimaryActionButtonShape)
                .testTag("wizard_hint_input"),
        )

        DawnRideSecondaryButton(
            text = stringResource(R.string.wizard_add_hint),
            onClick = onAddHint,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("wizard_add_hint_button"),
        )

        uiState.addedHints.forEach { hint ->
            DawnRideCard(nested = true, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                            color = TextSecondary,
                        )
                        Text(
                            text = hint.hintText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                        )
                    }
                    IconButton(
                        onClick = { onRemoveHint(hint.localId) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .ivoryFocusRing(PrimaryActionButtonShape)
                            .testTag("wizard_remove_hint_${hint.localId}"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Remove hint",
                            tint = TextSecondary,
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
            DawnRideSecondaryButton(
                text = stringResource(R.string.wizard_previous),
                onClick = onPrevious,
                modifier = Modifier
                    .weight(1f)
                    .testTag("wizard_hints_back_button"),
            )
            DawnRidePrimaryButton(
                text = stringResource(R.string.wizard_next),
                onClick = onNext,
                modifier = Modifier
                    .weight(1f)
                    .testTag("wizard_hints_next_button"),
            )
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
            shape = PrimaryActionButtonShape,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = TextPrimary,
                unfocusedBorderColor = BorderHairline,
                errorBorderColor = ErrorCoral,
                focusedLabelColor = TextPrimary,
                unfocusedLabelColor = TextSecondary,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
                cursorColor = AccentCrimson,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .ivoryFocusRing(PrimaryActionButtonShape)
                .testTag("wizard_price_input"),
        )

        DawnRideCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.wizard_tax_preview),
                style = MaterialTheme.typography.bodyMedium.withTabularFigures(),
                color = TextPrimary,
            )
            Text(
                text = "Buyers pay your price plus the app tax.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )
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
            DawnRideSecondaryButton(
                text = stringResource(R.string.wizard_previous),
                onClick = onPrevious,
                enabled = !uiState.isPublishing,
                modifier = Modifier
                    .weight(1f)
                    .testTag("wizard_price_back_button"),
            )
            DawnRidePrimaryButton(
                text = stringResource(R.string.action_publish_open_map),
                onClick = onPublish,
                isLoading = uiState.isPublishing,
                modifier = Modifier
                    .weight(1.4f)
                    .testTag("wizard_publish_button"),
            )
        }
    }
}

@Composable
private fun ValidationErrorBanner(message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = NestedCardShape,
        color = BackgroundObsidian,
        border = BorderStroke(1.dp, ErrorCoral),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = ErrorCoral,
            modifier = Modifier.padding(12.dp),
        )
    }
}
