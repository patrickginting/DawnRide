package com.example.ui.screens.map

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.material3.rememberStandardBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.DawnRideApplication
import com.example.R
import com.example.data.local.entity.PlanTier
import com.example.location.RideTrackingService
import com.example.location.TrackingStatus
import com.example.ui.components.DawnRideMapView
import com.example.ui.components.ivoryFocusRing
import com.example.ui.components.rememberReducedMotion
import com.example.ui.components.sunriseRim
import com.example.ui.theme.MapColors
import com.example.ui.theme.StatusBadgeShape
import com.example.ui.theme.withTabularFigures
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MapScreen(
    focusedRideId: Long?,
    onOpenOfflineMaps: () -> Unit,
    onClearFocusedRide: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val app = context.applicationContext as DawnRideApplication
    val viewModel: MapViewModel = viewModel(
        factory = MapViewModel.Factory(
            appContext = context.applicationContext,
            container = app.container,
            initialRideId = focusedRideId,
        ),
    )

    LaunchedEffect(focusedRideId) {
        viewModel.setFocusedRideId(focusedRideId)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var centerRequestKey by remember { mutableIntStateOf(0) }
    val coroutineScope = rememberCoroutineScope()

    val sheetState = rememberStandardBottomSheetState(
        initialValue = SheetValue.PartiallyExpanded,
        skipHiddenState = true,
    )
    val scaffoldState = rememberBottomSheetScaffoldState(bottomSheetState = sheetState)

    BackHandler(
        enabled = sheetState.currentValue == SheetValue.Expanded || uiState.focusedRide != null,
    ) {
        if (sheetState.currentValue == SheetValue.Expanded) {
            coroutineScope.launch { sheetState.partialExpand() }
        } else if (uiState.focusedRide != null) {
            viewModel.setFocusedRideId(null)
            onClearFocusedRide()
        }
    }

    val startTrackingService: () -> Unit = {
        val activeVehicle = uiState.activeVehicle
        val intent = RideTrackingService.createStartIntent(
            context = context,
            vehicleId = activeVehicle?.id ?: 0L,
            vehicleName = activeVehicle?.name ?: "Motorcycle",
            vehicleColorIndex = activeVehicle?.colorIndex ?: 0,
            planTier = uiState.planTier,
        )
        ContextCompat.startForegroundService(context, intent)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val fineGranted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarseGranted = grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (fineGranted || coarseGranted) {
            viewModel.setPermissionDenied(false)
            viewModel.clearTrackingError()
            startTrackingService()
        } else {
            viewModel.setPermissionDenied(true)
        }
    }

    val requestStartTracking: () -> Unit = {
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

        if (hasFine || hasCoarse) {
            viewModel.setPermissionDenied(false)
            viewModel.clearTrackingError()
            startTrackingService()
        } else {
            val permissions = buildList {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
                add(Manifest.permission.ACCESS_COARSE_LOCATION)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
            }.toTypedArray()
            permissionLauncher.launch(permissions)
        }
    }

    val stopTrackingService: () -> Unit = {
        context.startService(RideTrackingService.createStopIntent(context))
    }

    BottomSheetScaffold(
        modifier = modifier.fillMaxSize(),
        scaffoldState = scaffoldState,
        sheetPeekHeight = 200.dp,
        sheetShape = MaterialTheme.shapes.extraLarge,
        sheetContainerColor = MaterialTheme.colorScheme.surfaceContainer,
        sheetContentColor = MaterialTheme.colorScheme.onSurface,
        sheetShadowElevation = 6.dp,
        containerColor = MaterialTheme.colorScheme.background,
        sheetContent = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .align(Alignment.CenterHorizontally)
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 20.dp)
                    .animateContentSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.screen_title_map),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.semantics { heading() },
                        )
                        val vehicleLabel = uiState.activeVehicle?.name?.let { name ->
                            stringResource(R.string.map_active_vehicle_prefix, name)
                        } ?: stringResource(R.string.map_no_vehicle_set)
                        Text(
                            text = vehicleLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    if (uiState.isTracking) {
                        TrackingBadge(
                            isAcquiring = uiState.isAcquiringPosition,
                            pointCount = uiState.livePoints.size,
                        )
                    }
                }

                // Multi-view status content inside the sheet (Section 8.3 & 10.2)
                AnimatedContent(
                    targetState = Triple(
                        uiState.liveState.status,
                        uiState.hasAnyRides,
                        uiState.permissionDenied,
                    ),
                    label = "map_sheet_status",
                ) { (status, hasRides, permDenied) ->
                    when {
                        permDenied -> {
                            SheetErrorNotice(
                                message = stringResource(R.string.map_permission_denied),
                                actionLabel = stringResource(R.string.map_grant_permission),
                                onAction = requestStartTracking,
                            )
                        }

                        status is TrackingStatus.Error -> {
                            SheetErrorNotice(
                                message = status.message,
                                actionLabel = stringResource(R.string.action_retry),
                                onAction = requestStartTracking,
                            )
                        }

                        status is TrackingStatus.AcquiringPosition -> {
                            Text(
                                text = stringResource(R.string.map_finding_position),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }

                        status is TrackingStatus.Recording -> {
                            val newRoadMsg = if (uiState.liveState.hasDetectedNewRoad) {
                                "New road highlighted in crimson."
                            } else {
                                "Tracking on explored roads."
                            }
                            Text(
                                text = newRoadMsg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }

                        !hasRides -> {
                            Text(
                                text = stringResource(R.string.empty_map_rides),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        else -> {
                            Spacer(modifier = Modifier.height(0.dp))
                        }
                    }
                }

                // Single primary rimmed button on S1 (Blueprint Section 8.3 & D-09)
                val primaryShape = MaterialTheme.shapes.small
                Button(
                    onClick = {
                        if (uiState.isTracking) {
                            stopTrackingService()
                        } else {
                            requestStartTracking()
                        }
                    },
                    shape = primaryShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .height(48.dp)
                        .sunriseRim(primaryShape)
                        .ivoryFocusRing(primaryShape)
                        .testTag("map_primary_tracking_button"),
                ) {
                    if (uiState.isAcquiringPosition) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                        )
                    }
                    Text(
                        text = if (uiState.isTracking) {
                            stringResource(R.string.action_stop_and_save_ride)
                        } else {
                            stringResource(R.string.action_start_tracking)
                        },
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Route color legend naming colors in words (Blueprint Section 6.1 & 7.6)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LegendItem(
                        label = stringResource(R.string.map_legend_new_road),
                        color = MapColors.NewRoad,
                    )
                    if (uiState.planTier == PlanTier.PRO && uiState.vehicles.isNotEmpty()) {
                        uiState.vehicles.forEach { vehicle ->
                            val swatch = MapColors.Vehicles[
                                vehicle.colorIndex.coerceAtLeast(0) % MapColors.Vehicles.size,
                            ]
                            LegendItem(label = vehicle.name, color = swatch)
                        }
                    } else {
                        LegendItem(
                            label = stringResource(R.string.map_legend_explored),
                            color = MapColors.Explored,
                        )
                    }
                }

                OutlinedButton(
                    onClick = onOpenOfflineMaps,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .height(48.dp)
                        .ivoryFocusRing(MaterialTheme.shapes.small)
                        .testTag("map_offline_maps_button"),
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Text(
                        text = stringResource(R.string.action_offline_maps),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            DawnRideMapView(
                historicalRides = uiState.historicalRides,
                livePoints = uiState.livePoints,
                planTier = uiState.planTier,
                isOffline = uiState.isOffline,
                hasOfflineMap = uiState.hasDownloadedOfflineRegion,
                focusedRide = uiState.focusedRide,
                centerRequestKey = centerRequestKey,
                onMapLoadFailed = viewModel::onMapTileLoadFailed,
                onMapLoaded = viewModel::onMapTileLoaded,
                modifier = Modifier.fillMaxSize(),
            )

            // Top overlay banners on solid Midnight Lapis for WCAG AA contrast (Section 7.4)
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if ((uiState.isOffline && !uiState.hasDownloadedOfflineRegion) || uiState.mapTileLoadFailed) {
                    val offlineMsg = if (uiState.planTier == PlanTier.PRO) {
                        stringResource(R.string.map_unavailable_offline_pro)
                    } else {
                        stringResource(R.string.map_unavailable_offline_free)
                    }
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = offlineMsg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedButton(
                                onClick = onOpenOfflineMaps,
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .ivoryFocusRing(MaterialTheme.shapes.small)
                                    .testTag("map_offline_banner_button"),
                            ) {
                                Text(
                                    text = stringResource(R.string.action_offline_maps),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }

                if (uiState.focusedRide != null) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.map_viewing_ride_banner),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            IconButton(
                                onClick = {
                                    viewModel.setFocusedRideId(null)
                                    onClearFocusedRide()
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .ivoryFocusRing(MaterialTheme.shapes.small)
                                    .testTag("map_clear_focused_ride_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = stringResource(R.string.map_back_to_live),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }

            // Center camera control on Midnight Lapis
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                IconButton(
                    onClick = { centerRequestKey += 1 },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .ivoryFocusRing(CircleShape)
                        .testTag("map_center_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MyLocation,
                        contentDescription = stringResource(R.string.map_center_on_rider),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun TrackingBadge(
    isAcquiring: Boolean,
    pointCount: Int,
) {
    val reducedMotion = rememberReducedMotion()
    val dotAlpha = if (reducedMotion) {
        1f
    } else {
        val transition = rememberInfiniteTransition(label = "tracking_pulse")
        val animated by transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.35f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "dot_alpha",
        )
        animated
    }

    Surface(
        shape = StatusBadgeShape,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .sunriseRim(StatusBadgeShape)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .testTag("map_tracking_badge"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .alpha(dotAlpha)
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
            )
            val label = if (isAcquiring) {
                stringResource(R.string.map_finding_position)
            } else {
                "${stringResource(R.string.map_recording_active)} ($pointCount)"
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.withTabularFigures(),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun LegendItem(
    label: String,
    color: Color,
) {
    Surface(
        shape = StatusBadgeShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(color, CircleShape),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun SheetErrorNotice(
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = onAction,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .ivoryFocusRing(MaterialTheme.shapes.small)
                    .testTag("map_error_action_button"),
            ) {
                Text(
                    text = actionLabel,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
