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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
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

                    items(crewDetails.members, key = { it.id }) { member ->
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
                                text = "+ Rute",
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
                        items(crewDetails.favoriteRoutes, key = { it.id }) { route ->
                            DawnRideCard(nested = true, modifier = Modifier.fillMaxWidth()) {
                                Row(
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
                        items(uiState.dawnCalls, key = { it.dawnCall.id }) { callWithRsvps ->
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

@Composable
private fun AddFavoriteRouteDialog(
    uiState: CrewDetailUiState,
    onDismiss: () -> Unit,
    onConfirm: (String, Long?, Long?) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var selectedIdx by remember { mutableIntStateOf(0) }

    val choices = remember(uiState.availableRides, uiState.availableOpenMaps) {
        val list = mutableListOf<Triple<String, Long?, Long?>>()
        uiState.availableRides.forEach { ride ->
            list += Triple("Riwayat: ${ride.ride.vehicleName}", ride.ride.id, null)
        }
        uiState.availableOpenMaps.forEach { map ->
            list += Triple("Open Map: ${map.openMap.title}", map.openMap.sourceRideId, map.openMap.id)
        }
        list
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceGraphite,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = { Text("Tambah Rute Favorit") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Nama Rute Favorit") },
                    placeholder = { Text("Contoh: Jalur Punclut Pagi") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                choices.take(4).forEachIndexed { idx, (label, _, _) ->
                    FilterChip(
                        selected = selectedIdx == idx,
                        onClick = { selectedIdx = idx },
                        label = { Text(label) },
                    )
                }
            }
        },
        confirmButton = {
            val chosen = choices.getOrNull(selectedIdx)
            TextButton(
                onClick = { onConfirm(title, chosen?.second, chosen?.third) },
                enabled = title.trim().isNotEmpty(),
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
