package com.example.ui.screens.community

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.entity.CrewRole
import com.example.data.local.entity.CrewWithDetails
import com.example.data.local.entity.DawnCallWithRsvps
import com.example.data.local.entity.OpenMapWithHints
import com.example.data.local.entity.PlanTier
import com.example.data.local.entity.RideWithPoints
import com.example.data.local.entity.RiderEntity
import com.example.data.repository.RegenerateCodeResult
import com.example.data.repository.RiderDefaults
import com.example.domain.PlanEntitlement
import com.example.domain.PlanEntitlementResolver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CrewDetailUiState(
    val rider: RiderEntity = RiderEntity(id = RiderDefaults.LOCAL_RIDER_ID, displayName = "Rider"),
    val entitlement: PlanEntitlement = PlanEntitlementResolver.resolve(rider),
    val crewDetails: CrewWithDetails? = null,
    val dawnCalls: List<DawnCallWithRsvps> = emptyList(),
    val availableRides: List<RideWithPoints> = emptyList(),
    val purchasedOpenMaps: List<OpenMapWithHints> = emptyList(),
    val purchasedMapIds: Set<Long> = emptySet(),
    val isCurrentUserAdmin: Boolean = false,
    val feedback: CommunityFeedback? = null,
)

class CrewDetailViewModel(
    private val container: AppContainer,
    private val crewId: Long,
) : ViewModel() {

    private val feedbackState = MutableStateFlow<CommunityFeedback?>(null)

    private val openMapsFlow = combine(
        container.openMapRepository.observeAllOpenMaps(),
        container.openMapRepository.observePurchasedMapIds(),
    ) { openMaps, purchasedIds ->
        openMaps to purchasedIds
    }

    private val baseFlow = combine(
        container.riderRepository.observeRider(),
        container.communityRepository.observeCrew(crewId),
        container.communityRepository.observeDawnCallsForCrew(crewId),
        container.rideRepository.observeRidesWithPoints(PlanTier.PRO),
        openMapsFlow,
    ) { rider, crewDetails, calls, rides, mapsPair ->
        BaseCrewData(rider, crewDetails, calls, rides, mapsPair.first, mapsPair.second)
    }

    val uiState: StateFlow<CrewDetailUiState> = combine(
        baseFlow,
        feedbackState,
    ) { base, feedback ->
        val now = System.currentTimeMillis()
        val entitlement = PlanEntitlementResolver.resolve(base.rider, now)
        val isAdmin = base.crewDetails?.members?.any {
            it.riderId == base.rider.id && it.role == CrewRole.ADMIN
        } == true
        val visibleCalls = base.calls.filter {
            PlanEntitlementResolver.isDawnCallArchiveVisible(entitlement, it.dawnCall.departureAtMillis, now)
        }
        val purchasedMaps = base.openMaps
            .filter { it.openMap.id in base.purchasedIds || it.openMap.openerRiderId == base.rider.id }
            .sortedByDescending { it.openMap.id in base.purchasedIds }
        CrewDetailUiState(
            rider = base.rider,
            entitlement = entitlement,
            crewDetails = base.crewDetails,
            dawnCalls = visibleCalls,
            availableRides = base.rides,
            purchasedOpenMaps = purchasedMaps,
            purchasedMapIds = base.purchasedIds,
            isCurrentUserAdmin = isAdmin,
            feedback = feedback,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CrewDetailUiState(),
    )

    fun clearFeedback() {
        feedbackState.value = null
    }

    fun regenerateInviteCode() {
        viewModelScope.launch {
            when (val result = container.communityRepository.regenerateInviteCode(crewId)) {
                is RegenerateCodeResult.Success -> {
                    feedbackState.value = CommunityFeedback("Kode undangan baru: ${result.newCode}")
                }
                RegenerateCodeResult.ProRequired -> {
                    feedbackState.value = CommunityFeedback(
                        message = "Kelola kode undangan Crew memerlukan paket PRO.",
                        isError = true,
                        showUpgradeAction = true,
                    )
                }
                RegenerateCodeResult.Unauthorized -> {
                    feedbackState.value = CommunityFeedback(
                        message = "Hanya Admin Crew yang dapat mengubah kode undangan.",
                        isError = true,
                    )
                }
            }
        }
    }

    fun removeMember(targetRiderId: String) {
        viewModelScope.launch {
            val removed = container.communityRepository.removeMember(crewId, targetRiderId)
            feedbackState.value = if (removed) {
                CommunityFeedback("Anggota dikeluarkan dari Crew.")
            } else {
                CommunityFeedback("Gagal mengeluarkan anggota (hanya Admin PRO).", isError = true)
            }
        }
    }

    fun addFavoriteRoute(title: String, sourceRideId: Long?, openMapId: Long?) {
        viewModelScope.launch {
            val ok = container.communityRepository.addFavoriteRoute(
                crewId = crewId,
                title = title,
                sourceRideId = sourceRideId,
                openMapId = openMapId,
            )
            feedbackState.value = if (ok) {
                CommunityFeedback("Rute favorit ditambahkan ke Crew.")
            } else {
                CommunityFeedback("Nama rute tidak boleh kosong.", isError = true)
            }
        }
    }

    private data class BaseCrewData(
        val rider: RiderEntity,
        val crewDetails: CrewWithDetails?,
        val calls: List<DawnCallWithRsvps>,
        val rides: List<RideWithPoints>,
        val openMaps: List<OpenMapWithHints>,
        val purchasedIds: Set<Long>,
    )

    class Factory(
        private val container: AppContainer,
        private val crewId: Long,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CrewDetailViewModel(container, crewId) as T
        }
    }
}
