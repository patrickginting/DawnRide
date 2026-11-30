package com.example.ui.screens.garage

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.TwoWheeler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.DawnRideApplication
import com.example.R
import com.example.ui.components.DawnRideBadge
import com.example.ui.components.DawnRideCard
import com.example.ui.components.DawnRideEmptyState
import com.example.ui.components.DawnRideErrorState
import com.example.ui.components.DawnRideLoadingSkeleton
import com.example.ui.components.DawnRidePrimaryButton
import com.example.ui.components.DawnRideSecondaryButton
import com.example.ui.components.ivoryFocusRing
import com.example.ui.theme.AccentCrimson
import com.example.ui.theme.BackgroundObsidian
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.MapColors
import com.example.ui.theme.NestedCardShape
import com.example.ui.theme.PrimaryActionButtonShape
import com.example.ui.theme.PrimaryCardShape
import com.example.ui.theme.SurfaceGraphite
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun GarageScreen(
    onUpgradeToPro: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val app = context.applicationContext as DawnRideApplication
    val viewModel: GarageViewModel = viewModel(
        factory = GarageViewModel.Factory(app.container),
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val existingItems = (uiState.contentState as? GarageContentState.Ready)?.items.orEmpty()
    val canEnterNewVehicle = uiState.entitlement.isProActive || existingItems.isEmpty()

    if (uiState.showProUpgradePrompt) {
        AlertDialog(
            onDismissRequest = viewModel::dismissProPrompt,
            shape = PrimaryCardShape,
            containerColor = SurfaceGraphite,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = {
                Text(
                    text = stringResource(R.string.garage_pro_dialog_title),
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.garage_pro_dialog_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                DawnRidePrimaryButton(
                    text = stringResource(R.string.action_upgrade_to_pro),
                    onClick = {
                        viewModel.dismissProPrompt()
                        onUpgradeToPro()
                    },
                    modifier = Modifier.testTag("garage_pro_dialog_upgrade_button"),
                )
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::dismissProPrompt,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("garage_pro_dialog_dismiss_button"),
                ) {
                    Text(
                        text = stringResource(R.string.garage_pro_dialog_dismiss),
                        color = TextPrimary,
                    )
                }
            },
        )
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
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.TwoWheeler,
                    contentDescription = null,
                    tint = AccentCrimson,
                    modifier = Modifier.size(24.dp),
                )
                Text(
                    text = stringResource(R.string.screen_title_garage),
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary,
                    modifier = Modifier.semantics { heading() },
                )
            }

            DawnRideCard(
                nested = true,
                contentPadding = PaddingValues(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = if (uiState.entitlement.isProActive) {
                        stringResource(R.string.garage_pro_multi_note)
                    } else {
                        stringResource(R.string.garage_free_limit_note)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            }

            if (canEnterNewVehicle) {
                OutlinedTextField(
                    value = uiState.vehicleNameInput,
                    onValueChange = viewModel::onVehicleNameChange,
                    label = { Text(text = stringResource(R.string.garage_vehicle_name_label)) },
                    supportingText = {
                        val supportText = uiState.inputError
                            ?: stringResource(R.string.garage_vehicle_name_hint)
                        Text(
                            text = supportText,
                            color = if (uiState.inputError != null) ErrorCoral else TextSecondary,
                        )
                    },
                    isError = uiState.inputError != null,
                    singleLine = true,
                    shape = PrimaryActionButtonShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TextPrimary,
                        unfocusedBorderColor = BorderHairline,
                        errorBorderColor = ErrorCoral,
                        focusedLabelColor = TextPrimary,
                        unfocusedLabelColor = TextSecondary,
                        errorLabelColor = ErrorCoral,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        cursorColor = AccentCrimson,
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = { viewModel.onAddVehicleClicked() },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .ivoryFocusRing(PrimaryActionButtonShape)
                        .testTag("garage_vehicle_name_input"),
                )
            }

            DawnRidePrimaryButton(
                text = stringResource(R.string.action_add_vehicle),
                onClick = viewModel::onAddVehicleClicked,
                isLoading = uiState.isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("garage_add_vehicle_button"),
            )

            if (uiState.saveError != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = NestedCardShape,
                    color = BackgroundObsidian,
                    border = BorderStroke(1.dp, ErrorCoral),
                ) {
                    Text(
                        text = uiState.saveError.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = ErrorCoral,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            when (val content = uiState.contentState) {
                is GarageContentState.Loading -> DawnRideLoadingSkeleton(itemCount = 2)

                is GarageContentState.Empty -> DawnRideEmptyState(
                    message = stringResource(R.string.empty_garage),
                )

                is GarageContentState.Error -> DawnRideErrorState(
                    message = content.message,
                    onRetry = viewModel::retryLoad,
                    retryTestTag = "garage_retry_load_button",
                )

                is GarageContentState.Ready -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 104.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(
                            items = content.items,
                            key = { it.vehicle.id },
                        ) { item ->
                            VehicleCard(
                                item = item,
                                onSetActive = { viewModel.setActiveVehicle(item.vehicle.id) },
                                onDelete = { viewModel.deleteVehicle(item.vehicle) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VehicleCard(
    item: GarageVehicleItem,
    onSetActive: () -> Unit,
    onDelete: () -> Unit,
) {
    val vehicle = item.vehicle
    val colorIndex = vehicle.colorIndex.coerceAtLeast(0) % MapColors.Vehicles.size
    val routeColor = MapColors.Vehicles[colorIndex]
    val routeColorName = "${MapColors.vehicleColorName(colorIndex)} route"

    DawnRideCard(
        borderColor = if (vehicle.isActive) AccentCrimson else BorderHairline,
        borderWidth = if (vehicle.isActive) 1.5.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("garage_vehicle_card_${vehicle.id}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = vehicle.name,
                        style = if (vehicle.isActive) {
                            MaterialTheme.typography.titleMedium
                        } else {
                            MaterialTheme.typography.bodyLarge
                        },
                        color = TextPrimary,
                    )
                    if (item.isReadOnly) {
                        DawnRideBadge(
                            text = stringResource(R.string.badge_read_only),
                            highlighted = false,
                            modifier = Modifier.testTag("garage_vehicle_readonly_${vehicle.id}"),
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(routeColor, CircleShape),
                    )
                    Text(
                        text = routeColorName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .ivoryFocusRing(PrimaryActionButtonShape)
                    .testTag("garage_delete_vehicle_${vehicle.id}"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(R.string.garage_delete_vehicle),
                    tint = TextSecondary,
                )
            }
        }

        if (vehicle.isActive) {
            DawnRideBadge(
                text = stringResource(R.string.garage_active_badge),
                highlighted = true,
            )
        } else {
            DawnRideSecondaryButton(
                text = stringResource(R.string.garage_set_active),
                enabled = !item.isReadOnly,
                onClick = onSetActive,
                modifier = Modifier.testTag("garage_activate_vehicle_${vehicle.id}"),
            )
        }
    }
}
