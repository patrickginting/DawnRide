package com.example.ui.screens.offlinemaps

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.entity.OfflineMapRegionEntity
import com.example.data.local.entity.OfflineRegionStatus
import com.example.data.local.entity.PlanTier
import com.example.domain.PlanEntitlement
import com.example.domain.PlanEntitlementResolver
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.maplibre.android.MapLibre
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.offline.OfflineManager
import org.maplibre.android.offline.OfflineRegion
import org.maplibre.android.offline.OfflineRegionError
import org.maplibre.android.offline.OfflineRegionStatus as MapLibreOfflineStatus
import org.maplibre.android.offline.OfflineTilePyramidRegionDefinition

private const val OFFLINE_STYLE_URI = "https://tiles.openfreemap.org/styles/liberty"

sealed interface OfflineMapsContentState {
    data object Loading : OfflineMapsContentState
    data object Empty : OfflineMapsContentState
    data class Error(val message: String) : OfflineMapsContentState
    data class Ready(val regions: List<OfflineMapRegionEntity>) : OfflineMapsContentState
}

sealed interface OfflineDownloadEvent {
    data class Complete(val regionName: String) : OfflineDownloadEvent
    data class Failed(val regionName: String) : OfflineDownloadEvent
}

data class OfflineMapsUiState(
    val planTier: PlanTier = PlanTier.FREE,
    val canDownloadOfflineMaps: Boolean = false,
    val isDowngradedFromPro: Boolean = false,
    val contentState: OfflineMapsContentState = OfflineMapsContentState.Loading,
    val regionNameInput: String = "Local Riding Area",
    val inputError: String? = null,
    val isPreparingDownload: Boolean = false,
)

class OfflineMapsViewModel(
    private val appContext: Context,
    private val container: AppContainer,
) : ViewModel() {

    private val reloadTrigger = MutableStateFlow(0)
    private val regionNameInput = MutableStateFlow("Local Riding Area")
    private val inputError = MutableStateFlow<String?>(null)
    private val isPreparingDownload = MutableStateFlow(false)
    private val _events = MutableSharedFlow<OfflineDownloadEvent>()
    val events: SharedFlow<OfflineDownloadEvent> = _events.asSharedFlow()

    private val activeDownloads = mutableMapOf<Long, OfflineRegion>()

    private val regionsFlow: Flow<Pair<PlanEntitlement?, OfflineMapsContentState>> = combine(
        container.riderRepository.observeRider(),
        container.offlineMapRepository.observeRegions(),
        reloadTrigger,
    ) { rider, regions, _ ->
        val entitlement = PlanEntitlementResolver.resolve(rider)
        val content: OfflineMapsContentState = if (regions.isEmpty()) {
            OfflineMapsContentState.Empty
        } else {
            OfflineMapsContentState.Ready(regions)
        }
        Pair<PlanEntitlement?, OfflineMapsContentState>(entitlement, content)
    }
        .onStart {
            emit(Pair<PlanEntitlement?, OfflineMapsContentState>(null, OfflineMapsContentState.Loading))
        }
        .catch {
            emit(
                Pair<PlanEntitlement?, OfflineMapsContentState>(
                    null,
                    OfflineMapsContentState.Error("Could not load offline maps"),
                ),
            )
        }

    val uiState: StateFlow<OfflineMapsUiState> = combine(
        regionsFlow,
        regionNameInput,
        inputError,
        isPreparingDownload,
    ) { (entitlement, content), name, err, preparing ->
        OfflineMapsUiState(
            planTier = entitlement?.effectivePlan ?: PlanTier.FREE,
            canDownloadOfflineMaps = entitlement?.canUseOfflineMaps ?: false,
            isDowngradedFromPro = entitlement?.isDowngradedFromPro ?: false,
            contentState = content,
            regionNameInput = name,
            inputError = err,
            isPreparingDownload = preparing,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = OfflineMapsUiState(),
    )

    fun onRegionNameChange(value: String) {
        regionNameInput.value = value
        if (inputError.value != null) {
            inputError.value = null
        }
    }

    fun startDownloadNewRegion() {
        val current = uiState.value
        if (!current.canDownloadOfflineMaps) return

        val name = current.regionNameInput.trim()
        if (name.isEmpty()) {
            inputError.value = "Enter an area name"
            return
        }

        val minLat = -6.9600
        val maxLat = -6.8200
        val minLon = 107.5500
        val maxLon = 107.7000

        viewModelScope.launch {
            isPreparingDownload.value = true
            val regionId = container.offlineMapRepository.upsertRegion(
                OfflineMapRegionEntity(
                    regionName = name,
                    minLat = minLat,
                    maxLat = maxLat,
                    minLon = minLon,
                    maxLon = maxLon,
                    status = OfflineRegionStatus.DOWNLOADING,
                    progressPercent = 0,
                    updatedAtMillis = System.currentTimeMillis(),
                ),
            )
            beginMapLibreDownload(
                regionId = regionId,
                regionName = name,
                minLat = minLat,
                maxLat = maxLat,
                minLon = minLon,
                maxLon = maxLon,
            )
        }
    }

    fun retryRegionDownload(region: OfflineMapRegionEntity) {
        if (!uiState.value.canDownloadOfflineMaps) return
        viewModelScope.launch {
            container.offlineMapRepository.updateDownloadState(
                regionId = region.id,
                status = OfflineRegionStatus.DOWNLOADING,
                progressPercent = 0,
            )
            beginMapLibreDownload(
                regionId = region.id,
                regionName = region.regionName,
                minLat = region.minLat,
                maxLat = region.maxLat,
                minLon = region.minLon,
                maxLon = region.maxLon,
            )
        }
    }

    fun retryLoad() {
        reloadTrigger.value += 1
    }

    private fun beginMapLibreDownload(
        regionId: Long,
        regionName: String,
        minLat: Double,
        maxLat: Double,
        minLon: Double,
        maxLon: Double,
    ) {
        MapLibre.getInstance(appContext)
        val offlineManager = OfflineManager.getInstance(appContext)
        val bounds = LatLngBounds.Builder()
            .include(LatLng(maxLat, maxLon))
            .include(LatLng(minLat, minLon))
            .build()

        val definition = OfflineTilePyramidRegionDefinition(
            OFFLINE_STYLE_URI,
            bounds,
            10.0,
            14.0,
            appContext.resources.displayMetrics.density,
            true,
        )
        val metadata = JSONObject()
            .put("REGION_NAME", regionName)
            .toString()
            .toByteArray(Charsets.UTF_8)

        offlineManager.createOfflineRegion(
            definition,
            metadata,
            object : OfflineManager.CreateOfflineRegionCallback {
                override fun onCreate(offlineRegion: OfflineRegion) {
                    isPreparingDownload.value = false
                    activeDownloads[regionId] = offlineRegion
                    observeOfflineRegion(regionId, regionName, offlineRegion)
                    offlineRegion.setDownloadState(OfflineRegion.STATE_ACTIVE)
                }

                override fun onError(error: String) {
                    isPreparingDownload.value = false
                    markRegionFailed(regionId, regionName)
                }
            },
        )
    }

    private fun observeOfflineRegion(
        regionId: Long,
        regionName: String,
        offlineRegion: OfflineRegion,
    ) {
        offlineRegion.setObserver(object : OfflineRegion.OfflineRegionObserver {
            override fun onStatusChanged(status: MapLibreOfflineStatus) {
                val pct = if (status.requiredResourceCount > 0L) {
                    ((100.0 * status.completedResourceCount) / status.requiredResourceCount)
                        .toInt()
                        .coerceIn(0, 100)
                } else {
                    0
                }
                viewModelScope.launch {
                    if (status.isComplete) {
                        offlineRegion.setDownloadState(OfflineRegion.STATE_INACTIVE)
                        container.offlineMapRepository.updateDownloadState(
                            regionId = regionId,
                            status = OfflineRegionStatus.DOWNLOADED,
                            progressPercent = 100,
                        )
                        activeDownloads.remove(regionId)
                        _events.emit(OfflineDownloadEvent.Complete(regionName))
                    } else {
                        container.offlineMapRepository.updateDownloadState(
                            regionId = regionId,
                            status = OfflineRegionStatus.DOWNLOADING,
                            progressPercent = pct,
                        )
                    }
                }
            }

            override fun onError(error: OfflineRegionError) {
                offlineRegion.setDownloadState(OfflineRegion.STATE_INACTIVE)
                activeDownloads.remove(regionId)
                markRegionFailed(regionId, regionName)
            }

            override fun mapboxTileCountLimitExceeded(limit: Long) {
                offlineRegion.setDownloadState(OfflineRegion.STATE_INACTIVE)
                activeDownloads.remove(regionId)
                markRegionFailed(regionId, regionName)
            }
        })
    }

    private fun markRegionFailed(regionId: Long, regionName: String) {
        viewModelScope.launch {
            container.offlineMapRepository.updateDownloadState(
                regionId = regionId,
                status = OfflineRegionStatus.FAILED,
                progressPercent = 0,
            )
            _events.emit(OfflineDownloadEvent.Failed(regionName))
        }
    }

    class Factory(
        private val appContext: Context,
        private val container: AppContainer,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return OfflineMapsViewModel(appContext, container) as T
        }
    }
}
