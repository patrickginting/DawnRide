package com.example.ui.screens.map

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.entity.OfflineRegionStatus
import com.example.data.local.entity.PlanTier
import com.example.data.local.entity.RideWithPoints
import com.example.data.local.entity.TrackPointEntity
import com.example.data.local.entity.VehicleEntity
import com.example.location.ActiveRideState
import com.example.location.TrackingStateHolder
import com.example.location.TrackingStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

data class MapUiState(
    val planTier: PlanTier = PlanTier.FREE,
    val activeVehicle: VehicleEntity? = null,
    val vehicles: List<VehicleEntity> = emptyList(),
    val historicalRides: List<RideWithPoints> = emptyList(),
    val focusedRide: RideWithPoints? = null,
    val liveState: ActiveRideState = ActiveRideState(),
    val isOffline: Boolean = false,
    val hasDownloadedOfflineRegion: Boolean = false,
    val mapTileLoadFailed: Boolean = false,
    val permissionDenied: Boolean = false,
) {
    val livePoints: List<TrackPointEntity>
        get() = liveState.livePoints

    val isTracking: Boolean
        get() = liveState.status is TrackingStatus.AcquiringPosition ||
            liveState.status is TrackingStatus.Recording

    val isAcquiringPosition: Boolean
        get() = liveState.status is TrackingStatus.AcquiringPosition

    val hasAnyRides: Boolean
        get() = historicalRides.isNotEmpty() || livePoints.isNotEmpty()
}

class MapViewModel(
    private val appContext: Context,
    private val container: AppContainer,
    initialRideId: Long? = null,
) : ViewModel() {

    private val focusedRideId = MutableStateFlow(initialRideId)
    private val permissionDeniedFlow = MutableStateFlow(false)
    private val mapTileErrorFlow = MutableStateFlow(false)
    private val trackingStateHolder: TrackingStateHolder = container.trackingStateHolder

    @OptIn(ExperimentalCoroutinesApi::class)
    private val ridesFlow: Flow<List<RideWithPoints>> = container.riderRepository
        .observeRider()
        .flatMapLatest { rider ->
            container.rideRepository.observeRidesWithPoints(plan = rider.plan)
        }

    private val isOfflineFlow: Flow<Boolean> = callbackFlow {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

        fun checkOffline(): Boolean {
            val activeNetwork = cm.activeNetwork ?: return true
            val caps = cm.getNetworkCapabilities(activeNetwork) ?: return true
            return !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }

        trySend(checkOffline())

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(checkOffline())
            }

            override fun onLost(network: Network) {
                trySend(checkOffline())
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities,
            ) {
                trySend(checkOffline())
            }
        }

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        cm.registerNetworkCallback(request, callback)

        awaitClose {
            cm.unregisterNetworkCallback(callback)
        }
    }

    val uiState: StateFlow<MapUiState> = combine(
        container.riderRepository.observeRider(),
        container.vehicleRepository.observeVehicles(),
        ridesFlow,
        trackingStateHolder.state,
        combine(
            focusedRideId,
            permissionDeniedFlow,
            mapTileErrorFlow,
            isOfflineFlow,
            container.offlineMapRepository.observeRegions(),
        ) { focusedId, permDenied, tileError, offline, regions ->
            MapFlags(
                focusedRideId = focusedId,
                permissionDenied = permDenied,
                mapTileError = tileError,
                isOffline = offline,
                hasOfflineRegion = regions.any { it.status == OfflineRegionStatus.DOWNLOADED },
            )
        },
    ) { rider, vehicles, rides, live, flags ->
        val activeVehicle = vehicles.firstOrNull { it.isActive } ?: vehicles.firstOrNull()
        val focusedRide = flags.focusedRideId?.let { id ->
            rides.firstOrNull { it.ride.id == id }
        }
        MapUiState(
            planTier = rider.plan,
            activeVehicle = activeVehicle,
            vehicles = vehicles,
            historicalRides = rides,
            focusedRide = focusedRide,
            liveState = live,
            isOffline = flags.isOffline,
            hasDownloadedOfflineRegion = rider.plan == PlanTier.PRO && flags.hasOfflineRegion,
            mapTileLoadFailed = flags.mapTileError,
            permissionDenied = flags.permissionDenied,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MapUiState(),
    )

    fun setFocusedRideId(rideId: Long?) {
        focusedRideId.value = rideId
    }

    fun setPermissionDenied(denied: Boolean) {
        permissionDeniedFlow.value = denied
    }

    fun onMapTileLoadFailed() {
        mapTileErrorFlow.value = true
    }

    fun onMapTileLoaded() {
        mapTileErrorFlow.value = false
    }

    fun clearTrackingError() {
        if (trackingStateHolder.state.value.status is TrackingStatus.Error) {
            trackingStateHolder.resetToIdle()
        }
    }

    private data class MapFlags(
        val focusedRideId: Long?,
        val permissionDenied: Boolean,
        val mapTileError: Boolean,
        val isOffline: Boolean,
        val hasOfflineRegion: Boolean,
    )

    class Factory(
        private val appContext: Context,
        private val container: AppContainer,
        private val initialRideId: Long? = null,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MapViewModel(appContext, container, initialRideId) as T
        }
    }
}
