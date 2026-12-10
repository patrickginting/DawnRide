package com.example.ui.screens.community

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.entity.DawnCallRsvpEntity
import com.example.data.local.entity.DawnCallWithRsvps
import com.example.data.local.entity.PlanTier
import com.example.data.local.entity.RideWithPoints
import com.example.data.local.entity.RiderEntity
import com.example.data.local.entity.RoadConditionTag
import com.example.data.local.entity.RouteReviewEntity
import com.example.data.local.entity.RsvpStatus
import com.example.data.local.entity.VehicleEntity
import com.example.data.repository.RiderDefaults
import com.example.data.repository.RsvpResult
import com.example.data.repository.SubmitReviewResult
import com.example.domain.PlanEntitlement
import com.example.domain.PlanEntitlementResolver
import com.example.domain.RouteVerificationResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class VehicleBreakdownItem(
    val vehicleName: String,
    val count: Int,
)

data class DawnCallDetailUiState(
    val rider: RiderEntity = RiderEntity(id = RiderDefaults.LOCAL_RIDER_ID, displayName = "Rider"),
    val entitlement: PlanEntitlement = PlanEntitlementResolver.resolve(rider),
    val dawnCallWithRsvps: DawnCallWithRsvps? = null,
    val goingRsvps: List<DawnCallRsvpEntity> = emptyList(),
    val myRsvp: DawnCallRsvpEntity? = null,
    val isQuotaFullForUser: Boolean = false,
    val vehicleBreakdown: List<VehicleBreakdownItem> = emptyList(),
    val vehicles: List<VehicleEntity> = emptyList(),
    val myRides: List<RideWithPoints> = emptyList(),
    val referenceRide: RideWithPoints? = null,
    val reviews: List<RouteReviewEntity> = emptyList(),
    val selectedRideIdForReview: Long? = null,
    val verificationResult: RouteVerificationResult? = null,
    val feedback: CommunityFeedback? = null,
)

class DawnCallDetailViewModel(
    private val container: AppContainer,
    private val dawnCallId: Long,
) : ViewModel() {

    private val referenceRideState = MutableStateFlow<RideWithPoints?>(null)
    private val selectedRideIdState = MutableStateFlow<Long?>(null)
    private val verificationResultState = MutableStateFlow<RouteVerificationResult?>(null)
    private val feedbackState = MutableStateFlow<CommunityFeedback?>(null)

    private val dbBatch = combine(
        container.riderRepository.observeRider(),
        container.communityRepository.observeDawnCall(dawnCallId),
        container.vehicleRepository.observeVehicles(),
        container.rideRepository.observeRidesWithPoints(PlanTier.PRO),
        container.communityRepository.observeReviewsForDawnCall(dawnCallId),
    ) { rider, callWithRsvps, vehicles, rides, reviews ->
        if (callWithRsvps != null && referenceRideState.value == null) {
            viewModelScope.launch {
                referenceRideState.value =
                    container.communityRepository.getReferenceRideWithPoints(callWithRsvps.dawnCall)
            }
        }
        DbData(rider, callWithRsvps, vehicles, rides, reviews)
    }

    val uiState: StateFlow<DawnCallDetailUiState> = combine(
        dbBatch,
        referenceRideState,
        selectedRideIdState,
        verificationResultState,
        feedbackState,
    ) { db, refRide, selectedRideId, verification, feedback ->
        val entitlement = PlanEntitlementResolver.resolve(db.rider)
        val rsvps = db.callWithRsvps?.rsvps.orEmpty()
        val going = rsvps.filter { it.status == RsvpStatus.GOING }
        val myRsvp = rsvps.firstOrNull { it.riderId == db.rider.id }
        val quota = db.callWithRsvps?.dawnCall?.quota ?: 0
        val alreadyGoing = myRsvp?.status == RsvpStatus.GOING
        val isQuotaFull = !alreadyGoing && quota > 0 && going.size >= quota

        val breakdown = going
            .groupBy { it.vehicleName }
            .map { (name, list) -> VehicleBreakdownItem(vehicleName = name, count = list.size) }
            .sortedByDescending { it.count }

        DawnCallDetailUiState(
            rider = db.rider,
            entitlement = entitlement,
            dawnCallWithRsvps = db.callWithRsvps,
            goingRsvps = going,
            myRsvp = myRsvp,
            isQuotaFullForUser = isQuotaFull,
            vehicleBreakdown = breakdown,
            vehicles = db.vehicles,
            myRides = db.rides,
            referenceRide = refRide,
            reviews = db.reviews,
            selectedRideIdForReview = selectedRideId,
            verificationResult = verification,
            feedback = feedback,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DawnCallDetailUiState(),
    )

    fun clearFeedback() {
        feedbackState.value = null
    }

    fun submitRsvp(vehicleId: Long?, status: RsvpStatus) {
        viewModelScope.launch {
            when (val result = container.communityRepository.submitRsvp(dawnCallId, vehicleId, status)) {
                RsvpResult.Success -> {
                    feedbackState.value = CommunityFeedback(
                        if (status == RsvpStatus.GOING) {
                            "RSVP berhasil! Jadwal & titik kumpul tersimpan offline."
                        } else {
                            "RSVP dibatalkan."
                        },
                    )
                }
                is RsvpResult.QuotaFull -> {
                    feedbackState.value = CommunityFeedback(
                        message = "Kuota peserta penuh (${result.maxQuota} rider).",
                        isError = true,
                    )
                }
                RsvpResult.VehicleRequired -> {
                    feedbackState.value = CommunityFeedback(
                        message = "Tambahkan minimal 1 motor di Garage terlebih dahulu untuk RSVP.",
                        isError = true,
                    )
                }
                RsvpResult.DawnCallNotFound -> {
                    feedbackState.value = CommunityFeedback(
                        message = "Dawn Call tidak ditemukan.",
                        isError = true,
                    )
                }
            }
        }
    }

    fun selectRideAndVerify(recordedRideId: Long) {
        selectedRideIdState.value = recordedRideId
        viewModelScope.launch {
            verificationResultState.value =
                container.communityRepository.evaluateRideMatchForDawnCall(dawnCallId, recordedRideId)
        }
    }

    fun submitVerifiedReview(
        rating: Int,
        comment: String,
        roadCondition: RoadConditionTag,
        onSubmitted: () -> Unit = {},
    ) {
        val rideId = selectedRideIdState.value
        if (rideId == null) {
            feedbackState.value = CommunityFeedback(
                message = "Pilih rekaman GPS ride untuk diverifikasi terlebih dahulu.",
                isError = true,
            )
            return
        }
        viewModelScope.launch {
            when (
                val result = container.communityRepository.submitVerifiedReview(
                    dawnCallId = dawnCallId,
                    recordedRideId = rideId,
                    rating = rating,
                    comment = comment,
                    roadCondition = roadCondition,
                )
            ) {
                is SubmitReviewResult.Success -> {
                    feedbackState.value = CommunityFeedback(
                        "Ulasan Verified Finisher (${result.matchPercent.toInt()}%) berhasil disimpan.",
                    )
                    onSubmitted()
                }
                is SubmitReviewResult.NotVerified -> {
                    feedbackState.value = CommunityFeedback(
                        message = "Kecocokan GPS baru ${result.matchPercent.toInt()}% (minimal 70% untuk memberi ulasan).",
                        isError = true,
                    )
                }
                is SubmitReviewResult.InvalidInput -> {
                    feedbackState.value = CommunityFeedback(result.message, isError = true)
                }
            }
        }
    }

    private data class DbData(
        val rider: RiderEntity,
        val callWithRsvps: DawnCallWithRsvps?,
        val vehicles: List<VehicleEntity>,
        val rides: List<RideWithPoints>,
        val reviews: List<RouteReviewEntity>,
    )

    class Factory(
        private val container: AppContainer,
        private val dawnCallId: Long,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DawnCallDetailViewModel(container, dawnCallId) as T
        }
    }
}
