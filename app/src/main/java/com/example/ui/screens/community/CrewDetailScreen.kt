package com.example.ui.screens.community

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.DawnRideApplication
import com.example.R
import com.example.domain.RouteComparator
import com.example.ui.components.DawnRideBadge
import com.example.ui.components.DawnRideCard
import com.example.ui.components.DawnRideEmptyState
import com.example.ui.components.DawnRideLoadingSkeleton
import com.example.ui.components.DawnRideSecondaryButton
import com.example.ui.components.ivoryFocusRing
import com.example.ui.theme.AccentCrimson
import com.example.ui.theme.BackgroundObsidian
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.MapColors
import com.example.ui.theme.NestedCardShape
import com.example.ui.theme.PrimaryActionButtonShape
import com.example.ui.theme.SurfaceGraphite
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun CrewDetailScreen(
    crewId: Long,
    onBack: () -> Unit,
    onOpenDawnCallDetail: (Long) -> Unit,
    onUpgradeToPro: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val app = context.applicationContext as DawnRideApplication
    val viewModel: CrewDetailViewModel = viewModel(
        key = "crew_detail_$crewId",
        factory = CrewDetailViewModel.Factory(app.container, crewId),
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current

    var showAddFavoriteDialog by remember { mutableStateOf(false) }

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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .ivoryFocusRing(PrimaryActionButtonShape)
                        .testTag("crew_detail_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                        tint = TextPrimary,
                    )
                }
                Text(
                    text = uiState.crewDetails?.crew?.name ?: stringResource(R.string.screen_title_crew_detail),
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary,
                    modifier = Modifier.semantics { heading() },
                )
            }

            uiState.feedback?.let { feedback ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = NestedCardShape,
                    color = SurfaceGraphite,
                    border = BorderStroke(1.dp, if (feedback.isError) ErrorCoral else AccentCrimson),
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

            val crewDetails = uiState.crewDetails
            if (crewDetails == null) {
                DawnRideLoadingSkeleton(modifier = Modifier.padding(16.dp))
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item {
                        DawnRideCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = crewDetails.crew.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(
                                        text = "Kode Undangan",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                    )
                                    Text(
                                        text = crewDetails.crew.inviteCode,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = AccentCrimson,
                                    )
                                }
                                Row {
                                    IconButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(crewDetails.crew.inviteCode))
                                        },
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.ContentCopy,
                                            contentDescription = "Salin kode undangan",
                                            tint = TextPrimary,
                                        )
                                    }
                                    if (uiState.isCurrentUserAdmin) {
                                        IconButton(onClick = viewModel::regenerateInviteCode) {
                                            Icon(
                                                imageVector = Icons.Outlined.Refresh,
                                                contentDescription = "Buat kode undangan baru",
                                                tint = AccentCrimson,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = "Anggota & Motor (${crewDetails.members.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                    }

                    items(crewDetails.members, key = { "member_${it.id}" }) { member ->
                        val color = MapColors.Vehicles[
                            member.vehicleColorIndex.coerceAtLeast(0) % MapColors.Vehicles.size,
                        ]
                        DawnRideCard(nested = true, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .background(color, CircleShape),
                                    )
                                    Column {
                                        Text(
                                            text = member.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = TextPrimary,
                                        )
                                        Text(
                                            text = member.vehicleName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary,
                                        )
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    DawnRideBadge(
                                        text = member.role.label(),
                                        highlighted = member.role.name == "ADMIN",
                                    )
                                    if (uiState.isCurrentUserAdmin &&
                                        uiState.entitlement.canCreateCrew &&
                                        member.riderId != uiState.rider.id
                                    ) {
                                        IconButton(onClick = { viewModel.removeMember(member.riderId) }) {
                                            Icon(
                                                imageVector = Icons.Outlined.DeleteOutline,
                                                contentDescription = "Keluarkan anggota",
                                                tint = ErrorCoral,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Rute Favorit Crew (${crewDetails.favoriteRoutes.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                            )
                            DawnRideSecondaryButton(
                                text = "Rute",
                                onClick = { showAddFavoriteDialog = true },
                                leadingContent = {
                                    Icon(
                                        imageVector = Icons.Outlined.Add,
                                        contentDescription = null,
                                        modifier = Modifier
                                            .padding(end = 4.dp)
                                            .size(16.dp),
                                    )
                                },
                            )
                        }
                    }

                    if (crewDetails.favoriteRoutes.isEmpty()) {
                        item {
                            DawnRideEmptyState(message = "Belum ada rute favorit di Crew ini.")
                        }
                    } else {
                        items(crewDetails.favoriteRoutes, key = { "favorite_route_${it.id}" }) { route ->
                            DawnRideCard(nested = true, modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Route,
                                            contentDescription = null,
                                            tint = AccentCrimson,
                                        )
                                        Column {
                                            Text(
                                                text = route.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = TextPrimary,
                                            )
                                            Text(
                                                text = RouteComparator.formatDistanceKm(route.distanceMeters),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextSecondary,
                                            )
                                        }
                                    }
                                    if (route.openMapId != null) {
                                        DawnRideBadge(text = "Open Map")
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = "Dawn Call Crew (${uiState.dawnCalls.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                    }

                    if (uiState.dawnCalls.isEmpty()) {
                        item {
                            DawnRideEmptyState(message = "Belum ada agenda Dawn Call pada Crew ini.")
                        }
                    } else {
                        items(uiState.dawnCalls, key = { "dawn_call_${it.dawnCall.id}" }) { callWithRsvps ->
                            DawnCallSummaryCard(
                                callWithRsvps = callWithRsvps,
                                onClick = { onOpenDawnCallDetail(callWithRsvps.dawnCall.id) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddFavoriteDialog) {
        AddFavoriteRouteDialog(
            uiState = uiState,
            onDismiss = { showAddFavoriteDialog = false },
            onConfirm = { title, sourceRideId, openMapId ->
                showAddFavoriteDialog = false
                viewModel.addFavoriteRoute(title, sourceRideId, openMapId)
            },
        )
    }
}

private enum class FavoriteRouteSource {
    PURCHASED_OPEN_MAPS,
    MY_RIDES,
}

private data class FavoriteRouteChoice(
    val chipLabel: String,
    val suggestedTitle: String,
    val sourceRideId: Long?,
    val openMapId: Long?,
    val testTag: String,
)

@Composable
internal fun AddFavoriteRouteDialog(
    uiState: CrewDetailUiState,
    onDismiss: () -> Unit,
    onConfirm: (String, Long?, Long?) -> Unit,
) {
    var activeSource by remember(uiState.purchasedOpenMaps.isNotEmpty()) {
        mutableStateOf(
            if (uiState.purchasedOpenMaps.isNotEmpty()) {
                FavoriteRouteSource.PURCHASED_OPEN_MAPS
            } else {
                FavoriteRouteSource.MY_RIDES
            },
        )
    }

    val purchasedChoices = remember(uiState.purchasedOpenMaps, uiState.purchasedMapIds) {
        uiState.purchasedOpenMaps.map { map ->
            val ownership = if (map.openMap.id in uiState.purchasedMapIds) "Dibeli" else "Milik Saya"
            FavoriteRouteChoice(
                chipLabel = "${map.openMap.title} ($ownership)",
                suggestedTitle = map.openMap.title,
                sourceRideId = map.openMap.sourceRideId,
                openMapId = map.openMap.id,
                testTag = "favorite_choice_openmap_${map.openMap.id}",
            )
        }
    }

    val rideChoices = remember(uiState.availableRides) {
        uiState.availableRides.map { ride ->
            val km = RouteComparator.formatDistanceKm(
                RouteComparator.calculateTotalDistanceMeters(ride.points),
            )
            FavoriteRouteChoice(
                chipLabel = "${ride.ride.vehicleName} • $km",
                suggestedTitle = "${ride.ride.vehicleName} ($km)",
                sourceRideId = ride.ride.id,
                openMapId = null,
                testTag = "favorite_choice_ride_${ride.ride.id}",
            )
        }
    }

    val currentChoices = if (activeSource == FavoriteRouteSource.PURCHASED_OPEN_MAPS) {
        purchasedChoices
    } else {
        rideChoices
    }

    var selectedIdx by remember(activeSource) { mutableIntStateOf(0) }
    val safeSelectedIdx = selectedIdx.coerceIn(0, (currentChoices.size - 1).coerceAtLeast(0))
    val chosen = currentChoices.getOrNull(safeSelectedIdx)

    var lastAutoTitle by remember {
        mutableStateOf(
            purchasedChoices.firstOrNull()?.suggestedTitle ?: "",
        )
    }
    var title by remember {
        mutableStateOf(
            purchasedChoices.firstOrNull()?.suggestedTitle ?: "",
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceGraphite,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = { Text("Tambah Rute Favorit") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Nama Rute Favorit") },
                    placeholder = { Text("Contoh: Jalur Punclut Pagi") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("favorite_route_title_input"),
                )

                Text(
                    text = "Sumber Rute",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = activeSource == FavoriteRouteSource.PURCHASED_OPEN_MAPS,
                        onClick = {
                            activeSource = FavoriteRouteSource.PURCHASED_OPEN_MAPS
                            selectedIdx = 0
                            val firstSuggested = purchasedChoices.firstOrNull()?.suggestedTitle
                            if (firstSuggested != null && (title.isBlank() || title == lastAutoTitle)) {
                                title = firstSuggested
                                lastAutoTitle = firstSuggested
                            }
                        },
                        label = { Text("Rute Dibeli (${purchasedChoices.size})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentCrimson,
                            selectedLabelColor = TextPrimary,
                        ),
                        modifier = Modifier.testTag("favorite_source_purchased"),
                    )
                    FilterChip(
                        selected = activeSource == FavoriteRouteSource.MY_RIDES,
                        onClick = {
                            activeSource = FavoriteRouteSource.MY_RIDES
                            selectedIdx = 0
                            val firstSuggested = rideChoices.firstOrNull()?.suggestedTitle
                            if (firstSuggested != null && (title.isBlank() || title == lastAutoTitle)) {
                                title = firstSuggested
                                lastAutoTitle = firstSuggested
                            }
                        },
                        label = { Text("Riwayat Saya (${rideChoices.size})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentCrimson,
                            selectedLabelColor = TextPrimary,
                        ),
                        modifier = Modifier.testTag("favorite_source_rides"),
                    )
                }

                if (currentChoices.isEmpty()) {
                    Text(
                        text = if (activeSource == FavoriteRouteSource.PURCHASED_OPEN_MAPS) {
                            "Belum ada rute Open Map yang dibeli. Beli rute di menu Rides > Open Maps."
                        } else {
                            "Belum ada riwayat perjalanan di My Rides."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                } else {
                    currentChoices.forEachIndexed { idx, choice ->
                        FilterChip(
                            selected = safeSelectedIdx == idx,
                            onClick = {
                                selectedIdx = idx
                                if (title.isBlank() || title == lastAutoTitle) {
                                    title = choice.suggestedTitle
                                    lastAutoTitle = choice.suggestedTitle
                                }
                            },
                            label = { Text(choice.chipLabel) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AccentCrimson,
                                selectedLabelColor = TextPrimary,
                            ),
                            modifier = Modifier.testTag(choice.testTag),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(title, chosen?.sourceRideId, chosen?.openMapId) },
                enabled = title.trim().isNotEmpty(),
                modifier = Modifier.testTag("favorite_route_save_button"),
            ) {
                Text("Simpan", color = AccentCrimson)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = TextSecondary)
            }
        },
    )
}
