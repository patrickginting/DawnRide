package com.example.ui.screens.openmaps

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.entity.OpenMapWithHints
import com.example.data.local.entity.RideWithPoints
import com.example.data.local.entity.RouteAttemptEntity
import com.example.domain.RouteComparator
import com.example.ui.components.RideShareCardData
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

sealed interface PurchasedMapContentState {
    data object Loading : PurchasedMapContentState
    data object Empty : PurchasedMapContentState
    data class Error(val message: String) : PurchasedMapContentState
    data class Ready(
        val openMapWithHints: OpenMapWithHints,
        val routeRide: RideWithPoints?,
    ) : PurchasedMapContentState
}

sealed interface LeaderboardState {
    data object Loading : LeaderboardState
    data object Empty : LeaderboardState
    data class Error(val message: String) : LeaderboardState
    data class Ready(
        val attempts: List<RouteAttemptEntity>,
        val currentRiderId: String,
        val currentRiderBest: RouteAttemptEntity?,
        val currentRiderRank: Int?,
    ) : LeaderboardState
}

data class PurchasedMapUiState(
    val contentState: PurchasedMapContentState = PurchasedMapContentState.Loading,
    val selectedHintId: Long? = null,
    val leaderboardState: LeaderboardState = LeaderboardState.Loading,
    val activeShareCard: RideShareCardData? = null,
)

class PurchasedMapViewModel(
    private val container: AppContainer,
    private val openMapId: Long,
) : ViewModel() {

    private val reloadTrigger = MutableStateFlow(0)
    private val selectedHintId = MutableStateFlow<Long?>(null)
    private val activeShareCard = MutableStateFlow<RideShareCardData?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val mapDataFlow = reloadTrigger.flatMapLatest {
        container.openMapRepository.observeOpenMap(openMapId)
            .flatMapLatest { mapWithHints ->
                flow {
                    if (mapWithHints == null) {
                        emit(PurchasedMapContentState.Empty)
                    } else {
                        val ride = container.rideRepository
                            .getRideWithPoints(mapWithHints.openMap.sourceRideId)
                        emit(
                            PurchasedMapContentState.Ready(
                                openMapWithHints = mapWithHints,
                                routeRide = ride,
                            ),
                        )
                    }
                }
            }
            .onStart { emit(PurchasedMapContentState.Loading) }
            .catch { emit(PurchasedMapContentState.Error("Could not load the map or its hints")) }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val leaderboardFlow = reloadTrigger.flatMapLatest {
        combine(
            container.openMapRepository.observeLeaderboard(openMapId),
            container.riderRepository.observeRider(),
        ) { attempts, rider ->
            if (attempts.isEmpty()) {
                LeaderboardState.Empty
            } else {
                val bestIndex = attempts.indexOfFirst { it.riderId == rider.id }
                val bestAttempt = if (bestIndex >= 0) attempts[bestIndex] else null
                val rank = if (bestIndex >= 0) bestIndex + 1 else null
                LeaderboardState.Ready(
                    attempts = attempts,
                    currentRiderId = rider.id,
                    currentRiderBest = bestAttempt,
                    currentRiderRank = rank,
                )
            }
        }
            .onStart { emit(LeaderboardState.Loading) }
            .catch { emit(LeaderboardState.Error("Gagal memuat leaderboard rute.")) }
    }

    val uiState: StateFlow<PurchasedMapUiState> = combine(
        mapDataFlow,
        selectedHintId,
        leaderboardFlow,
        activeShareCard,
    ) { content, hintId, leaderboard, shareCard ->
        PurchasedMapUiState(
            contentState = content,
            selectedHintId = hintId,
            leaderboardState = leaderboard,
            activeShareCard = shareCard,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PurchasedMapUiState(),
    )

    fun selectHint(hintId: Long) {
        selectedHintId.value = hintId
    }

    fun retryLoad() {
        reloadTrigger.value += 1
    }

    fun openShareCard() {
        val current = uiState.value
        val readyContent = current.contentState as? PurchasedMapContentState.Ready ?: return
        val openMap = readyContent.openMapWithHints.openMap
        val routeRide = readyContent.routeRide
        val points = routeRide?.points.orEmpty()

        val readyLeaderboard = current.leaderboardState as? LeaderboardState.Ready
        val bestAttempt = readyLeaderboard?.currentRiderBest
            ?: readyLeaderboard?.attempts?.firstOrNull()

        val fallbackDuration = routeRide?.ride?.let {
            RouteComparator.computeDurationMillis(it.startedAtMillis, it.endedAtMillis)
        } ?: 60_000L
        val fallbackDistance = RouteComparator.calculateTotalDistanceMeters(points)
        val fallbackAvgSpeed = RouteComparator.computeAvgSpeedKmh(fallbackDistance, fallbackDuration)

        val rank = when {
            readyLeaderboard?.currentRiderBest != null -> readyLeaderboard.currentRiderRank
            readyLeaderboard?.attempts?.isNotEmpty() == true -> 1
            else -> null
        }

        activeShareCard.value = RideShareCardData(
            rideId = bestAttempt?.rideId ?: openMap.sourceRideId,
            rideTitle = openMap.title,
            riderName = bestAttempt?.riderName ?: openMap.openerName,
            vehicleName = bestAttempt?.vehicleName ?: routeRide?.ride?.vehicleName ?: "DawnRide Bike",
            vehicleColorIndex = bestAttempt?.vehicleColorIndex ?: routeRide?.ride?.vehicleColorIndex ?: 0,
            points = points,
            durationMillis = bestAttempt?.durationMillis ?: fallbackDuration,
            distanceMeters = bestAttempt?.distanceMeters?.takeIf { it > 0.0 } ?: fallbackDistance,
            avgSpeedKmh = bestAttempt?.avgSpeedKmh?.takeIf { it > 0.0 } ?: fallbackAvgSpeed,
            hasNewRoads = routeRide?.ride?.hasNewRoads ?: false,
            openMapId = openMap.id,
            openMapCode = RouteComparator.formatOpenMapCode(openMap.id),
            openMapTitle = openMap.title,
            rank = rank,
            isVerifiedFinisher = bestAttempt?.isVerifiedFinisher ?: false,
        )
    }

    fun dismissShareCard() {
        activeShareCard.value = null
    }

    class Factory(
        private val container: AppContainer,
        private val openMapId: Long,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PurchasedMapViewModel(container, openMapId) as T
        }
    }
}

