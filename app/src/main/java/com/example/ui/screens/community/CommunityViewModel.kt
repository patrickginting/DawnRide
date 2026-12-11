package com.example.ui.screens.community

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.entity.CrewWithDetails
import com.example.data.local.entity.DawnCallWithRsvps
import com.example.data.local.entity.OpenMapWithHints
import com.example.data.local.entity.PlanTier
import com.example.data.local.entity.RecurrenceRule
import com.example.data.local.entity.RideWithPoints
import com.example.data.local.entity.RiderEntity
import com.example.data.local.entity.RouteReviewEntity
import com.example.data.local.entity.VehicleEntity
import com.example.data.repository.CreateCrewResult
import com.example.data.repository.CreateDawnCallResult
import com.example.data.repository.JoinCrewResult
import com.example.domain.PlanEntitlement
import com.example.domain.PlanEntitlementResolver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class CommunityTab {
    CREW,
    DAWN_CALL,
    REVIEWS,
}

data class CommunityFeedback(
    val message: String,
    val isError: Boolean = false,
    val showUpgradeAction: Boolean = false,
)

data class CommunityUiState(
    val rider: RiderEntity = RiderEntity(id = "local_rider", displayName = "Rider"),
    val entitlement: PlanEntitlement = PlanEntitlementResolver.resolve(rider),
    val joinedCrews: List<CrewWithDetails> = emptyList(),
    val discoverCrews: List<CrewWithDetails> = emptyList(),
    val visibleDawnCalls: List<DawnCallWithRsvps> = emptyList(),
    val hiddenArchiveCount: Int = 0,
    val reviews: List<RouteReviewEntity> = emptyList(),
    val vehicles: List<VehicleEntity> = emptyList(),
    val availableRides: List<RideWithPoints> = emptyList(),
    val purchasedOpenMaps: List<OpenMapWithHints> = emptyList(),
    val purchasedMapIds: Set<Long> = emptySet(),
    val pendingSyncCount: Int = 0,
    val feedback: CommunityFeedback? = null,
)

private data class CommunityBaseData(
    val rider: RiderEntity,
    val joinedCrews: List<CrewWithDetails>,
    val allCrews: List<CrewWithDetails>,
    val joinedDawnCalls: List<DawnCallWithRsvps>,
    val reviews: List<RouteReviewEntity>,
)

class CommunityViewModel(
    private val container: AppContainer,
) : ViewModel() {

    private val feedbackState = MutableStateFlow<CommunityFeedback?>(null)

    init {
        viewModelScope.launch {
            container.communityRepository.ensureSeedData()
        }
    }

    private val firstBatch = combine(
        container.riderRepository.observeRider(),
        container.communityRepository.observeJoinedCrews(),
        container.communityRepository.observeAllCrews(),
        container.communityRepository.observeJoinedDawnCalls(),
        container.communityRepository.observeAllReviews(),
    ) { rider, joinedCrews, allCrews, joinedDawnCalls, reviews ->
        CommunityBaseData(
            rider = rider,
            joinedCrews = joinedCrews,
            allCrews = allCrews,
            joinedDawnCalls = joinedDawnCalls,
            reviews = reviews,
        )
    }

    private val secondBatch = combine(
        container.vehicleRepository.observeVehicles(),
        container.rideRepository.observeRidesWithPoints(PlanTier.PRO),
        container.openMapRepository.observeAllOpenMaps(),
        container.openMapRepository.observePurchasedMapIds(),
        container.communityRepository.observePendingSyncCount(),
    ) { vehicles, rides, openMaps, purchasedIds, pendingCount ->
        ExtraCommunityData(vehicles, rides, openMaps, purchasedIds, pendingCount)
    }

    val uiState: StateFlow<CommunityUiState> = combine(
        firstBatch,
        secondBatch,
        feedbackState,
    ) { base, extra, feedback ->
        val now = System.currentTimeMillis()
        val entitlement = PlanEntitlementResolver.resolve(base.rider, now)
        val joinedIds = base.joinedCrews.map { it.crew.id }.toSet()
        val discoverCrews = base.allCrews.filterNot { it.crew.id in joinedIds }
        val visibleCalls = base.joinedDawnCalls.filter {
            PlanEntitlementResolver.isDawnCallArchiveVisible(
                entitlement = entitlement,
                departureAtMillis = it.dawnCall.departureAtMillis,
                nowMillis = now,
            )
        }
        val hiddenCount = (base.joinedDawnCalls.size - visibleCalls.size).coerceAtLeast(0)
        val purchasedMaps = extra.openMaps
            .filter { it.openMap.id in extra.purchasedIds || it.openMap.openerRiderId == base.rider.id }
            .sortedByDescending { it.openMap.id in extra.purchasedIds }

        CommunityUiState(
            rider = base.rider,
            entitlement = entitlement,
            joinedCrews = base.joinedCrews,
            discoverCrews = discoverCrews,
            visibleDawnCalls = visibleCalls,
            hiddenArchiveCount = hiddenCount,
            reviews = base.reviews,
            vehicles = extra.vehicles,
            availableRides = extra.rides,
            purchasedOpenMaps = purchasedMaps,
            purchasedMapIds = extra.purchasedIds,
            pendingSyncCount = extra.pendingCount,
            feedback = feedback,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CommunityUiState(),
    )

    fun clearFeedback() {
        feedbackState.value = null
    }

    fun joinCrewByCode(inviteCode: String, onJoined: (Long) -> Unit = {}) {
        viewModelScope.launch {
            when (val result = container.communityRepository.joinCrewByCode(inviteCode)) {
                is JoinCrewResult.Success -> {
                    feedbackState.value = CommunityFeedback("Berhasil bergabung ke Crew.")
                    onJoined(result.crewId)
                }
                is JoinCrewResult.AlreadyMember -> {
                    feedbackState.value = CommunityFeedback("Anda sudah tergabung di Crew ini.")
                    onJoined(result.crewId)
                }
                JoinCrewResult.InvalidCode -> {
                    feedbackState.value = CommunityFeedback(
                        message = "Kode undangan tidak ditemukan.",
                        isError = true,
                    )
                }
                JoinCrewResult.FreeLimitReached -> {
                    feedbackState.value = CommunityFeedback(
                        message = "Paket FREE maksimal bergabung ke 1 Crew. Upgrade ke PRO untuk gabung lebih dari 1 Crew.",
                        isError = true,
                        showUpgradeAction = true,
                    )
                }
            }
        }
    }

    fun createCrew(name: String, description: String, onCreated: (Long) -> Unit = {}) {
        viewModelScope.launch {
            when (val result = container.communityRepository.createCrew(name, description)) {
                is CreateCrewResult.Success -> {
                    feedbackState.value = CommunityFeedback(
                        "Crew dibuat. Kode undangan: ${result.inviteCode}",
                    )
                    onCreated(result.crewId)
                }
                CreateCrewResult.ProRequired -> {
                    feedbackState.value = CommunityFeedback(
                        message = "Membuat dan mengelola Crew sendiri hanya tersedia di paket PRO.",
                        isError = true,
                        showUpgradeAction = true,
                    )
                }
                is CreateCrewResult.InvalidInput -> {
                    feedbackState.value = CommunityFeedback(result.message, isError = true)
                }
            }
        }
    }

    fun createDawnCall(
        crewId: Long,
        title: String,
        sourceRideId: Long?,
        openMapId: Long?,
        routeTitle: String,
        departureAtMillis: Long,
        meetingPointName: String,
        meetingLat: Double,
        meetingLon: Double,
        recurrenceRule: RecurrenceRule,
        onCreated: (Long) -> Unit = {},
    ) {
        viewModelScope.launch {
            when (
                val result = container.communityRepository.createDawnCall(
                    crewId = crewId,
                    title = title,
                    sourceRideId = sourceRideId,
                    openMapId = openMapId,
                    routeTitle = routeTitle,
                    departureAtMillis = departureAtMillis,
                    quota = 0,
                    meetingPointName = meetingPointName,
                    meetingLat = meetingLat,
                    meetingLon = meetingLon,
                    recurrenceRule = recurrenceRule,
                )
            ) {
                is CreateDawnCallResult.Success -> {
                    feedbackState.value = CommunityFeedback("Jadwal Dawn Call berhasil dibuat (tersedia offline).")
                    onCreated(result.dawnCallId)
                }
                CreateDawnCallResult.ProRequiredForRecurring -> {
                    feedbackState.value = CommunityFeedback(
                        message = "Jadwal Dawn Call berulang (rutin) hanya tersedia untuk paket PRO.",
                        isError = true,
                        showUpgradeAction = true,
                    )
                }
                is CreateDawnCallResult.InvalidInput -> {
                    feedbackState.value = CommunityFeedback(result.message, isError = true)
                }
            }
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            container.communityRepository.syncPendingChanges()
            feedbackState.value = CommunityFeedback("Data komunitas berhasil disinkronkan ke cloud.")
        }
    }

    private data class ExtraCommunityData(
        val vehicles: List<VehicleEntity>,
        val rides: List<RideWithPoints>,
        val openMaps: List<OpenMapWithHints>,
        val purchasedIds: Set<Long>,
        val pendingCount: Int,
    )

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CommunityViewModel(container) as T
        }
    }
}
