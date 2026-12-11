package com.example.ui.screens.rides

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.entity.BackupStatus
import com.example.data.local.entity.OfflineRegionStatus
import com.example.data.local.entity.PlanTier
import com.example.data.local.entity.PromotedOpenMapWithHints
import com.example.data.local.entity.RideEntity
import com.example.data.local.entity.RideWithPoints
import com.example.data.local.entity.TrackPointEntity
import com.example.data.local.entity.VehicleEntity
import com.example.data.worker.RideBackupWorker
import com.example.domain.PlanEntitlement
import com.example.domain.PlanEntitlementResolver
import com.example.domain.RouteComparator
import com.example.location.ActiveRideState
import com.example.location.PendingRideQuotaState
import com.example.location.TrackingStatus
import com.example.ui.components.RideShareCardData
import com.example.ui.navigation.RidesTab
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface RidesContentState {
    data object Loading : RidesContentState
    data object Empty : RidesContentState
    data class Error(val message: String) : RidesContentState
    data class Ready(val rides: List<RideEntity>) : RidesContentState
}

data class OpenMapListingItem(
    val promotedMap: PromotedOpenMapWithHints,
    val isPurchased: Boolean,
) {
    val isPromotedActive: Boolean
        get() = promotedMap.row.isPromotedActive

    val totalBuyerPays: Long
        get() = promotedMap.row.openMap.openerPriceAmount + promotedMap.row.openMap.appTaxAmount
}

sealed interface OpenMapsContentState {
    data object Loading : OpenMapsContentState
    data object Empty : OpenMapsContentState
    data class Error(val message: String) : OpenMapsContentState
    data class Ready(val items: List<OpenMapListingItem>) : OpenMapsContentState
}

data class RidesUiState(
    val selectedTab: RidesTab = RidesTab.LIVE_TRACK,
    val planTier: PlanTier = PlanTier.FREE,
    val entitlement: PlanEntitlement = PlanEntitlement(
        effectivePlan = PlanTier.FREE,
        isProActive = false,
        isDowngradedFromPro = false,
        maxVehicles = PlanEntitlementResolver.FREE_MAX_VEHICLES,
        maxSavedRides = PlanEntitlementResolver.FREE_MAX_SAVED_RIDES,
        canUseOfflineMaps = false,
        canUseCloudBackup = false,
        historyWindowDays = PlanEntitlementResolver.FREE_HISTORY_WINDOW_DAYS,
        promotionDiscountPercent = 0,
    ),
    val activeVehicle: VehicleEntity? = null,
    val vehicles: List<VehicleEntity> = emptyList(),
    val historicalRidesWithPoints: List<RideWithPoints> = emptyList(),
    val focusedRide: RideWithPoints? = null,
    val liveState: ActiveRideState = ActiveRideState(),
    val isOffline: Boolean = false,
    val hasDownloadedOfflineRegion: Boolean = false,
    val mapTileLoadFailed: Boolean = false,
    val permissionDenied: Boolean = false,
    val savedRideCount: Int = 0,
    val ridesContentState: RidesContentState = RidesContentState.Loading,
    val hasBackupFailure: Boolean = false,
    val isDeleteSelectionMode: Boolean = false,
    val selectedRideIdsForDeletion: Set<Long> = emptySet(),
    val pendingQuotaState: PendingRideQuotaState = PendingRideQuotaState(),
    val autoSavedPendingNotice: Boolean = false,
    val openMapsContentState: OpenMapsContentState = OpenMapsContentState.Loading,
    val pendingPurchase: OpenMapListingItem? = null,
    val isProcessingPayment: Boolean = false,
    val paymentError: String? = null,
    val activeShareCard: RideShareCardData? = null,
) {
    val livePoints: List<TrackPointEntity>
        get() = liveState.livePoints

    val isTracking: Boolean
        get() = liveState.isTracking

    val isAcquiringPosition: Boolean
        get() = liveState.status is TrackingStatus.AcquiringPosition

    val hasAnyRides: Boolean
        get() = historicalRidesWithPoints.isNotEmpty() || livePoints.isNotEmpty()
}

class RidesViewModel(
    private val appContext: Context,
    private val container: AppContainer,
    initialTab: RidesTab = RidesTab.LIVE_TRACK,
    initialRideId: Long? = null,
) : ViewModel() {

    private val selectedTab = MutableStateFlow(initialTab)
    private val focusedRideId = MutableStateFlow(initialRideId)
    private val permissionDeniedFlow = MutableStateFlow(false)
    private val mapTileErrorFlow = MutableStateFlow(false)
    private val reloadTrigger = MutableStateFlow(0)
    private val isDeleteSelectionMode = MutableStateFlow(false)
    private val selectedRideIdsForDeletion = MutableStateFlow<Set<Long>>(emptySet())
    private val autoSavedPendingNotice = MutableStateFlow(false)
    private val pendingPurchase = MutableStateFlow<OpenMapListingItem?>(null)
    private val isProcessingPayment = MutableStateFlow(false)
    private val paymentError = MutableStateFlow<String?>(null)
    private val activeShareCard = MutableStateFlow<RideShareCardData?>(null)

    private val trackingStateHolder = container.trackingStateHolder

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
    private val ridesSectionFlow: Flow<RidesContentState> = combine(
        container.riderRepository.observeRider(),
        reloadTrigger,
    ) { rider, _ -> rider }
        .flatMapLatest { rider ->
            val entitlement = PlanEntitlementResolver.resolve(rider)
            container.rideRepository.observeRides(plan = entitlement.effectivePlan)
                .map<List<RideEntity>, RidesContentState> { rides ->
                    if (rides.isEmpty()) RidesContentState.Empty else RidesContentState.Ready(rides)
                }
                .onStart { emit(RidesContentState.Loading) }
                .catch { emit(RidesContentState.Error("Could not load rides")) }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val openMapsSectionFlow: Flow<OpenMapsContentState> = reloadTrigger
        .flatMapLatest {
            combine(
                container.openMapRepository.observePromotedOpenMaps(),
                container.openMapRepository.observePurchasedMapIds(),
            ) { maps, purchasedIds ->
                if (maps.isEmpty()) {
                    OpenMapsContentState.Empty
                } else {
                    OpenMapsContentState.Ready(
                        items = maps.map { item ->
                            OpenMapListingItem(
                                promotedMap = item,
                                isPurchased = item.row.openMap.id in purchasedIds,
                            )
                        },
                    )
                }
            }
                .onStart { emit(OpenMapsContentState.Loading) }
                .catch { emit(OpenMapsContentState.Error("Could not load maps")) }
        }

    private val mapFlagsFlow = combine(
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
    }

    private val listMetaFlow = combine(
        ridesSectionFlow,
        openMapsSectionFlow,
        container.rideRepository.observeSavedRideCount(),
        isDeleteSelectionMode,
        selectedRideIdsForDeletion,
    ) { ridesState, openMapsState, savedCount, deleteMode, selectedIds ->
        ListMetaSnapshot(
            ridesContentState = ridesState,
            openMapsContentState = openMapsState,
            savedRideCount = savedCount,
            isDeleteSelectionMode = deleteMode,
            selectedRideIds = selectedIds,
        )
    }

    private val quotaAndPaymentFlow = combine(
        trackingStateHolder.pendingQuotaState,
        autoSavedPendingNotice,
        pendingPurchase,
        isProcessingPayment,
        paymentError,
    ) { quotaState, savedNotice, pendingBuy, paying, payErr ->
        QuotaAndPaymentSnapshot(
            pendingQuotaState = quotaState,
            autoSavedPendingNotice = savedNotice,
            pendingPurchase = pendingBuy,
            isProcessingPayment = paying,
            paymentError = payErr,
        )
    }

    private val coreRiderMapFlow = combine(
        selectedTab,
        container.riderRepository.observeRider(),
        container.vehicleRepository.observeVehicles(),
        ridesWithPointsFlow,
        trackingStateHolder.state,
    ) { tab, rider, vehicles, ridesWithPoints, liveState ->
        CoreSnapshot(
            selectedTab = tab,
            entitlement = PlanEntitlementResolver.resolve(rider),
            vehicles = vehicles,
            ridesWithPoints = ridesWithPoints,
            liveState = liveState,
        )
    }

    val uiState: StateFlow<RidesUiState> = combine(
        coreRiderMapFlow,
        mapFlagsFlow,
        listMetaFlow,
        quotaAndPaymentFlow,
        activeShareCard,
    ) { core, mapFlags, listMeta, qp, shareCard ->
        val activeVehicle = core.vehicles.firstOrNull { it.isActive } ?: core.vehicles.firstOrNull()
        val focusedRide = mapFlags.focusedRideId?.let { id ->
            core.ridesWithPoints.firstOrNull { it.ride.id == id }
        }
        val hasBackupFailure = core.entitlement.canUseCloudBackup &&
            listMeta.ridesContentState is RidesContentState.Ready &&
            listMeta.ridesContentState.rides.any { it.backupStatus == BackupStatus.FAILED }

        RidesUiState(
            selectedTab = core.selectedTab,
            planTier = core.entitlement.effectivePlan,
            entitlement = core.entitlement,
            activeVehicle = activeVehicle,
            vehicles = core.vehicles,
            historicalRidesWithPoints = core.ridesWithPoints,
            focusedRide = focusedRide,
            liveState = core.liveState,
            isOffline = mapFlags.isOffline,
            hasDownloadedOfflineRegion = core.entitlement.canUseOfflineMaps && mapFlags.hasOfflineRegion,
            mapTileLoadFailed = mapFlags.mapTileError,
            permissionDenied = mapFlags.permissionDenied,
            savedRideCount = listMeta.savedRideCount,
            ridesContentState = listMeta.ridesContentState,
            hasBackupFailure = hasBackupFailure,
            isDeleteSelectionMode = listMeta.isDeleteSelectionMode,
            selectedRideIdsForDeletion = listMeta.selectedRideIds,
            pendingQuotaState = qp.pendingQuotaState,
            autoSavedPendingNotice = qp.autoSavedPendingNotice,
            openMapsContentState = listMeta.openMapsContentState,
            pendingPurchase = qp.pendingPurchase,
            isProcessingPayment = qp.isProcessingPayment,
            paymentError = qp.paymentError,
            activeShareCard = shareCard,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RidesUiState(selectedTab = initialTab),
    )

    fun selectTab(tab: RidesTab) {
        selectedTab.value = tab
    }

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

    fun selectActiveVehicle(vehicleId: Long) {
        viewModelScope.launch {
            container.vehicleRepository.setActiveVehicle(vehicleId)
        }
    }

    fun enterDeleteOldRidesMode() {
        trackingStateHolder.dismissLimitSheetKeepPending()
        selectedTab.value = RidesTab.MY_RIDES
        isDeleteSelectionMode.value = true
        selectedRideIdsForDeletion.value = emptySet()
    }

    fun toggleDeleteSelectionMode(enabled: Boolean) {
        isDeleteSelectionMode.value = enabled
        if (!enabled) {
            selectedRideIdsForDeletion.value = emptySet()
        }
    }

    fun toggleRideDeletionSelection(rideId: Long) {
        selectedRideIdsForDeletion.update { current ->
            if (rideId in current) current - rideId else current + rideId
        }
    }

    fun deleteSelectedRides() {
        val ids = selectedRideIdsForDeletion.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val savedPendingId = container.rideRepository.deleteRidesAndFlushPending(
                rideIds = ids,
                trackingStateHolder = trackingStateHolder,
            )
            isDeleteSelectionMode.value = false
            selectedRideIdsForDeletion.value = emptySet()
            if (savedPendingId != null) {
                autoSavedPendingNotice.value = true
            }
        }
    }

    fun dismissAutoSavedPendingNotice() {
        autoSavedPendingNotice.value = false
    }

    fun dismissLimitSheetLater() {
        trackingStateHolder.dismissLimitSheetKeepPending()
    }

    fun reopenLimitSheet() {
        trackingStateHolder.reopenLimitSheet()
    }

    fun retryLoad() {
        reloadTrigger.value += 1
    }

    fun retryBackup() {
        viewModelScope.launch {
            val failed = container.rideRepository.getRidesNeedingBackup()
            for (ride in failed) {
                container.rideRepository.updateBackupStatus(ride.id, BackupStatus.PENDING)
            }
            RideBackupWorker.enqueue(appContext)
        }
    }

    fun requestPurchase(item: OpenMapListingItem) {
        paymentError.value = null
        pendingPurchase.value = item
    }

    fun dismissPurchaseDialog() {
        if (!isProcessingPayment.value) {
            pendingPurchase.value = null
            paymentError.value = null
        }
    }

    fun confirmPurchase(onPurchased: (Long) -> Unit) {
        val target = pendingPurchase.value ?: return
        viewModelScope.launch {
            isProcessingPayment.value = true
            paymentError.value = null
            try {
                val map = target.promotedMap.row.openMap
                container.openMapRepository.recordPurchase(
                    openMapId = map.id,
                    openerPricePaid = map.openerPriceAmount,
                    appTaxPaid = map.appTaxAmount,
                )
                pendingPurchase.value = null
                onPurchased(map.id)
            } catch (_: Exception) {
                paymentError.value = "Payment failed"
            } finally {
                isProcessingPayment.value = false
            }
        }
    }

    fun openShareCardForRide(rideId: Long) {
        viewModelScope.launch {
            val rideWithPoints = container.rideRepository.getRideWithPoints(rideId) ?: return@launch
            val ride = rideWithPoints.ride
            val points = rideWithPoints.points
            val rider = container.riderRepository.getRiderOrDefault(ride.riderId)

            val durationMillis = RouteComparator.computeDurationMillis(ride.startedAtMillis, ride.endedAtMillis)
            val distanceMeters = RouteComparator.calculateTotalDistanceMeters(points)
            val avgSpeedKmh = RouteComparator.computeAvgSpeedKmh(distanceMeters, durationMillis)

            val ownedMap = container.openMapRepository.getOpenMapBySourceRideId(rideId)
            val attempts = container.openMapRepository.getAttemptsForRide(rideId)
            val linkedAttempt = attempts.firstOrNull { it.openMapId == ownedMap?.id }
                ?: attempts.firstOrNull { it.isVerifiedFinisher }
                ?: attempts.firstOrNull()
            val openMap = ownedMap ?: linkedAttempt?.let {
                container.openMapRepository.getOpenMapById(it.openMapId)
            }

            var rank: Int? = null
            var isVerifiedFinisher = false
            if (openMap != null) {
                val leaderboard = container.openMapRepository.getLeaderboardSnapshot(openMap.id)
                val targetIndex = if (linkedAttempt != null) {
                    leaderboard.indexOfFirst { it.id == linkedAttempt.id }
                } else {
                    leaderboard.indexOfFirst { it.riderId == ride.riderId }
                }
                if (targetIndex >= 0) {
                    rank = targetIndex + 1
                    isVerifiedFinisher = leaderboard[targetIndex].isVerifiedFinisher
                }
            }

            activeShareCard.value = RideShareCardData(
                rideId = ride.id,
                rideTitle = "${ride.vehicleName} Ride",
                riderName = rider.displayName,
                vehicleName = ride.vehicleName,
                vehicleColorIndex = ride.vehicleColorIndex,
                points = points,
                durationMillis = durationMillis,
                distanceMeters = distanceMeters,
                avgSpeedKmh = avgSpeedKmh,
                hasNewRoads = ride.hasNewRoads,
                openMapId = openMap?.id,
                openMapCode = openMap?.let { RouteComparator.formatOpenMapCode(it.id) },
                openMapTitle = openMap?.title,
                rank = rank,
                isVerifiedFinisher = isVerifiedFinisher,
            )
        }
    }

    fun dismissShareCard() {
        activeShareCard.value = null
    }

    private data class CoreSnapshot(
        val selectedTab: RidesTab,
        val entitlement: PlanEntitlement,
        val vehicles: List<VehicleEntity>,
        val ridesWithPoints: List<RideWithPoints>,
        val liveState: ActiveRideState,
    )

    private data class MapFlags(
        val focusedRideId: Long?,
        val permissionDenied: Boolean,
        val mapTileError: Boolean,
        val isOffline: Boolean,
        val hasOfflineRegion: Boolean,
    )

    private data class ListMetaSnapshot(
        val ridesContentState: RidesContentState,
        val openMapsContentState: OpenMapsContentState,
        val savedRideCount: Int,
        val isDeleteSelectionMode: Boolean,
        val selectedRideIds: Set<Long>,
    )

    private data class QuotaAndPaymentSnapshot(
        val pendingQuotaState: PendingRideQuotaState,
        val autoSavedPendingNotice: Boolean,
        val pendingPurchase: OpenMapListingItem?,
        val isProcessingPayment: Boolean,
        val paymentError: String?,
    )

    class Factory(
        private val appContext: Context,
        private val container: AppContainer,
        private val initialTab: RidesTab = RidesTab.LIVE_TRACK,
        private val initialRideId: Long? = null,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return RidesViewModel(appContext, container, initialTab, initialRideId) as T
        }
    }
}
