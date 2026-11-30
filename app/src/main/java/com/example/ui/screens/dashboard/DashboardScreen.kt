package com.example.ui.screens.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TwoWheeler
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.DawnRideApplication
import com.example.R
import com.example.data.local.entity.RideEntity
import com.example.ui.components.DawnRideBadge
import com.example.ui.components.DawnRideCard
import com.example.ui.components.DawnRideEmptyState
import com.example.ui.components.DawnRideErrorState
import com.example.ui.components.DawnRideLoadingSkeleton
import com.example.ui.components.DawnRideMapView
import com.example.ui.components.DawnRideMicroEyebrow
import com.example.ui.components.DawnRidePrimaryButton
import com.example.ui.components.DawnRideSecondaryButton
import com.example.ui.components.ivoryFocusRing
import com.example.ui.navigation.RidesTab
import com.example.ui.theme.AccentCrimson
import com.example.ui.theme.BackgroundObsidian
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.MapColors
import com.example.ui.theme.NestedCardShape
import com.example.ui.theme.PrimaryActionButtonShape
import com.example.ui.theme.StatusBadgeShape
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceGraphite
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.withTabularFigures
import java.text.DateFormat
import java.util.Date

@Composable
fun DashboardScreen(
    onOpenSidebar: () -> Unit,
    onOpenGarage: () -> Unit,
    onOpenRidesTab: (RidesTab, Long?) -> Unit,
    onOpenOfflineMaps: () -> Unit,
    onStartOpenMapWizard: () -> Unit,
    onOpenPurchasedMap: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val app = context.applicationContext as DawnRideApplication
    val viewModel: DashboardViewModel = viewModel(
        factory = DashboardViewModel.Factory(
            appContext = context.applicationContext,
            container = app.container,
        ),
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundObsidian)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        LazyColumn(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 600.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 104.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top Bar: Sidebar Button + Search Bar + [Active Vehicle] Chip
            item(key = "top_bar") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                                .testTag("dashboard_sidebar_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Menu,
                                contentDescription = stringResource(R.string.sidebar_open),
                                tint = TextPrimary,
                            )
                        }
                    }

                    // Search Field (#24252A)
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = PrimaryActionButtonShape,
                        color = SurfaceElevated,
                        border = BorderStroke(1.dp, BorderHairline),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (uiState.searchQuery.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.dashboard_search_hint),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                BasicTextField(
                                    value = uiState.searchQuery,
                                    onValueChange = viewModel::onSearchQueryChange,
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        color = TextPrimary,
                                    ),
                                    cursorBrush = SolidColor(AccentCrimson),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("dashboard_search_input"),
                                )
                            }
                        }
                    }

                    // Active Vehicle Chip
                    Surface(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(PrimaryActionButtonShape)
                            .clickable(onClick = onOpenGarage)
                            .ivoryFocusRing(PrimaryActionButtonShape)
                            .testTag("dashboard_vehicle_chip"),
                        shape = PrimaryActionButtonShape,
                        color = SurfaceGraphite,
                        border = BorderStroke(1.dp, BorderHairline),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.TwoWheeler,
                                contentDescription = null,
                                tint = AccentCrimson,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = uiState.activeVehicle?.name ?: "No Bike",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 92.dp),
                            )
                        }
                    }
                }
            }

            // Quick Filter Chips
            item(key = "quick_filters") {
                val filterOptions = listOf(
                    DashboardQuickFilter.ALL to stringResource(R.string.dashboard_filter_all),
                    DashboardQuickFilter.LIVE_MAP to stringResource(R.string.dashboard_filter_live),
                    DashboardQuickFilter.MY_RIDES to stringResource(R.string.dashboard_filter_my_rides),
                    DashboardQuickFilter.OPEN_MAPS to stringResource(R.string.dashboard_filter_open_maps),
                    DashboardQuickFilter.OFFLINE to stringResource(R.string.dashboard_filter_offline),
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(filterOptions) { (filter, label) ->
                        val selected = uiState.selectedFilter == filter
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.selectFilter(filter) },
                            label = {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            },
                            shape = StatusBadgeShape,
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
                                .testTag("dashboard_filter_${filter.name}"),
                        )
                    }
                }
            }

            // Hero Card: Active Ride (no Ride Streak)
            if (uiState.selectedFilter == DashboardQuickFilter.ALL ||
                uiState.selectedFilter == DashboardQuickFilter.LIVE_MAP
            ) {
                item(key = "active_ride_hero") {
                    ActiveRideHeroCard(
                        uiState = uiState,
                        onStartTrack = { onOpenRidesTab(RidesTab.LIVE_TRACK, null) },
                        onOpenOfflineMaps = onOpenOfflineMaps,
                        onPublish = onStartOpenMapWizard,
                    )
                }
            }

            // Offline Quick Card when Offline filter is active
            if (uiState.selectedFilter == DashboardQuickFilter.OFFLINE) {
                item(key = "offline_shortcut_card") {
                    DawnRideCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                DawnRideMicroEyebrow(text = stringResource(R.string.screen_title_offline_maps))
                                Text(
                                    text = "${uiState.downloadedOfflineCount} area tersimpan",
                                    style = MaterialTheme.typography.titleMedium.withTabularFigures(),
                                    color = TextPrimary,
                                )
                            }
                            Icon(
                                imageVector = Icons.Outlined.CloudDownload,
                                contentDescription = null,
                                tint = AccentCrimson,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        DawnRideSecondaryButton(
                            text = stringResource(R.string.action_offline_maps),
                            onClick = onOpenOfflineMaps,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // Recent Rides Section
            if (uiState.selectedFilter == DashboardQuickFilter.ALL ||
                uiState.selectedFilter == DashboardQuickFilter.MY_RIDES
            ) {
                item(key = "recent_rides_header") {
                    SectionHeader(
                        title = stringResource(R.string.dashboard_recent_rides),
                        seeMoreLabel = stringResource(R.string.dashboard_see_more),
                        onSeeMore = { onOpenRidesTab(RidesTab.MY_RIDES, null) },
                        seeMoreTestTag = "dashboard_recent_rides_see_more",
                    )
                }
                item(key = "recent_rides_content") {
                    when (val section = uiState.ridesSection) {
                        is DashboardRidesSectionState.Loading -> {
                            DawnRideLoadingSkeleton(itemCount = 2, itemHeight = 76.dp)
                        }

                        is DashboardRidesSectionState.Empty -> {
                            DawnRideEmptyState(
                                message = stringResource(R.string.empty_rides),
                                actionLabel = stringResource(R.string.dashboard_start_track),
                                onAction = { onOpenRidesTab(RidesTab.LIVE_TRACK, null) },
                            )
                        }

                        is DashboardRidesSectionState.Error -> {
                            DawnRideErrorState(
                                message = section.message,
                                onRetry = viewModel::retryLoad,
                                retryTestTag = "dashboard_rides_retry",
                            )
                        }

                        is DashboardRidesSectionState.Ready -> {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                section.rides.forEach { ride ->
                                    DashboardRideSummaryCard(
                                        ride = ride,
                                        onClick = { onOpenRidesTab(RidesTab.MY_RIDES, ride.id) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Open Maps Section
            if (uiState.selectedFilter == DashboardQuickFilter.ALL ||
                uiState.selectedFilter == DashboardQuickFilter.OPEN_MAPS
            ) {
                item(key = "open_maps_header") {
                    SectionHeader(
                        title = stringResource(R.string.dashboard_open_maps),
                        seeMoreLabel = stringResource(R.string.dashboard_see_more),
                        onSeeMore = { onOpenRidesTab(RidesTab.OPEN_MAPS, null) },
                        seeMoreTestTag = "dashboard_open_maps_see_more",
                    )
                }
                item(key = "open_maps_content") {
                    when (val section = uiState.openMapsSection) {
                        is DashboardOpenMapsSectionState.Loading -> {
                            DawnRideLoadingSkeleton(itemCount = 2, itemHeight = 84.dp)
                        }

                        is DashboardOpenMapsSectionState.Empty -> {
                            DawnRideEmptyState(
                                message = stringResource(R.string.empty_open_maps),
                                actionLabel = stringResource(R.string.action_open_a_map),
                                onAction = onStartOpenMapWizard,
                            )
                        }

                        is DashboardOpenMapsSectionState.Error -> {
                            DawnRideErrorState(
                                message = section.message,
                                onRetry = viewModel::retryLoad,
                                retryTestTag = "dashboard_open_maps_retry",
                            )
                        }

                        is DashboardOpenMapsSectionState.Ready -> {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                section.items.forEach { item ->
                                    DashboardOpenMapCard(
                                        item = item,
                                        onClick = {
                                            if (item.isPurchased) {
                                                onOpenPurchasedMap(item.promotedMap.row.openMap.id)
                                            } else {
                                                onOpenRidesTab(RidesTab.OPEN_MAPS, null)
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveRideHeroCard(
    uiState: DashboardUiState,
    onStartTrack: () -> Unit,
    onOpenOfflineMaps: () -> Unit,
    onPublish: () -> Unit,
) {
    val isLive = uiState.liveState.isTracking
    DawnRideCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_active_ride_card"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                DawnRideMicroEyebrow(text = stringResource(R.string.dashboard_active_ride))
                Text(
                    text = uiState.activeVehicle?.name ?: stringResource(R.string.map_no_vehicle_set),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
            }
            DawnRideBadge(
                text = if (isLive) {
                    stringResource(R.string.badge_live)
                } else {
                    stringResource(R.string.badge_ready)
                },
                highlighted = isLive,
            )
        }

        // Mini Map Preview (non-interactive so scroll remains smooth)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(168.dp),
            shape = NestedCardShape,
            color = BackgroundObsidian,
            border = BorderStroke(1.dp, BorderHairline),
        ) {
            DawnRideMapView(
                historicalRides = uiState.historicalRidesForMap,
                livePoints = uiState.liveState.livePoints,
                planTier = uiState.planTier,
                isOffline = uiState.isOffline,
                hasOfflineMap = uiState.hasDownloadedOfflineRegion,
                interactive = false,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LegendDot(
                color = MapColors.NewRoad,
                label = stringResource(R.string.map_legend_new_road),
            )
            LegendDot(
                color = MapColors.Explored,
                label = stringResource(R.string.map_legend_explored),
            )
        }

        // 3 inline action buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DawnRidePrimaryButton(
                text = stringResource(R.string.dashboard_start_track),
                onClick = onStartTrack,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                leadingContent = {
                    Icon(
                        imageVector = Icons.Outlined.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .size(16.dp),
                    )
                },
                modifier = Modifier
                    .weight(1.25f)
                    .testTag("dashboard_start_track_button"),
            )
            DawnRideSecondaryButton(
                text = stringResource(R.string.dashboard_offline),
                onClick = onOpenOfflineMaps,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(0.9f)
                    .testTag("dashboard_offline_button"),
            )
            DawnRideSecondaryButton(
                text = stringResource(R.string.dashboard_publish),
                onClick = onPublish,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(0.95f)
                    .testTag("dashboard_publish_button"),
            )
        }
    }
}

@Composable
private fun LegendDot(
    color: androidx.compose.ui.graphics.Color,
    label: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, CircleShape),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
        )
    }
}

@Composable
private fun SectionHeader(
    title: String,
    seeMoreLabel: String,
    onSeeMore: () -> Unit,
    seeMoreTestTag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            modifier = Modifier.semantics { heading() },
        )
        TextButton(
            onClick = onSeeMore,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag(seeMoreTestTag),
        ) {
            Text(
                text = seeMoreLabel,
                style = MaterialTheme.typography.labelLarge,
                color = AccentCrimson,
            )
        }
    }
}

@Composable
private fun DashboardRideSummaryCard(
    ride: RideEntity,
    onClick: () -> Unit,
) {
    val formatter = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
    DawnRideCard(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .testTag("dashboard_ride_${ride.id}"),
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
                    text = formatter.format(Date(ride.startedAtMillis)),
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                )
                Text(
                    text = ride.vehicleName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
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
    }
}

@Composable
private fun DashboardOpenMapCard(
    item: DashboardOpenMapHighlight,
    onClick: () -> Unit,
) {
    val row = item.promotedMap.row
    val openMap = row.openMap
    DawnRideCard(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .testTag("dashboard_open_map_${openMap.id}"),
        borderColor = if (row.isPromotedActive) AccentCrimson else BorderHairline,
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
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.open_maps_opener_label, openMap.openerName),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            }
            if (row.isPromotedActive) {
                DawnRideBadge(
                    text = stringResource(R.string.badge_top),
                    highlighted = true,
                    modifier = Modifier.testTag("dashboard_open_map_top_${openMap.id}"),
                )
            }
        }
        HorizontalDivider(color = BorderHairline)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.open_maps_price_label),
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
            )
            Text(
                text = openMap.openerPriceAmount.toString(),
                style = MaterialTheme.typography.titleSmall.withTabularFigures(),
                color = TextPrimary,
            )
        }
    }
}
