package com.example.ui.screens.dashboard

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
import com.example.data.local.entity.PromotedOpenMapWithHints
import com.example.data.local.entity.RideEntity
import com.example.data.local.entity.RideWithPoints
import com.example.data.local.entity.VehicleEntity
import com.example.domain.PlanEntitlementResolver
import com.example.location.ActiveRideState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

enum class DashboardQuickFilter {
    ALL,
    LIVE_MAP,
    MY_RIDES,
    OPEN_MAPS,
    OFFLINE,
}

sealed interface DashboardRidesSectionState {
    data object Loading : DashboardRidesSectionState
    data object Empty : DashboardRidesSectionState
    data class Error(val message: String) : DashboardRidesSectionState
    data class Ready(val rides: List<RideEntity>) : DashboardRidesSectionState
}

data class DashboardOpenMapHighlight(
    val promotedMap: PromotedOpenMapWithHints,
    val isPurchased: Boolean,
)

sealed interface DashboardOpenMapsSectionState {
    data object Loading : DashboardOpenMapsSectionState
    data object Empty : DashboardOpenMapsSectionState
    data class Error(val message: String) : DashboardOpenMapsSectionState
    data class Ready(val items: List<DashboardOpenMapHighlight>) : DashboardOpenMapsSectionState
}

data class DashboardUiState(
    val searchQuery: String = "",
    val selectedFilter: DashboardQuickFilter = DashboardQuickFilter.ALL,
    val planTier: PlanTier = PlanTier.FREE,
    val activeVehicle: VehicleEntity? = null,
    val liveState: ActiveRideState = ActiveRideState(),
    val historicalRidesForMap: List<RideWithPoints> = emptyList(),
    val isOffline: Boolean = false,
    val hasDownloadedOfflineRegion: Boolean = false,
    val downloadedOfflineCount: Int = 0,
    val ridesSection: DashboardRidesSectionState = DashboardRidesSectionState.Loading,
    val openMapsSection: DashboardOpenMapsSectionState = DashboardOpenMapsSectionState.Loading,
)

class DashboardViewModel(
    private val appContext: Context,
    private val container: AppContainer,
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedFilter = MutableStateFlow(DashboardQuickFilter.ALL)
    private val reloadTrigger = MutableStateFlow(0)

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

        awaitClose { cm.unregisterNetworkCallback(callback) }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val ridesWithPointsFlow: Flow<List<RideWithPoints>> = container.riderRepository
        .observeRider()
        .flatMapLatest { rider ->
            val entitlement = PlanEntitlementResolver.resolve(rider)
            container.rideRepository.observeRidesWithPoints(plan = entitlement.effectivePlan)
        }
        .catch { emit(emptyList()) }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val ridesSectionFlow: Flow<DashboardRidesSectionState> = combine(
        container.riderRepository.observeRider(),
        reloadTrigger,
        searchQuery,
    ) { rider, _, query -> rider to query }
        .flatMapLatest { (rider, query) ->
            val entitlement = PlanEntitlementResolver.resolve(rider)
            container.rideRepository.observeRides(plan = entitlement.effectivePlan)
                .map<List<RideEntity>, DashboardRidesSectionState> { rides ->
                    val filtered = if (query.isBlank()) {
                        rides
                    } else {
                        val needle = query.trim().lowercase()
                        rides.filter { it.vehicleName.lowercase().contains(needle) }
                    }
                    if (filtered.isEmpty()) {
                        DashboardRidesSectionState.Empty
                    } else {
                        DashboardRidesSectionState.Ready(filtered.take(3))
                    }
                }
                .onStart { emit(DashboardRidesSectionState.Loading) }
                .catch { emit(DashboardRidesSectionState.Error("Could not load recent rides")) }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val openMapsSectionFlow: Flow<DashboardOpenMapsSectionState> = combine(
        reloadTrigger,
        searchQuery,
    ) { _, query -> query }
        .flatMapLatest { query ->
            combine(
                container.openMapRepository.observePromotedOpenMaps(),
                container.openMapRepository.observePurchasedMapIds(),
            ) { maps, purchasedIds ->
                val filtered = if (query.isBlank()) {
                    maps
                } else {
                    val needle = query.trim().lowercase()
                    maps.filter {
                        it.row.openMap.title.lowercase().contains(needle) ||
                            it.row.openMap.openerName.lowercase().contains(needle)
                    }
                }
                if (filtered.isEmpty()) {
                    DashboardOpenMapsSectionState.Empty
                } else {
                    DashboardOpenMapsSectionState.Ready(
                        items = filtered.take(3).map { item ->
                            DashboardOpenMapHighlight(
                                promotedMap = item,
                                isPurchased = item.row.openMap.id in purchasedIds,
                            )
                        },
                    )
                }
            }
                .onStart { emit(DashboardOpenMapsSectionState.Loading) }
                .catch { emit(DashboardOpenMapsSectionState.Error("Could not load Open Maps")) }
        }

    private val baseDataFlow = combine(
        container.riderRepository.observeRider(),
        container.vehicleRepository.observeVehicles(),
        ridesWithPointsFlow,
        container.trackingStateHolder.state,
        container.offlineMapRepository.observeRegions(),
    ) { rider, vehicles, ridesWithPoints, liveState, offlineRegions ->
        val entitlement = PlanEntitlementResolver.resolve(rider)
        val downloadedCount = offlineRegions.count { it.status == OfflineRegionStatus.DOWNLOADED }
        BaseSnapshot(
            planTier = entitlement.effectivePlan,
            activeVehicle = vehicles.firstOrNull { it.isActive } ?: vehicles.firstOrNull(),
            historicalRidesForMap = ridesWithPoints,
            liveState = liveState,
            hasDownloadedOfflineRegion = entitlement.canUseOfflineMaps && downloadedCount > 0,
            downloadedOfflineCount = downloadedCount,
        )
    }

    val uiState: StateFlow<DashboardUiState> = combine(
        baseDataFlow,
        isOfflineFlow,
        searchQuery,
        selectedFilter,
        combine(ridesSectionFlow, openMapsSectionFlow) { r, o -> r to o },
    ) { base, offline, query, filter, (ridesSec, openMapsSec) ->
        DashboardUiState(
            searchQuery = query,
            selectedFilter = filter,
            planTier = base.planTier,
            activeVehicle = base.activeVehicle,
            liveState = base.liveState,
            historicalRidesForMap = base.historicalRidesForMap,
            isOffline = offline,
            hasDownloadedOfflineRegion = base.hasDownloadedOfflineRegion,
            downloadedOfflineCount = base.downloadedOfflineCount,
            ridesSection = ridesSec,
            openMapsSection = openMapsSec,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DashboardUiState(),
    )

    fun onSearchQueryChange(value: String) {
        searchQuery.value = value
    }

    fun selectFilter(filter: DashboardQuickFilter) {
        selectedFilter.value = filter
    }

    fun retryLoad() {
        reloadTrigger.value += 1
    }

    private data class BaseSnapshot(
        val planTier: PlanTier,
        val activeVehicle: VehicleEntity?,
        val historicalRidesForMap: List<RideWithPoints>,
        val liveState: ActiveRideState,
        val hasDownloadedOfflineRegion: Boolean,
        val downloadedOfflineCount: Int,
    )

    class Factory(
        private val appContext: Context,
        private val container: AppContainer,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DashboardViewModel(appContext, container) as T
        }
    }
}
