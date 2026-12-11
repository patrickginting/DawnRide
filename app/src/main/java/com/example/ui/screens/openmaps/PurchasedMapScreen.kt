package com.example.ui.screens.openmaps

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.material3.rememberStandardBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.DawnRideApplication
import com.example.R
import com.example.data.local.entity.PlanTier
import com.example.data.local.entity.RouteAttemptEntity
import com.example.data.local.entity.RouteHintEntity
import com.example.ui.components.DawnRideBadge
import com.example.ui.components.DawnRideCard
import com.example.ui.components.DawnRideEmptyState
import com.example.ui.components.DawnRideErrorState
import com.example.ui.components.DawnRideLoadingSkeleton
import com.example.ui.components.DawnRideMapView
import com.example.ui.components.DawnRideSecondaryButton
import com.example.ui.components.RideShareCardSheet
import com.example.ui.components.formatShareAvgSpeedKmh
import com.example.ui.components.formatShareDuration
import com.example.ui.components.ivoryFocusRing
import com.example.ui.theme.AccentCrimson
import com.example.ui.theme.BackgroundObsidian
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.BottomSheetTopShape
import com.example.ui.theme.MapColors
import com.example.ui.theme.NestedCardShape
import com.example.ui.theme.PrimaryActionButtonShape
import com.example.ui.theme.SurfaceGraphite
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.withTabularFigures
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchasedMapScreen(
    openMapId: Long,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val app = context.applicationContext as DawnRideApplication
    val viewModel: PurchasedMapViewModel = viewModel(
        key = "purchased_map_$openMapId",
        factory = PurchasedMapViewModel.Factory(app.container, openMapId),
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val coroutineScope = rememberCoroutineScope()
    val sheetState = rememberStandardBottomSheetState(
        initialValue = SheetValue.PartiallyExpanded,
        skipHiddenState = true,
    )
    val scaffoldState = rememberBottomSheetScaffoldState(bottomSheetState = sheetState)

    BackHandler(enabled = sheetState.currentValue == SheetValue.Expanded) {
        coroutineScope.launch { sheetState.partialExpand() }
    }

    when (val content = uiState.contentState) {
        is PurchasedMapContentState.Loading -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(BackgroundObsidian)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(16.dp),
            ) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .widthIn(max = 600.dp)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    PurchasedMapTopHeader(
                        title = stringResource(R.string.screen_title_purchased_map),
                        onBack = onBack,
                    )
                    DawnRideLoadingSkeleton(itemCount = 2)
                }
            }
        }

        is PurchasedMapContentState.Empty -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(BackgroundObsidian)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(16.dp),
            ) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .widthIn(max = 600.dp)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    PurchasedMapTopHeader(
                        title = stringResource(R.string.screen_title_purchased_map),
                        onBack = onBack,
                    )
                    DawnRideEmptyState(message = stringResource(R.string.purchased_map_empty))
                }
            }
        }

        is PurchasedMapContentState.Error -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(BackgroundObsidian)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(16.dp),
            ) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .widthIn(max = 600.dp)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    PurchasedMapTopHeader(
                        title = stringResource(R.string.screen_title_purchased_map),
                        onBack = onBack,
                    )
                    DawnRideErrorState(
                        message = content.message,
                        onRetry = viewModel::retryLoad,
                        retryTestTag = "purchased_map_retry_button",
                    )
                }
            }
        }

        is PurchasedMapContentState.Ready -> {
            val openMap = content.openMapWithHints.openMap
            val hints = content.openMapWithHints.hints.sortedBy { it.orderIndex }
            val ridesToShow = listOfNotNull(content.routeRide)

            uiState.activeShareCard?.let { shareData ->
                RideShareCardSheet(
                    data = shareData,
                    onDismiss = viewModel::dismissShareCard,
                    onPublishToOpenMaps = null,
                )
            }

            BottomSheetScaffold(
                modifier = modifier.fillMaxSize(),
                scaffoldState = scaffoldState,
                sheetPeekHeight = 220.dp,
                sheetShape = BottomSheetTopShape,
                sheetContainerColor = SurfaceGraphite,
                sheetContentColor = TextPrimary,
                sheetShadowElevation = 6.dp,
                containerColor = BackgroundObsidian,
                sheetContent = {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp)
                            .align(Alignment.CenterHorizontally)
                            .heightIn(max = 460.dp)
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 20.dp)
                            .animateContentSize(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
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
                                        style = MaterialTheme.typography.titleLarge,
                                        color = TextPrimary,
                                        modifier = Modifier.semantics { heading() },
                                    )
                                    Text(
                                        text = stringResource(
                                            R.string.open_maps_opener_label,
                                            openMap.openerName,
                                        ),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary,
                                    )
                                }
                                DawnRideSecondaryButton(
                                    text = stringResource(R.string.purchased_map_share_record),
                                    borderColor = AccentCrimson,
                                    onClick = viewModel::openShareCard,
                                    leadingContent = {
                                        Icon(
                                            imageVector = Icons.Outlined.Share,
                                            contentDescription = null,
                                            modifier = Modifier
                                                .padding(end = 6.dp)
                                                .size(16.dp),
                                        )
                                    },
                                    modifier = Modifier.testTag("purchased_map_share_button"),
                                )
                            }
                        }

                        item {
                            Text(
                                text = stringResource(R.string.purchased_map_hints_heading),
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                            )
                        }

                        itemsIndexed(
                            items = hints,
                            key = { _, hint -> "hint_${hint.id}" },
                        ) { index, hint ->
                            HintItemRow(
                                index = index,
                                hint = hint,
                                isSelected = hint.id == uiState.selectedHintId,
                                onClick = { viewModel.selectHint(hint.id) },
                            )
                        }

                        item {
                            Text(
                                text = stringResource(R.string.purchased_map_leaderboard_heading),
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .semantics { heading() }
                                    .testTag("purchased_map_leaderboard_heading"),
                            )
                        }

                        when (val leaderboard = uiState.leaderboardState) {
                            is LeaderboardState.Loading -> {
                                item {
                                    DawnRideLoadingSkeleton(itemCount = 2)
                                }
                            }

                            is LeaderboardState.Empty -> {
                                item {
                                    DawnRideEmptyState(
                                        message = stringResource(R.string.purchased_map_leaderboard_empty),
                                    )
                                }
                            }

                            is LeaderboardState.Error -> {
                                item {
                                    DawnRideErrorState(
                                        message = leaderboard.message,
                                        onRetry = viewModel::retryLoad,
                                        retryTestTag = "purchased_map_leaderboard_retry_button",
                                    )
                                }
                            }

                            is LeaderboardState.Ready -> {
                                itemsIndexed(
                                    items = leaderboard.attempts,
                                    key = { _, attempt -> "attempt_${attempt.id}" },
                                ) { index, attempt ->
                                    LeaderboardAttemptRow(
                                        rank = index + 1,
                                        attempt = attempt,
                                        isCurrentRiderBest = attempt.id == leaderboard.currentRiderBest?.id,
                                    )
                                }
                            }
                        }
                    }
                },
            ) { _ ->
                Box(
                    modifier = Modifier.fillMaxSize(),
                ) {
                    DawnRideMapView(
                        historicalRides = ridesToShow,
                        livePoints = emptyList(),
                        planTier = PlanTier.FREE,
                        isOffline = false,
                        focusedRide = content.routeRide,
                        hints = hints,
                        interactive = true,
                        onHintClick = { tapped ->
                            viewModel.selectHint(tapped.id)
                            coroutineScope.launch { sheetState.expand() }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )

                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                            .padding(16.dp),
                        shape = NestedCardShape,
                        color = SurfaceGraphite,
                        border = BorderStroke(1.dp, BorderHairline),
                    ) {
                        PurchasedMapTopHeader(
                            title = stringResource(R.string.screen_title_purchased_map),
                            onBack = onBack,
                            modifier = Modifier.padding(end = 14.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PurchasedMapTopHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .ivoryFocusRing(PrimaryActionButtonShape)
                .testTag("purchased_map_back_button"),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
                tint = TextPrimary,
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
            modifier = Modifier.semantics { heading() },
        )
    }
}

@Composable
private fun HintItemRow(
    index: Int,
    hint: RouteHintEntity,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    DawnRideCard(
        nested = true,
        borderColor = if (isSelected) AccentCrimson else BorderHairline,
        borderWidth = if (isSelected) 1.5.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(NestedCardShape)
            .clickable(onClick = onClick)
            .testTag("purchased_hint_${hint.id}"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(AccentCrimson, CircleShape),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Hint ${index + 1}",
                    style = MaterialTheme.typography.labelMedium.withTabularFigures(),
                    color = TextSecondary,
                )
                Text(
                    text = hint.hintText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                )
            }
        }
    }
}

@Composable
private fun LeaderboardAttemptRow(
    rank: Int,
    attempt: RouteAttemptEntity,
    isCurrentRiderBest: Boolean,
) {
    val vehicleColor = MapColors.Vehicles[
        attempt.vehicleColorIndex.coerceAtLeast(0) % MapColors.Vehicles.size,
    ]
    DawnRideCard(
        nested = true,
        borderColor = if (isCurrentRiderBest) AccentCrimson else BorderHairline,
        borderWidth = if (isCurrentRiderBest) 1.5.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("leaderboard_attempt_${attempt.id}"),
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
                Text(
                    text = "#$rank",
                    style = MaterialTheme.typography.titleMedium.withTabularFigures(),
                    color = if (rank == 1) AccentCrimson else TextPrimary,
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = attempt.riderName,
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                        )
                        if (isCurrentRiderBest) {
                            DawnRideBadge(
                                text = stringResource(R.string.leaderboard_your_best),
                                highlighted = true,
                                modifier = Modifier.testTag("leaderboard_your_best_badge"),
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(vehicleColor, CircleShape),
                        )
                        Text(
                            text = attempt.vehicleName,
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                        )
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = formatShareDuration(attempt.durationMillis),
                    style = MaterialTheme.typography.titleSmall.withTabularFigures(),
                    color = TextPrimary,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = formatShareAvgSpeedKmh(attempt.avgSpeedKmh),
                        style = MaterialTheme.typography.labelSmall.withTabularFigures(),
                        color = TextSecondary,
                    )
                    DawnRideBadge(
                        text = if (attempt.isVerifiedFinisher) {
                            stringResource(R.string.leaderboard_verified_chip)
                        } else {
                            "${attempt.matchPercent.toInt()}%"
                        },
                        highlighted = attempt.isVerifiedFinisher,
                    )
                }
            }
        }
    }
}
