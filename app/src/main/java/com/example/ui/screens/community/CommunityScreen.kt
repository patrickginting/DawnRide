package com.example.ui.screens.community

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.DawnRideApplication
import com.example.R
import com.example.data.local.entity.CommunitySyncStatus
import com.example.data.local.entity.CrewWithDetails
import com.example.data.local.entity.DawnCallWithRsvps
import com.example.data.local.entity.RecurrenceRule
import com.example.data.local.entity.RouteReviewEntity
import com.example.data.local.entity.RsvpStatus
import com.example.domain.RouteComparator
import com.example.ui.components.DawnRideBadge
import com.example.ui.components.DawnRideCard
import com.example.ui.components.DawnRideEmptyState
import com.example.ui.components.DawnRidePrimaryButton
import com.example.ui.components.DawnRideSecondaryButton
import com.example.ui.components.ivoryFocusRing
import com.example.ui.theme.AccentCrimson
import com.example.ui.theme.BackgroundObsidian
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.NestedCardShape
import com.example.ui.theme.PrimaryActionButtonShape
import com.example.ui.theme.StatusBadgeShape
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceGraphite
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.concurrent.TimeUnit

@Composable
fun CommunityScreen(
    onOpenSidebar: () -> Unit,
    onOpenCrewDetail: (Long) -> Unit,
    onOpenDawnCallDetail: (Long) -> Unit,
    onUpgradeToPro: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val app = context.applicationContext as DawnRideApplication
    val viewModel: CommunityViewModel = viewModel(
        factory = CommunityViewModel.Factory(app.container),
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableStateOf(CommunityTab.CREW) }
    var showJoinDialog by remember { mutableStateOf(false) }
    var showCreateCrewDialog by remember { mutableStateOf(false) }
    var showCreateDawnCallDialog by remember { mutableStateOf(false) }

    val isOffline = remember(context, uiState.pendingSyncCount) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeNetwork = cm?.activeNetwork
        val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
        caps == null || !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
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
                .widthIn(max = 720.dp)
                .fillMaxSize(),
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(
                        onClick = onOpenSidebar,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .ivoryFocusRing(PrimaryActionButtonShape)
                            .testTag("community_sidebar_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Menu,
                            contentDescription = stringResource(R.string.sidebar_open),
                            tint = TextPrimary,
                        )
                    }
                    Text(
                        text = stringResource(R.string.screen_title_community),
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary,
                        modifier = Modifier.semantics { heading() },
                    )
                }

                SyncStatusPill(
                    isOffline = isOffline,
                    pendingCount = uiState.pendingSyncCount,
                    onSyncNow = viewModel::syncNow,
                )
            }

            uiState.feedback?.let { feedback ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = NestedCardShape,
                    color = SurfaceGraphite,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (feedback.isError) ErrorCoral else AccentCrimson,
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = feedback.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (feedback.isError) ErrorCoral else TextPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (feedback.showUpgradeAction) {
                                TextButton(onClick = {
                                    viewModel.clearFeedback()
                                    onUpgradeToPro()
                                }) {
                                    Text("PRO", color = AccentCrimson)
                                }
                            }
                            TextButton(onClick = viewModel::clearFeedback) {
                                Text("Tutup", color = TextSecondary)
                            }
                        }
                    }
                }
            }

            TabRow(
                selectedTabIndex = selectedTab.ordinal,
                containerColor = BackgroundObsidian,
                contentColor = TextPrimary,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab.ordinal]),
                        color = AccentCrimson,
                    )
                },
            ) {
                CommunityTab.entries.forEach { tab ->
                    val label = when (tab) {
                        CommunityTab.CREW -> stringResource(R.string.community_tab_crew)
                        CommunityTab.DAWN_CALL -> stringResource(R.string.community_tab_dawn_call)
                        CommunityTab.REVIEWS -> stringResource(R.string.community_tab_reviews)
                    }
                    Tab(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        text = {
                            Text(
                                text = label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        selectedContentColor = TextPrimary,
                        unselectedContentColor = TextSecondary,
                        modifier = Modifier.testTag("community_tab_${tab.name}"),
                    )
                }
            }

            when (selectedTab) {
                CommunityTab.CREW -> CrewTabContent(
                    uiState = uiState,
                    onJoinCrewClick = { showJoinDialog = true },
                    onCreateCrewClick = {
                        if (uiState.entitlement.canCreateCrew) {
                            showCreateCrewDialog = true
                        } else {
                            onUpgradeToPro()
                        }
                    },
                    onOpenCrewDetail = onOpenCrewDetail,
                )

                CommunityTab.DAWN_CALL -> DawnCallTabContent(
                    uiState = uiState,
                    onCreateDawnCallClick = { showCreateDawnCallDialog = true },
                    onOpenDawnCallDetail = onOpenDawnCallDetail,
                    onUpgradeToPro = onUpgradeToPro,
                )

                CommunityTab.REVIEWS -> ReviewsTabContent(
                    reviews = uiState.reviews,
                )
            }
        }
    }

    if (showJoinDialog) {
        JoinCrewDialog(
            discoverCrews = uiState.discoverCrews,
            onDismiss = { showJoinDialog = false },
            onConfirm = { code ->
                showJoinDialog = false
                viewModel.joinCrewByCode(code)
            },
        )
    }

    if (showCreateCrewDialog) {
        CreateCrewDialog(
            onDismiss = { showCreateCrewDialog = false },
            onConfirm = { name, desc ->
                showCreateCrewDialog = false
                viewModel.createCrew(name, desc, onCreated = onOpenCrewDetail)
            },
        )
    }

    if (showCreateDawnCallDialog) {
        CreateDawnCallDialog(
            uiState = uiState,
            onDismiss = { showCreateDawnCallDialog = false },
            onUpgradeToPro = {
                showCreateDawnCallDialog = false
                onUpgradeToPro()
            },
            onConfirm = { crewId, title, sourceRideId, openMapId, routeTitle, departureMillis, quota, meetingName, lat, lon, recurrence ->
                showCreateDawnCallDialog = false
                viewModel.createDawnCall(
                    crewId = crewId,
                    title = title,
                    sourceRideId = sourceRideId,
                    openMapId = openMapId,
                    routeTitle = routeTitle,
                    departureAtMillis = departureMillis,
                    quota = quota,
                    meetingPointName = meetingName,
                    meetingLat = lat,
                    meetingLon = lon,
                    recurrenceRule = recurrence,
                    onCreated = onOpenDawnCallDetail,
                )
            },
        )
    }
}

@Composable
private fun SyncStatusPill(
    isOffline: Boolean,
    pendingCount: Int,
    onSyncNow: () -> Unit,
) {
    val label = when {
        isOffline && pendingCount > 0 -> "Offline ($pendingCount tertunda)"
        isOffline -> "Offline Ready"
        pendingCount > 0 -> "Sinkronkan ($pendingCount)"
        else -> "Tersinkron"
    }
    val icon = when {
        isOffline -> Icons.Outlined.CloudOff
        pendingCount > 0 -> Icons.Outlined.CloudSync
        else -> Icons.Outlined.CloudDone
    }

    Surface(
        shape = StatusBadgeShape,
        color = SurfaceElevated,
        border = BorderStroke(
            1.dp,
            if (pendingCount > 0) AccentCrimson else BorderHairline,
        ),
        modifier = Modifier
            .clickable(enabled = !isOffline && pendingCount > 0, onClick = onSyncNow)
            .testTag("community_sync_pill"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (pendingCount > 0) AccentCrimson else TextSecondary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary,
            )
        }
    }
}

@Composable
private fun CrewTabContent(
    uiState: CommunityUiState,
    onJoinCrewClick: () -> Unit,
    onCreateCrewClick: () -> Unit,
    onOpenCrewDetail: (Long) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DawnRidePrimaryButton(
                    text = stringResource(R.string.community_join_crew),
                    onClick = onJoinCrewClick,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("community_join_crew_button"),
                )
                DawnRideSecondaryButton(
                    text = if (uiState.entitlement.canCreateCrew) {
                        stringResource(R.string.community_create_crew)
                    } else {
                        "Buat Crew (PRO)"
                    },
                    onClick = onCreateCrewClick,
                    borderColor = if (uiState.entitlement.canCreateCrew) BorderHairline else AccentCrimson,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("community_create_crew_button"),
                )
            }
        }

        item {
            DawnRideCard(nested = true, modifier = Modifier.fillMaxWidth()) {
                val limitText = if (uiState.entitlement.isProActive) {
                    "PRO aktif: Gabung Crew tanpa batas & buat Crew sendiri."
                } else {
                    "FREE: Maksimal 1 Crew (${uiState.joinedCrews.size} / 1 tergabung)."
                }
                Text(
                    text = limitText,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
        }

        if (uiState.joinedCrews.isEmpty()) {
            item {
                DawnRideEmptyState(
                    message = "Anda belum bergabung ke Crew. Gunakan kode undangan (contoh: DAWN-BDG1 atau LMBG-2026) untuk mulai berkendara bersama.",
                    actionLabel = stringResource(R.string.community_join_crew),
                    onAction = onJoinCrewClick,
                )
            }
        } else {
            items(uiState.joinedCrews, key = { it.crew.id }) { crewWithDetails ->
                CrewCard(
                    crewWithDetails = crewWithDetails,
                    onClick = { onOpenCrewDetail(crewWithDetails.crew.id) },
                )
            }
        }

        if (uiState.discoverCrews.isNotEmpty()) {
            item {
                Text(
                    text = "Kode Undangan Komunitas Tersedia",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            items(uiState.discoverCrews, key = { "discover_${it.crew.id}" }) { crewWithDetails ->
                DawnRideCard(nested = true, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = crewWithDetails.crew.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                            )
                            Text(
                                text = "${crewWithDetails.members.size} anggota • ${crewWithDetails.favoriteRoutes.size} rute favorit",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                        DawnRideBadge(text = crewWithDetails.crew.inviteCode)
                    }
                }
            }
        }
    }
}

@Composable
private fun CrewCard(
    crewWithDetails: CrewWithDetails,
    onClick: () -> Unit,
) {
    DawnRideCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("crew_card_${crewWithDetails.crew.id}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Groups,
                    contentDescription = null,
                    tint = AccentCrimson,
                )
                Text(
                    text = crewWithDetails.crew.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            DawnRideBadge(text = crewWithDetails.crew.inviteCode)
        }
        Text(
            text = crewWithDetails.crew.description,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${crewWithDetails.members.size} anggota • ${crewWithDetails.favoriteRoutes.size} rute favorit",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
            )
            if (crewWithDetails.crew.syncStatus != CommunitySyncStatus.SYNCED) {
                DawnRideBadge(text = crewWithDetails.crew.syncStatus.label())
            }
        }
    }
}

@Composable
private fun DawnCallTabContent(
    uiState: CommunityUiState,
    onCreateDawnCallClick: () -> Unit,
    onOpenDawnCallDetail: (Long) -> Unit,
    onUpgradeToPro: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            DawnRidePrimaryButton(
                text = stringResource(R.string.community_create_dawn_call),
                onClick = onCreateDawnCallClick,
                enabled = uiState.joinedCrews.isNotEmpty(),
                leadingContent = {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .size(18.dp),
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("community_create_dawn_call_button"),
            )
        }

        if (uiState.joinedCrews.isEmpty()) {
            item {
                DawnRideEmptyState(
                    message = "Gabung ke minimal 1 Crew terlebih dahulu untuk melihat dan membuat jadwal Dawn Call.",
                )
            }
        } else if (uiState.visibleDawnCalls.isEmpty()) {
            item {
                DawnRideEmptyState(
                    message = "Belum ada jadwal Dawn Call aktif pada Crew Anda.",
                )
            }
        } else {
            items(uiState.visibleDawnCalls, key = { it.dawnCall.id }) { callWithRsvps ->
                DawnCallSummaryCard(
                    callWithRsvps = callWithRsvps,
                    onClick = { onOpenDawnCallDetail(callWithRsvps.dawnCall.id) },
                )
            }
        }

        if (uiState.hiddenArchiveCount > 0) {
            item {
                DawnRideCard(
                    nested = true,
                    borderColor = AccentCrimson,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "${uiState.hiddenArchiveCount} arsip Dawn Call (> 30 hari) tersedia pada paket PRO.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                    )
                    DawnRideSecondaryButton(
                        text = stringResource(R.string.action_upgrade_to_pro),
                        onClick = onUpgradeToPro,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
internal fun DawnCallSummaryCard(
    callWithRsvps: DawnCallWithRsvps,
    onClick: () -> Unit,
) {
    val call = callWithRsvps.dawnCall
    val goingCount = callWithRsvps.rsvps.count { it.status == RsvpStatus.GOING }
    val isFull = goingCount >= call.quota

    DawnRideCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("dawn_call_card_${call.id}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Schedule,
                    contentDescription = null,
                    tint = AccentCrimson,
                )
                Text(
                    text = call.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            DawnRideBadge(
                text = if (isFull) "Penuh ($goingCount/${call.quota})" else "$goingCount / ${call.quota} Rider",
                highlighted = !isFull,
            )
        }

        Text(
            text = "Rute: ${call.routeTitle}",
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
        )
        Text(
            text = "${formatCommunityDateTime(call.departureAtMillis)} • Tikum: ${call.meetingPointName}",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (call.recurrenceRule != RecurrenceRule.NONE) {
                DawnRideBadge(text = call.recurrenceRule.label(), highlighted = true)
            }
            DawnRideBadge(text = "Offline Ready")
            if (call.syncStatus != CommunitySyncStatus.SYNCED) {
                DawnRideBadge(text = call.syncStatus.label())
            }
        }
    }
}

@Composable
private fun ReviewsTabContent(
    reviews: List<RouteReviewEntity>,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (reviews.isEmpty()) {
            item {
                DawnRideEmptyState(
                    message = "Belum ada ulasan rute terverifikasi GPS. Selesaikan rute Dawn Call (minimal 70% kecocokan GPS) untuk mendapatkan status Verified Finisher dan memberi ulasan.",
                )
            }
        } else {
            items(reviews, key = { it.id }) { review ->
                RouteReviewCard(review = review)
            }
        }
    }
}

@Composable
internal fun RouteReviewCard(review: RouteReviewEntity) {
    DawnRideCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("route_review_card_${review.id}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = review.routeTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                )
                Text(
                    text = "${review.reviewerName} • ${formatCommunityDateTime(review.createdAtMillis)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
            DawnRideBadge(
                text = "Verified Finisher (${review.matchPercent.toInt()}%)",
                highlighted = true,
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                repeat(review.rating.coerceIn(1, 5)) {
                    Icon(
                        imageVector = Icons.Outlined.Star,
                        contentDescription = null,
                        tint = AccentCrimson,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            DawnRideBadge(text = review.roadCondition.label())
            Icon(
                imageVector = Icons.Outlined.Verified,
                contentDescription = null,
                tint = AccentCrimson,
                modifier = Modifier.size(16.dp),
            )
        }

        Text(
            text = review.comment,
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
        )
    }
}

@Composable
private fun JoinCrewDialog(
    discoverCrews: List<CrewWithDetails>,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var code by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceGraphite,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = { Text("Gabung Crew") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Masukkan kode undangan unik Crew untuk bergabung.",
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text("Kode Undangan") },
                    placeholder = { Text("Contoh: DAWN-BDG1") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("join_crew_code_input"),
                )
                if (discoverCrews.isNotEmpty()) {
                    Text(
                        text = "Kode tersedia: ${discoverCrews.joinToString { it.crew.inviteCode }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(code) },
                enabled = code.trim().isNotEmpty(),
                modifier = Modifier.testTag("join_crew_confirm_button"),
            ) {
                Text("Gabung", color = AccentCrimson)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = TextSecondary)
            }
        },
    )
}

@Composable
private fun CreateCrewDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceGraphite,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = { Text("Buat Crew Baru (PRO)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Crew") },
                    placeholder = { Text("Contoh: Sunda Dawn Riders") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_crew_name_input"),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Deskripsi Singkat") },
                    placeholder = { Text("Fokus jalur & gaya riding") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name, description) },
                enabled = name.trim().isNotEmpty(),
                modifier = Modifier.testTag("create_crew_confirm_button"),
            ) {
                Text("Buat", color = AccentCrimson)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = TextSecondary)
            }
        },
    )
}

private data class RouteOption(
    val label: String,
    val sourceRideId: Long?,
    val openMapId: Long?,
    val routeTitle: String,
    val defaultLat: Double,
    val defaultLon: Double,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateDawnCallDialog(
    uiState: CommunityUiState,
    onDismiss: () -> Unit,
    onUpgradeToPro: () -> Unit,
    onConfirm: (
        crewId: Long,
        title: String,
        sourceRideId: Long?,
        openMapId: Long?,
        routeTitle: String,
        departureMillis: Long,
        quota: Int,
        meetingName: String,
        lat: Double,
        lon: Double,
        recurrence: RecurrenceRule,
    ) -> Unit,
) {
    var selectedCrewId by remember { mutableStateOf(uiState.joinedCrews.firstOrNull()?.crew?.id ?: 0L) }
    var title by remember { mutableStateOf("") }
    var quotaText by remember { mutableStateOf("8") }
    var meetingName by remember { mutableStateOf("SPBU Dago Atas") }
    var daysAhead by remember { mutableIntStateOf(2) }
    var recurrence by remember { mutableStateOf(RecurrenceRule.NONE) }

    val routeOptions = remember(uiState.availableRides, uiState.availableOpenMaps, uiState.joinedCrews) {
        val options = mutableListOf<RouteOption>()
        uiState.availableRides.forEach { ride ->
            val firstPt = ride.points.firstOrNull()
            val km = RouteComparator.formatDistanceKm(
                RouteComparator.calculateTotalDistanceMeters(ride.points),
            )
            options += RouteOption(
                label = "Riwayat: ${ride.ride.vehicleName} ($km)",
                sourceRideId = ride.ride.id,
                openMapId = null,
                routeTitle = "${ride.ride.vehicleName} ($km)",
                defaultLat = firstPt?.latitude ?: -6.8842,
                defaultLon = firstPt?.longitude ?: 107.6134,
            )
        }
        uiState.availableOpenMaps.forEach { map ->
            val hint = map.hints.firstOrNull()
            options += RouteOption(
                label = "Open Map: ${map.openMap.title}",
                sourceRideId = map.openMap.sourceRideId,
                openMapId = map.openMap.id,
                routeTitle = map.openMap.title,
                defaultLat = hint?.latitude ?: -6.8842,
                defaultLon = hint?.longitude ?: 107.6134,
            )
        }
        uiState.joinedCrews.flatMap { it.favoriteRoutes }.forEach { fav ->
            if (fav.sourceRideId != null || fav.openMapId != null) {
                options += RouteOption(
                    label = "Favorit Crew: ${fav.title}",
                    sourceRideId = fav.sourceRideId,
                    openMapId = fav.openMapId,
                    routeTitle = fav.title,
                    defaultLat = -6.8842,
                    defaultLon = 107.6134,
                )
            }
        }
        options
    }

    var selectedRouteIndex by remember { mutableIntStateOf(0) }
    val selectedRoute = routeOptions.getOrNull(selectedRouteIndex)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceGraphite,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = { Text("Buat Jadwal Dawn Call") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Pilih Crew", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    uiState.joinedCrews.forEach { crewDetails ->
                        FilterChip(
                            selected = selectedCrewId == crewDetails.crew.id,
                            onClick = { selectedCrewId = crewDetails.crew.id },
                            label = { Text(crewDetails.crew.name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AccentCrimson,
                                selectedLabelColor = TextPrimary,
                            ),
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Judul Riding") },
                    placeholder = { Text("Contoh: Sunmori Lembang 05:30") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Text("Pilih Rute Acuan", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                if (routeOptions.isEmpty()) {
                    Text(
                        text = "Belum ada rute pada Riwayat atau Open Maps. Rekam ride atau gabung Crew yang memiliki rute favorit.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ErrorCoral,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        routeOptions.take(5).forEachIndexed { index, option ->
                            FilterChip(
                                selected = selectedRouteIndex == index,
                                onClick = { selectedRouteIndex = index },
                                label = { Text(option.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AccentCrimson,
                                    selectedLabelColor = TextPrimary,
                                ),
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = meetingName,
                    onValueChange = { meetingName = it },
                    label = { Text("Titik Kumpul (Peta)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = quotaText,
                        onValueChange = { quotaText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Kuota") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    Column(modifier = Modifier.weight(1.5f)) {
                        Text("Jadwal", style = MaterialTheme.typography.labelSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(1 to "Besok", 2 to "+2 Hari", 7 to "+7 Hari").forEach { (d, lbl) ->
                                FilterChip(
                                    selected = daysAhead == d,
                                    onClick = { daysAhead = d },
                                    label = { Text(lbl) },
                                )
                            }
                        }
                    }
                }

                Text(
                    text = if (uiState.entitlement.canCreateRecurringDawnCall) {
                        "Pengulangan Jadwal (PRO)"
                    } else {
                        "Pengulangan Jadwal (Khusus PRO)"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    RecurrenceRule.entries.forEach { rule ->
                        val locked = rule != RecurrenceRule.NONE && !uiState.entitlement.canCreateRecurringDawnCall
                        FilterChip(
                            selected = recurrence == rule,
                            onClick = {
                                if (locked) {
                                    onUpgradeToPro()
                                } else {
                                    recurrence = rule
                                }
                            },
                            label = { Text(if (locked) "${rule.label()} (PRO)" else rule.label()) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            val quota = quotaText.toIntOrNull() ?: 0
            TextButton(
                onClick = {
                    val route = selectedRoute ?: return@TextButton
                    onConfirm(
                        selectedCrewId,
                        title,
                        route.sourceRideId,
                        route.openMapId,
                        route.routeTitle,
                        System.currentTimeMillis() + TimeUnit.DAYS.toMillis(daysAhead.toLong()),
                        quota,
                        meetingName,
                        route.defaultLat,
                        route.defaultLon,
                        recurrence,
                    )
                },
                enabled = title.trim().isNotEmpty() && selectedRoute != null && quota >= 1 && meetingName.trim().isNotEmpty(),
            ) {
                Text("Jadwalkan", color = AccentCrimson)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = TextSecondary)
            }
        },
    )
}
