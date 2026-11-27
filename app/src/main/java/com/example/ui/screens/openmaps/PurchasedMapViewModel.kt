package com.example.ui.screens.openmaps

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.entity.OpenMapWithHints
import com.example.data.local.entity.RideWithPoints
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

data class PurchasedMapUiState(
    val contentState: PurchasedMapContentState = PurchasedMapContentState.Loading,
    val selectedHintId: Long? = null,
)

class PurchasedMapViewModel(
    private val container: AppContainer,
    private val openMapId: Long,
) : ViewModel() {

    private val reloadTrigger = MutableStateFlow(0)
    private val selectedHintId = MutableStateFlow<Long?>(null)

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

    val uiState: StateFlow<PurchasedMapUiState> = combine(
        mapDataFlow,
        selectedHintId,
    ) { content, hintId ->
        PurchasedMapUiState(
            contentState = content,
            selectedHintId = hintId,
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
