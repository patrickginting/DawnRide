package com.example.ui.screens.rides

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.DawnRideApplication
import com.example.R
import com.example.data.local.entity.BackupStatus
import com.example.data.local.entity.PlanTier
import com.example.data.local.entity.RideEntity
import com.example.domain.PlanEntitlementResolver
import com.example.location.RideTrackingService
import com.example.location.TrackingStatus
import com.example.ui.components.DawnRideBadge
import com.example.ui.components.DawnRideCard
import com.example.ui.components.DawnRideEmptyState
import com.example.ui.components.DawnRideErrorState
import com.example.ui.components.DawnRideLoadingSkeleton
import com.example.ui.components.DawnRideMapView
import com.example.ui.components.DawnRidePrimaryButton
import com.example.ui.components.DawnRideSecondaryButton
import com.example.ui.components.RideShareCardSheet
import com.example.ui.components.ivoryFocusRing
import com.example.ui.navigation.RidesNavRequest
import com.example.ui.navigation.RidesTab
import com.example.ui.theme.AccentCrimson
import com.example.ui.theme.BackgroundObsidian
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.BottomSheetTopShape
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.MapColors
import com.example.ui.theme.NestedCardShape
import com.example.ui.theme.PrimaryActionButtonShape
import com.example.ui.theme.PrimaryCardShape
import com.example.ui.theme.StatusBadgeShape
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceGraphite
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.withTabularFigures
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RidesScreen(
    initialTab: RidesTab,
    focusedRideId: Long?,
    onOpenSidebar: () -> Unit,
    onOpenOfflineMaps: () -> Unit,
    onStartOpenMapWizard: () -> Unit,
    onOpenPurchasedMap: (Long) -> Unit,
    onUpgradeToPro: () -> Unit,
    modifier: Modifier = Modifier,
    onPublishRideToOpenMaps: (Long) -> Unit = {},
    pendingNavRequest: RidesNavRequest? = null,
    onConsumeNavRequest: () -> Unit = {},
) {
    val context = LocalContext.current
    val app = context.applicationContext as DawnRideApplication
    val viewModel: RidesViewModel = viewModel(
        factory = RidesViewModel.Factory(
            appContext = context.applicationContext,
            container = app.container,
            initialTab = initialTab,
            initialRideId = focusedRideId,
        ),
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var centerRequestKey by remember { mutableIntStateOf(0) }
    val coroutineScope = rememberCoroutineScope()

    val sheetState = rememberStandardBottomSheetState(
        initialValue = SheetValue.PartiallyExpanded,
        skipHiddenState = true,
    )
    val scaffoldState = rememberBottomSheetScaffoldState(bottomSheetState = sheetState)

    LaunchedEffect(pendingNavRequest?.requestId) {
        val request = pendingNavRequest ?: return@LaunchedEffect
        viewModel.selectTab(request.tab)
        viewModel.setFocusedRideId(request.focusRideId)
        if (request.tab == RidesTab.LIVE_TRACK || request.focusRideId != null) {
            sheetState.partialExpand()
        } else {
            sheetState.expand()
        }
        onConsumeNavRequest()
    }

    BackHandler(
        enabled = sheetState.currentValue == SheetValue.Expanded || uiState.focusedRide != null,
    ) {
        if (sheetState.currentValue == SheetValue.Expanded) {
            coroutineScope.launch { sheetState.partialExpand() }
        } else if (uiState.focusedRide != null) {
            viewModel.setFocusedRideId(null)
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

    // Purchase Confirmation Dialog for Open Maps
    val pendingPurchase = uiState.pendingPurchase
    if (pendingPurchase != null) {
        val openMap = pendingPurchase.promotedMap.row.openMap
        val taxText = if (openMap.appTaxAmount == 0L) {
            stringResource(R.string.plan_tax_placeholder)
        } else {
            openMap.appTaxAmount.toString()
        }
        AlertDialog(
            onDismissRequest = viewModel::dismissPurchaseDialog,
            shape = PrimaryCardShape,
            containerColor = SurfaceGraphite,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = {
                Text(
                    text = stringResource(R.string.open_maps_confirm_title),
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = openMap.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    PriceBreakdownRow(
                        label = stringResource(R.string.open_maps_price_label),
                        value = openMap.openerPriceAmount.toString(),
                    )
                    PriceBreakdownRow(
                        label = stringResource(R.string.open_maps_tax_label),
                        value = taxText,
                    )
                    HorizontalDivider(color = BorderHairline)
                    PriceBreakdownRow(
                        label = stringResource(R.string.open_maps_total_label),
                        value = pendingPurchase.totalBuyerPays.toString(),
                        emphasize = true,
                    )
                    Text(
                        text = stringResource(R.string.open_maps_tax_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                    )
                    if (uiState.paymentError != null) {
                        Text(
                            text = uiState.paymentError.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = ErrorCoral,
                        )
                    }
                }
            },
            confirmButton = {
                DawnRidePrimaryButton(
                    text = stringResource(R.string.open_maps_confirm_pay),
                    onClick = { viewModel.confirmPurchase(onPurchased = onOpenPurchasedMap) },
                    isLoading = uiState.isProcessingPayment,
                    modifier = Modifier.testTag("open_maps_confirm_purchase_button"),
                )
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::dismissPurchaseDialog,
                    enabled = !uiState.isProcessingPayment,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("open_maps_cancel_purchase_button"),
                ) {
                    Text(
                        text = stringResource(R.string.open_maps_cancel),
                        color = TextPrimary,
                    )
                }
            },
        )
    }

    // Non-coercive 20-Ride Quota Bottom Sheet
    if (uiState.pendingQuotaState.showLimitSheet) {
        val modalSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = viewModel::dismissLimitSheetLater,
            sheetState = modalSheetState,
            shape = BottomSheetTopShape,
            containerColor = SurfaceGraphite,
            contentColor = TextPrimary,
            modifier = Modifier.testTag("quota_limit_bottom_sheet"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.quota_sheet_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = stringResource(R.string.quota_sheet_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Kuota Rute Free",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                    )
                    Text(
                        text = "${uiState.pendingQuotaState.savedCountAtBlock} / ${uiState.pendingQuotaState.maxAllowed}",
                        style = MaterialTheme.typography.labelLarge.withTabularFigures(),
                        color = AccentCrimson,
                    )
                }
                LinearProgressIndicator(
                    progress = { 1f },
                    color = AccentCrimson,
                    trackColor = SurfaceElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(StatusBadgeShape),
                )
                DawnRidePrimaryButton(
                    text = stringResource(R.string.quota_action_delete_old),
                    onClick = {
                        viewModel.enterDeleteOldRidesMode()
                        coroutineScope.launch { sheetState.expand() }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quota_delete_old_button"),
                )
                DawnRideSecondaryButton(
                    text = stringResource(R.string.quota_action_view_pro),
                    onClick = {
                        viewModel.dismissLimitSheetLater()
                        onUpgradeToPro()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quota_view_pro_button"),
                )
                TextButton(
                    onClick = viewModel::dismissLimitSheetLater,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("quota_later_button"),
                ) {
                    Text(
                        text = stringResource(R.string.quota_action_later),
                        color = TextSecondary,
                    )
                }
            }
        }
    }

    uiState.activeShareCard?.let { shareData ->
        RideShareCardSheet(
            data = shareData,
            onDismiss = viewModel::dismissShareCard,
            onPublishToOpenMaps = { rideId ->
                viewModel.dismissShareCard()
                onPublishRideToOpenMaps(rideId)
            },
        )
    }

    BottomSheetScaffold(
        modifier = modifier.fillMaxSize(),
        scaffoldState = scaffoldState,
        sheetPeekHeight = 330.dp,
        sheetShape = BottomSheetTopShape,
        sheetContainerColor = SurfaceGraphite,
        sheetContentColor = TextPrimary,
        sheetShadowElevation = 6.dp,
        containerColor = BackgroundObsidian,
        sheetContent = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .align(Alignment.CenterHorizontally)
                    .padding(horizontal = 16.dp)
                    .navigationBarsPadding()
                    .padding(bottom = 96.dp)
                    .animateContentSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 3-Pill Segmented Selector inside Bottom Sheet
                val tabs = listOf(
                    RidesTab.LIVE_TRACK to stringResource(R.string.rides_tab_live),
                    RidesTab.MY_RIDES to stringResource(R.string.rides_tab_my_rides),
                    RidesTab.OPEN_MAPS to stringResource(R.string.rides_tab_open_maps),
                )
                Surface(
                    shape = NestedCardShape,
                    color = SurfaceElevated,
                    border = BorderStroke(1.dp, BorderHairline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        tabs.forEach { (tab, title) ->
                            val selected = uiState.selectedTab == tab
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(PrimaryActionButtonShape)
                                    .background(if (selected) AccentCrimson else SurfaceElevated)
                                    .clickable { viewModel.selectTab(tab) }
                                    .ivoryFocusRing(PrimaryActionButtonShape)
                                    .padding(horizontal = 6.dp)
                                    .testTag("rides_tab_${tab.name}"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    ),
                                    color = if (selected) TextPrimary else TextSecondary,
                                    maxLines = 1,
                                    textAlign = TextAlign.Center,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                when (uiState.selectedTab) {
                    RidesTab.LIVE_TRACK -> LiveTrackTabContent(
                        uiState = uiState,
                        onSelectVehicle = viewModel::selectActiveVehicle,
                        onStartTracking = requestStartTracking,
                        onStopTracking = stopTrackingService,
                        onReopenQuotaSheet = viewModel::reopenLimitSheet,
                    )

                    RidesTab.MY_RIDES -> MyRidesTabContent(
                        uiState = uiState,
                        onOpenRideOnMap = { rideId ->
                            viewModel.setFocusedRideId(rideId)
                            coroutineScope.launch { sheetState.partialExpand() }
                        },
                        onShareRide = viewModel::openShareCardForRide,
                        onUpgradeToPro = onUpgradeToPro,
                        onRetryLoad = viewModel::retryLoad,
                        onRetryBackup = viewModel::retryBackup,
                        onToggleDeleteMode = viewModel::toggleDeleteSelectionMode,
                        onToggleRideSelection = viewModel::toggleRideDeletionSelection,
                        onDeleteSelected = viewModel::deleteSelectedRides,
                        onReopenQuotaSheet = viewModel::reopenLimitSheet,
                        onDismissAutoSavedNotice = viewModel::dismissAutoSavedPendingNotice,
                    )

                    RidesTab.OPEN_MAPS -> OpenMapsTabContent(
                        uiState = uiState,
                        onStartOpenMapWizard = onStartOpenMapWizard,
                        onBuyClick = viewModel::requestPurchase,
                        onViewPurchasedClick = onOpenPurchasedMap,
                        onRetryLoad = viewModel::retryLoad,
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier.fillMaxSize(),
        ) {
            DawnRideMapView(
                historicalRides = uiState.historicalRidesWithPoints,
                livePoints = uiState.livePoints,
                planTier = uiState.planTier,
                isOffline = uiState.isOffline,
                hasOfflineMap = uiState.hasDownloadedOfflineRegion,
                focusedRide = uiState.focusedRide,
                centerRequestKey = centerRequestKey,
                interactive = true,
                onMapLoadFailed = viewModel::onMapTileLoadFailed,
                onMapLoaded = viewModel::onMapTileLoaded,
                modifier = Modifier.fillMaxSize(),
            )

            // Top Map Overlays: Sidebar button + Offline Maps chip + Warning/Focus banners
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = PrimaryActionButtonShape,
                        color = SurfaceGraphite,
                        border = BorderStroke(1.dp, BorderHairline),
                    ) {
                        IconButton(
                            onClick = onOpenSidebar,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .ivoryFocusRing(PrimaryActionButtonShape)
                                .testTag("rides_sidebar_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Menu,
                                contentDescription = stringResource(R.string.sidebar_open),
                                tint = TextPrimary,
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .clip(StatusBadgeShape)
                            .clickable(onClick = onOpenOfflineMaps)
                            .minimumInteractiveComponentSize()
                            .ivoryFocusRing(StatusBadgeShape)
                            .testTag("rides_offline_maps_chip"),
                        shape = StatusBadgeShape,
                        color = SurfaceGraphite,
                        border = BorderStroke(1.dp, BorderHairline),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CloudDownload,
                                contentDescription = null,
                                tint = AccentCrimson,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = stringResource(R.string.action_offline_maps),
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary,
                            )
                        }
                    }
                }

                if ((uiState.isOffline && !uiState.hasDownloadedOfflineRegion) || uiState.mapTileLoadFailed) {
                    val offlineMsg = if (uiState.planTier == PlanTier.PRO) {
                        stringResource(R.string.map_unavailable_offline_pro)
                    } else {
                        stringResource(R.string.map_unavailable_offline_free)
                    }
                    Surface(
                        shape = NestedCardShape,
                        color = SurfaceGraphite,
                        border = BorderStroke(1.dp, ErrorCoral),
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
                                color = ErrorCoral,
                                modifier = Modifier.weight(1f),
                            )
                            DawnRideSecondaryButton(
                                text = stringResource(R.string.action_offline_maps),
                                onClick = onOpenOfflineMaps,
                                modifier = Modifier.testTag("map_offline_banner_button"),
                            )
                        }
                    }
                }

                if (uiState.focusedRide != null) {
                    Surface(
                        shape = NestedCardShape,
                        color = SurfaceGraphite,
                        border = BorderStroke(1.dp, BorderHairline),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.map_viewing_ride_banner),
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary,
                            )
                            IconButton(
                                onClick = { viewModel.setFocusedRideId(null) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .ivoryFocusRing(PrimaryActionButtonShape)
                                    .testTag("map_clear_focused_ride_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = stringResource(R.string.map_back_to_live),
                                    tint = TextPrimary,
                                )
                            }
                        }
                    }
                }
            }

            // MyLocation button positioned cleanly above sheet peek
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(
                        bottom = innerPadding.calculateBottomPadding() + 12.dp,
                        end = 16.dp,
                    ),
                shape = CircleShape,
                color = SurfaceGraphite,
                border = BorderStroke(1.dp, BorderHairline),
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
                        tint = TextPrimary,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiveTrackTabContent(
    uiState: RidesUiState,
    onSelectVehicle: (Long) -> Unit,
    onStartTracking: () -> Unit,
    onStopTracking: () -> Unit,
    onReopenQuotaSheet: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val vehicleLabel = uiState.activeVehicle?.name?.let {
                stringResource(R.string.map_active_vehicle_prefix, it)
            } ?: stringResource(R.string.map_no_vehicle_set)
            Text(
                text = vehicleLabel,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
            )
            if (uiState.isTracking) {
                DawnRideBadge(
                    text = if (uiState.isAcquiringPosition) {
                        stringResource(R.string.map_finding_position)
                    } else {
                        "${stringResource(R.string.badge_live)} (${uiState.livePoints.size})"
                    },
                    highlighted = true,
                    modifier = Modifier.testTag("map_tracking_badge"),
                )
            }
        }

        if (uiState.vehicles.isNotEmpty() && !uiState.isTracking) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(
                    items = uiState.vehicles,
                    key = { _, vehicle -> vehicle.id },
                ) { index, vehicle ->
                    val isReadOnly = PlanEntitlementResolver.isVehicleReadOnly(
                        entitlement = uiState.entitlement,
                        vehicleIndexInCreationOrder = index,
                    )
                    FilterChip(
                        selected = vehicle.isActive,
                        enabled = !isReadOnly,
                        onClick = { onSelectVehicle(vehicle.id) },
                        label = {
                            Text(
                                text = if (isReadOnly) "${vehicle.name} (Read-only)" else vehicle.name,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        },
                        shape = StatusBadgeShape,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentCrimson,
                            selectedLabelColor = TextPrimary,
                            containerColor = SurfaceElevated,
                            labelColor = TextSecondary,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = !isReadOnly,
                            selected = vehicle.isActive,
                            borderColor = BorderHairline,
                            selectedBorderColor = AccentCrimson,
                        ),
                    )
                }
            }
        }

        if (uiState.pendingQuotaState.hasPendingRide) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onReopenQuotaSheet),
                shape = NestedCardShape,
                color = SurfaceElevated,
                border = BorderStroke(1.dp, AccentCrimson),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.quota_pending_banner),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "Kelola",
                        style = MaterialTheme.typography.labelLarge,
                        color = AccentCrimson,
                    )
                }
            }
        }

        AnimatedContent(
            targetState = Triple(
                uiState.liveState.status,
                uiState.hasAnyRides,
                uiState.permissionDenied,
            ),
            label = "rides_live_status",
        ) { (status, hasRides, permDenied) ->
            when {
                permDenied -> {
                    SheetErrorNotice(
                        message = stringResource(R.string.map_permission_denied),
                        actionLabel = stringResource(R.string.map_grant_permission),
                        onAction = onStartTracking,
                    )
                }

                status is TrackingStatus.Error -> {
                    SheetErrorNotice(
                        message = status.message,
                        actionLabel = stringResource(R.string.action_retry),
                        onAction = onStartTracking,
                    )
                }

                status is TrackingStatus.AcquiringPosition -> {
                    Text(
                        text = stringResource(R.string.map_finding_position),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                    )
                }

                status is TrackingStatus.Recording -> {
                    val msg = if (uiState.liveState.hasDetectedNewRoad) {
                        "New road highlighted in crimson."
                    } else {
                        "Tracking on explored roads."
                    }
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                    )
                }

                !hasRides -> {
                    Text(
                        text = stringResource(R.string.empty_map_rides),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }

                else -> {
                    Spacer(modifier = Modifier.height(0.dp))
                }
            }
        }

        val isTracking = uiState.isTracking
        DawnRidePrimaryButton(
            text = if (isTracking) {
                stringResource(R.string.action_stop_and_save_ride)
            } else {
                stringResource(R.string.action_start_tracking)
            },
            onClick = { if (isTracking) onStopTracking() else onStartTracking() },
            isLoading = uiState.isAcquiringPosition,
            leadingContent = {
                Icon(
                    imageVector = if (isTracking) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .size(18.dp),
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("map_primary_tracking_button"),
        )

        HorizontalDivider(color = BorderHairline)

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
    }
}

@Composable
private fun MyRidesTabContent(
    uiState: RidesUiState,
    onOpenRideOnMap: (Long) -> Unit,
    onShareRide: (Long) -> Unit,
    onUpgradeToPro: () -> Unit,
    onRetryLoad: () -> Unit,
    onRetryBackup: () -> Unit,
    onToggleDeleteMode: (Boolean) -> Unit,
    onToggleRideSelection: (Long) -> Unit,
    onDeleteSelected: () -> Unit,
    onReopenQuotaSheet: () -> Unit,
    onDismissAutoSavedNotice: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // FREE 20-ride storage quota bar
        if (!uiState.entitlement.isProActive) {
            val maxRides = uiState.entitlement.maxSavedRides
            val progress = (uiState.savedRideCount.toFloat() / maxRides.toFloat()).coerceIn(0f, 1f)
            DawnRideCard(nested = true, contentPadding = PaddingValues(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Kuota Tersimpan (FREE)",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                    )
                    Text(
                        text = "${uiState.savedRideCount} / $maxRides",
                        style = MaterialTheme.typography.labelLarge.withTabularFigures(),
                        color = if (uiState.savedRideCount >= maxRides) AccentCrimson else TextPrimary,
                        modifier = Modifier.testTag("rides_quota_counter"),
                    )
                }
                LinearProgressIndicator(
                    progress = { progress },
                    color = if (uiState.savedRideCount >= maxRides) AccentCrimson else TextPrimary,
                    trackColor = SurfaceGraphite,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(StatusBadgeShape),
                )
            }
        }

        if (uiState.pendingQuotaState.hasPendingRide) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onReopenQuotaSheet),
                shape = NestedCardShape,
                color = SurfaceElevated,
                border = BorderStroke(1.dp, AccentCrimson),
            ) {
                Text(
                    text = stringResource(R.string.quota_pending_banner),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }

        if (uiState.autoSavedPendingNotice) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = NestedCardShape,
                color = SurfaceElevated,
                border = BorderStroke(1.dp, AccentCrimson),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Rute baru yang tertunda berhasil disimpan otomatis.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onDismissAutoSavedNotice) {
                        Text(text = "OK", color = AccentCrimson)
                    }
                }
            }
        }

        PlanScopeNote(
            planTier = uiState.planTier,
            onUpgradeToPro = onUpgradeToPro,
        )

        if (uiState.hasBackupFailure) {
            Surface(
                shape = NestedCardShape,
                color = SurfaceElevated,
                border = BorderStroke(1.dp, ErrorCoral),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CloudOff,
                            contentDescription = null,
                            tint = ErrorCoral,
                        )
                        Text(
                            text = stringResource(R.string.rides_backup_failed_banner),
                            style = MaterialTheme.typography.bodyMedium,
                            color = ErrorCoral,
                        )
                    }
                    DawnRideSecondaryButton(
                        text = stringResource(R.string.rides_retry_backup),
                        onClick = onRetryBackup,
                        borderColor = ErrorCoral,
                        modifier = Modifier.testTag("rides_retry_backup_button"),
                    )
                }
            }
        }

        when (val content = uiState.ridesContentState) {
            is RidesContentState.Loading -> DawnRideLoadingSkeleton(itemCount = 2)

            is RidesContentState.Empty -> DawnRideEmptyState(
                message = stringResource(R.string.empty_rides),
            )

            is RidesContentState.Error -> DawnRideErrorState(
                message = content.message,
                onRetry = onRetryLoad,
                retryTestTag = "rides_retry_load_button",
            )

            is RidesContentState.Ready -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${content.rides.size} rute ditampilkan",
                        style = MaterialTheme.typography.labelMedium.withTabularFigures(),
                        color = TextSecondary,
                    )
                    if (uiState.isDeleteSelectionMode) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                onClick = { onToggleDeleteMode(false) },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Text(
                                    text = stringResource(R.string.quota_cancel_select),
                                    color = TextSecondary,
                                )
                            }
                            DawnRidePrimaryButton(
                                text = stringResource(
                                    R.string.quota_delete_selected,
                                    uiState.selectedRideIdsForDeletion.size,
                                ),
                                enabled = uiState.selectedRideIdsForDeletion.isNotEmpty(),
                                onClick = onDeleteSelected,
                                leadingContent = {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = null,
                                        modifier = Modifier
                                            .padding(end = 4.dp)
                                            .size(16.dp),
                                    )
                                },
                                modifier = Modifier.testTag("rides_confirm_delete_button"),
                            )
                        }
                    } else {
                        TextButton(
                            onClick = { onToggleDeleteMode(true) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("rides_enter_delete_mode_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.quota_select_mode),
                                color = AccentCrimson,
                            )
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    itemsIndexed(
                        items = content.rides,
                        key = { _, ride -> ride.id },
                    ) { index, ride ->
                        val isSelected = ride.id in uiState.selectedRideIdsForDeletion
                        RideHistoryCard(
                            ride = ride,
                            isLatest = index == 0,
                            showBackupStatus = uiState.entitlement.canUseCloudBackup,
                            isDeleteSelectionMode = uiState.isDeleteSelectionMode,
                            isSelectedForDelete = isSelected,
                            onShareClick = { onShareRide(ride.id) },
                            onClick = {
                                if (uiState.isDeleteSelectionMode) {
                                    onToggleRideSelection(ride.id)
                                } else {
                                    onOpenRideOnMap(ride.id)
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OpenMapsTabContent(
    uiState: RidesUiState,
    onStartOpenMapWizard: () -> Unit,
    onBuyClick: (OpenMapListingItem) -> Unit,
    onViewPurchasedClick: (Long) -> Unit,
    onRetryLoad: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.dashboard_open_maps),
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                modifier = Modifier.semantics { heading() },
            )
            DawnRideSecondaryButton(
                text = stringResource(R.string.action_open_a_map),
                onClick = onStartOpenMapWizard,
                modifier = Modifier.testTag("open_maps_start_wizard_button"),
            )
        }

        when (val content = uiState.openMapsContentState) {
            is OpenMapsContentState.Loading -> DawnRideLoadingSkeleton(itemCount = 2, itemHeight = 120.dp)

            is OpenMapsContentState.Empty -> DawnRideEmptyState(
                message = stringResource(R.string.empty_open_maps),
                actionLabel = stringResource(R.string.action_open_a_map),
                onAction = onStartOpenMapWizard,
                actionTestTag = "open_maps_empty_open_button",
            )

            is OpenMapsContentState.Error -> DawnRideErrorState(
                message = content.message,
                onRetry = onRetryLoad,
                retryTestTag = "open_maps_retry_load_button",
            )

            is OpenMapsContentState.Ready -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(
                        items = content.items,
                        key = { it.promotedMap.row.openMap.id },
                    ) { item ->
                        OpenMapListingCard(
                            item = item,
                            onBuyClick = { onBuyClick(item) },
                            onViewPurchasedClick = {
                                onViewPurchasedClick(item.promotedMap.row.openMap.id)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OpenMapListingCard(
    item: OpenMapListingItem,
    onBuyClick: () -> Unit,
    onViewPurchasedClick: () -> Unit,
) {
    val openMap = item.promotedMap.row.openMap
    val taxLabel = if (openMap.appTaxAmount == 0L) {
        stringResource(R.string.plan_tax_placeholder)
    } else {
        openMap.appTaxAmount.toString()
    }

    DawnRideCard(
        nested = true,
        borderColor = if (item.isPromotedActive) AccentCrimson else BorderHairline,
        borderWidth = if (item.isPromotedActive) 1.5.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("open_map_card_${openMap.id}"),
    ) {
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
                    text = openMap.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
                Text(
                    text = stringResource(R.string.open_maps_opener_label, openMap.openerName),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            }
            if (item.isPromotedActive) {
                DawnRideBadge(
                    text = stringResource(R.string.badge_top),
                    highlighted = true,
                    modifier = Modifier.testTag("open_map_top_badge_${openMap.id}"),
                )
            }
        }

        HorizontalDivider(color = BorderHairline)

        PriceBreakdownRow(
            label = stringResource(R.string.open_maps_price_label),
            value = openMap.openerPriceAmount.toString(),
        )
        PriceBreakdownRow(
            label = stringResource(R.string.open_maps_tax_label),
            value = taxLabel,
        )
        PriceBreakdownRow(
            label = stringResource(R.string.open_maps_total_label),
            value = item.totalBuyerPays.toString(),
            emphasize = true,
        )

        if (item.isPurchased) {
            DawnRideSecondaryButton(
                text = stringResource(R.string.open_maps_view_purchased),
                onClick = onViewPurchasedClick,
                containerColor = SurfaceGraphite,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("open_map_view_button_${openMap.id}"),
            )
        } else {
            DawnRidePrimaryButton(
                text = stringResource(R.string.action_buy_map),
                onClick = onBuyClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("open_map_buy_button_${openMap.id}"),
            )
        }
    }
}

@Composable
private fun PlanScopeNote(
    planTier: PlanTier,
    onUpgradeToPro: () -> Unit,
) {
    DawnRideCard(
        nested = true,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (planTier == PlanTier.PRO) {
                    stringResource(R.string.rides_pro_lifetime_note)
                } else {
                    stringResource(R.string.rides_free_window_note)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                modifier = Modifier.weight(1f),
            )
            if (planTier == PlanTier.FREE) {
                TextButton(
                    onClick = onUpgradeToPro,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("rides_upgrade_button"),
                ) {
                    Text(
                        text = stringResource(R.string.plan_pro_badge),
                        color = AccentCrimson,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun RideHistoryCard(
    ride: RideEntity,
    isLatest: Boolean,
    showBackupStatus: Boolean,
    isDeleteSelectionMode: Boolean,
    isSelectedForDelete: Boolean,
    onShareClick: () -> Unit,
    onClick: () -> Unit,
) {
    val dateFormatter = remember {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
    }
    val formattedDate = remember(ride.startedAtMillis) {
        dateFormatter.format(Date(ride.startedAtMillis))
    }
    val vehicleColor = MapColors.Vehicles[
        ride.vehicleColorIndex.coerceAtLeast(0) % MapColors.Vehicles.size,
    ]

    DawnRideCard(
        nested = true,
        borderColor = when {
            isSelectedForDelete -> AccentCrimson
            isLatest -> TextSecondary.copy(alpha = 0.5f)
            else -> BorderHairline
        },
        borderWidth = if (isSelectedForDelete || isLatest) 1.5.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(NestedCardShape)
            .clickable(onClick = onClick)
            .testTag("ride_item_${ride.id}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (isDeleteSelectionMode) {
                    Checkbox(
                        checked = isSelectedForDelete,
                        onCheckedChange = { onClick() },
                        colors = CheckboxDefaults.colors(
                            checkedColor = AccentCrimson,
                            uncheckedColor = TextSecondary,
                            checkmarkColor = TextPrimary,
                        ),
                        modifier = Modifier.testTag("ride_delete_checkbox_${ride.id}"),
                    )
                }
                Text(
                    text = formattedDate,
                    style = if (isLatest) {
                        MaterialTheme.typography.titleMedium
                    } else {
                        MaterialTheme.typography.bodyLarge
                    },
                    color = TextPrimary,
                )
            }

            if (ride.hasNewRoads) {
                DawnRideBadge(
                    text = stringResource(R.string.rides_badge_new_road),
                    highlighted = true,
                )
            } else {
                DawnRideBadge(
                    text = stringResource(R.string.rides_badge_explored),
                    highlighted = false,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(vehicleColor, CircleShape),
                )
                Text(
                    text = ride.vehicleName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (showBackupStatus) {
                    val backupLabel = when (ride.backupStatus) {
                        BackupStatus.SYNCED -> stringResource(R.string.rides_backup_synced)
                        BackupStatus.PENDING -> stringResource(R.string.rides_backup_pending)
                        BackupStatus.FAILED -> stringResource(R.string.rides_backup_failed)
                        BackupStatus.LOCAL_ONLY -> stringResource(R.string.rides_backup_local)
                    }
                    Text(
                        text = backupLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                    )
                }
                if (!isDeleteSelectionMode) {
                    IconButton(
                        onClick = onShareClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("ride_share_button_${ride.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = stringResource(R.string.action_share_ride),
                            tint = AccentCrimson,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PriceBreakdownRow(
    label: String,
    value: String,
    emphasize: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = if (emphasize) {
                MaterialTheme.typography.titleSmall
            } else {
                MaterialTheme.typography.bodyMedium
            },
            color = if (emphasize) TextPrimary else TextSecondary,
        )
        Text(
            text = value,
            style = (if (emphasize) {
                MaterialTheme.typography.titleSmall
            } else {
                MaterialTheme.typography.bodyMedium
            }).withTabularFigures(),
            color = TextPrimary,
        )
    }
}

@Composable
private fun LegendItem(
    label: String,
    color: Color,
) {
    Surface(
        shape = StatusBadgeShape,
        color = SurfaceElevated,
        border = BorderStroke(1.dp, BorderHairline),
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
                color = TextPrimary,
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
    DawnRideCard(
        nested = true,
        borderColor = ErrorCoral,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = ErrorCoral,
                modifier = Modifier.weight(1f),
            )
            DawnRideSecondaryButton(
                text = actionLabel,
                onClick = onAction,
                borderColor = ErrorCoral,
                modifier = Modifier.testTag("map_error_action_button"),
            )
        }
    }
}
