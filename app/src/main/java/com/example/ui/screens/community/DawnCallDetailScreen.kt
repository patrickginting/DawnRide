package com.example.ui.screens.community

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.TwoWheeler
import androidx.compose.material.icons.outlined.Verified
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.example.data.local.entity.RoadConditionTag
import com.example.data.local.entity.RouteHintEntity
import com.example.data.local.entity.RsvpStatus
import com.example.domain.RouteComparator
import com.example.ui.components.DawnRideBadge
import com.example.ui.components.DawnRideCard
import com.example.ui.components.DawnRideEmptyState
import com.example.ui.components.DawnRideLoadingSkeleton
import com.example.ui.components.DawnRideMapView
import com.example.ui.components.DawnRidePrimaryButton
import com.example.ui.components.DawnRideSecondaryButton
import com.example.ui.components.ivoryFocusRing
import com.example.ui.theme.AccentCrimson
import com.example.ui.theme.BackgroundObsidian
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.MapColors
import com.example.ui.theme.NestedCardShape
import com.example.ui.theme.PrimaryActionButtonShape
import com.example.ui.theme.PrimaryCardShape
import com.example.ui.theme.SurfaceGraphite
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DawnCallDetailScreen(
    dawnCallId: Long,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val app = context.applicationContext as DawnRideApplication
    val viewModel: DawnCallDetailViewModel = viewModel(
        key = "dawn_call_detail_$dawnCallId",
        factory = DawnCallDetailViewModel.Factory(app.container, dawnCallId),
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val isOffline = remember(context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeNetwork = cm?.activeNetwork
        val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
        caps == null || !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    var selectedVehicleId by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(uiState.vehicles, uiState.myRsvp) {
        if (selectedVehicleId == null) {
            selectedVehicleId = uiState.myRsvp?.vehicleId
                ?: uiState.vehicles.firstOrNull { it.isActive }?.id
                ?: uiState.vehicles.firstOrNull()?.id
        }
    }

    var rating by remember { mutableIntStateOf(5) }
    var roadCondition by remember { mutableStateOf(RoadConditionTag.SMOOTH) }
    var comment by remember { mutableStateOf("") }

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
                        .testTag("dawn_call_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                        tint = TextPrimary,
                    )
                }
                Text(
                    text = uiState.dawnCallWithRsvps?.dawnCall?.title
                        ?: stringResource(R.string.screen_title_dawn_call_detail),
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
                        TextButton(onClick = viewModel::clearFeedback) {
                            Text("Tutup", color = TextSecondary)
                        }
                    }
                }
            }

            val callWithRsvps = uiState.dawnCallWithRsvps
            if (callWithRsvps == null) {
                DawnRideLoadingSkeleton(modifier = Modifier.padding(16.dp))
            } else {
                val call = callWithRsvps.dawnCall
                val meetingHint = remember(call) {
                    listOf(
                        RouteHintEntity(
                            openMapId = call.openMapId ?: 0L,
                            latitude = call.meetingLat,
                            longitude = call.meetingLon,
                            hintText = "Titik Kumpul: ${call.meetingPointName}",
                            orderIndex = 0,
                        ),
                    )
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Offline-first Map preview of route & meeting point
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(210.dp)
                                .clip(PrimaryCardShape),
                        ) {
                            DawnRideMapView(
                                historicalRides = listOfNotNull(uiState.referenceRide),
                                livePoints = emptyList(),
                                planTier = uiState.entitlement.effectivePlan,
                                isOffline = isOffline,
                                hasOfflineMap = uiState.entitlement.canUseOfflineMaps,
                                focusedRide = uiState.referenceRide,
                                hints = meetingHint,
                                interactive = true,
                                modifier = Modifier.fillMaxSize(),
                            )
                            DawnRideBadge(
                                text = "Tersimpan Offline",
                                highlighted = true,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(10.dp),
                            )
                        }
                    }

                    // Schedule & Meeting point details
                    item {
                        DawnRideCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = call.routeTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                    modifier = Modifier.weight(1f),
                                )
                                DawnRideBadge(
                                    text = "${uiState.goingRsvps.size} / ${call.quota} Peserta",
                                    highlighted = !uiState.isQuotaFullForUser,
                                )
                            }
                            Text(
                                text = "Berangkat: ${formatCommunityDateTime(call.departureAtMillis)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LocationOn,
                                    contentDescription = null,
                                    tint = AccentCrimson,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "${call.meetingPointName} (${String.format(Locale.US, "%.4f, %.4f", call.meetingLat, call.meetingLon)})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                )
                            }
                            DawnRideBadge(text = call.recurrenceRule.label())
                        }
                    }

                    // RSVP + Garage Motorcycle selection
                    item {
                        DawnRideCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Konfirmasi Kehadiran (RSVP) & Pilih Motor Garage",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                            )

                            if (uiState.vehicles.isEmpty()) {
                                Text(
                                    text = "Garage Anda masih kosong. Tambahkan motor di menu Garage terlebih dahulu untuk RSVP.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ErrorCoral,
                                )
                            } else {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    uiState.vehicles.forEach { vehicle ->
                                        FilterChip(
                                            selected = selectedVehicleId == vehicle.id,
                                            onClick = { selectedVehicleId = vehicle.id },
                                            label = { Text(vehicle.name) },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Outlined.TwoWheeler,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = AccentCrimson,
                                                selectedLabelColor = TextPrimary,
                                            ),
                                        )
                                    }
                                }
                            }

                            if (uiState.isQuotaFullForUser) {
                                Text(
                                    text = "Kuota peserta sudah penuh (${uiState.goingRsvps.size}/${call.quota}).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ErrorCoral,
                                    modifier = Modifier.testTag("rsvp_quota_full_text"),
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                val alreadyGoing = uiState.myRsvp?.status == RsvpStatus.GOING
                                DawnRidePrimaryButton(
                                    text = when {
                                        uiState.isQuotaFullForUser -> "Kuota Penuh"
                                        alreadyGoing -> "Perbarui Motor"
                                        else -> "Ikut (RSVP GOING)"
                                    },
                                    enabled = !uiState.isQuotaFullForUser && uiState.vehicles.isNotEmpty(),
                                    onClick = {
                                        viewModel.submitRsvp(selectedVehicleId, RsvpStatus.GOING)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("rsvp_going_button"),
                                )
                                if (alreadyGoing) {
                                    DawnRideSecondaryButton(
                                        text = "Batal Ikut",
                                        onClick = {
                                            viewModel.submitRsvp(selectedVehicleId, RsvpStatus.CANCELLED)
                                        },
                                        borderColor = ErrorCoral,
                                        modifier = Modifier.testTag("rsvp_cancel_button"),
                                    )
                                }
                            }
                        }
                    }

                    // Participant & Motorcycle Summary
                    item {
                        DawnRideCard(nested = true, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Rekap Peserta & Jenis Motor (${uiState.goingRsvps.size} Rider)",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                            )
                            if (uiState.vehicleBreakdown.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    uiState.vehicleBreakdown.forEach { item ->
                                        DawnRideBadge(text = "${item.vehicleName} × ${item.count}")
                                    }
                                }
                            }
                            if (uiState.goingRsvps.isEmpty()) {
                                Text(
                                    text = "Belum ada peserta yang mengonfirmasi hadir.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                )
                            } else {
                                uiState.goingRsvps.forEach { rsvp ->
                                    val dotColor = MapColors.Vehicles[
                                        rsvp.vehicleColorIndex.coerceAtLeast(0) % MapColors.Vehicles.size,
                                    ]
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
                                                    .background(dotColor, CircleShape),
                                            )
                                            Text(
                                                text = rsvp.riderName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = TextPrimary,
                                            )
                                        }
                                        Text(
                                            text = rsvp.vehicleName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // GPS-Verified Route Review Section
                    item {
                        DawnRideCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Verified,
                                    contentDescription = null,
                                    tint = AccentCrimson,
                                )
                                Text(
                                    text = "Ulasan Rute Terverifikasi GPS (Min. 70%)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                )
                            }
                            Text(
                                text = "Pilih rekaman perjalanan GPS Anda untuk dicocokkan dengan rute acuan ini.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )

                            if (uiState.myRides.isEmpty()) {
                                Text(
                                    text = "Belum ada rekaman perjalanan di My Rides untuk diverifikasi.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                )
                            } else {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    uiState.myRides.take(6).forEach { rideWithPoints ->
                                        val km = RouteComparator.formatDistanceKm(
                                            RouteComparator.calculateTotalDistanceMeters(rideWithPoints.points),
                                        )
                                        FilterChip(
                                            selected = uiState.selectedRideIdForReview == rideWithPoints.ride.id,
                                            onClick = { viewModel.selectRideAndVerify(rideWithPoints.ride.id) },
                                            label = { Text("${rideWithPoints.ride.vehicleName} • $km") },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = AccentCrimson,
                                                selectedLabelColor = TextPrimary,
                                            ),
                                        )
                                    }
                                }
                            }

                            uiState.verificationResult?.let { result ->
                                val pct = result.matchPercent.toInt()
                                if (result.isVerifiedFinisher) {
                                    DawnRideBadge(
                                        text = "Verified Finisher • Kecocokan $pct%",
                                        highlighted = true,
                                    )
                                    Text("Rating", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        (1..5).forEach { star ->
                                            IconButton(onClick = { rating = star }) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Star,
                                                    contentDescription = "$star bintang",
                                                    tint = if (star <= rating) AccentCrimson else TextSecondary,
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = "Kondisi Jalan",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextPrimary,
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        RoadConditionTag.entries.forEach { tag ->
                                            FilterChip(
                                                selected = roadCondition == tag,
                                                onClick = { roadCondition = tag },
                                                label = { Text(tag.label()) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = AccentCrimson,
                                                    selectedLabelColor = TextPrimary,
                                                ),
                                            )
                                        }
                                    }
                                    OutlinedTextField(
                                        value = comment,
                                        onValueChange = { comment = it },
                                        label = { Text("Komentar & Info Kondisi Jalan") },
                                        placeholder = { Text("Ceritakan kondisi aspal, lalu lintas, atau cuaca...") },
                                        maxLines = 3,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    DawnRidePrimaryButton(
                                        text = "Kirim Ulasan Verified",
                                        enabled = comment.trim().isNotEmpty(),
                                        onClick = {
                                            viewModel.submitVerifiedReview(rating, comment, roadCondition) {
                                                comment = ""
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                } else {
                                    Surface(
                                        shape = NestedCardShape,
                                        color = BackgroundObsidian,
                                        border = BorderStroke(1.dp, ErrorCoral),
                                    ) {
                                        Text(
                                            text = "Kecocokan GPS $pct% (${result.matchedReferencePoints}/${result.totalReferencePoints} titik). Minimal 70% untuk status Verified Finisher dan membuka form ulasan.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ErrorCoral,
                                            modifier = Modifier.padding(12.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = "Ulasan Terverifikasi (${uiState.reviews.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                    }

                    if (uiState.reviews.isEmpty()) {
                        item {
                            DawnRideEmptyState(message = "Belum ada ulasan Verified Finisher untuk Dawn Call ini.")
                        }
                    } else {
                        items(uiState.reviews, key = { it.id }) { review ->
                            RouteReviewCard(review = review)
                        }
                    }
                }
            }
        }
    }
}
