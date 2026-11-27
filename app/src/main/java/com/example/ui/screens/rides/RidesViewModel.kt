package com.example.ui.screens.rides

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.entity.BackupStatus
import com.example.data.local.entity.PlanTier
import com.example.data.local.entity.RideEntity
import com.example.data.worker.RideBackupWorker
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface RidesContentState {
    data object Loading : RidesContentState
    data object Empty : RidesContentState
    data class Error(val message: String) : RidesContentState
    data class Ready(val rides: List<RideEntity>) : RidesContentState
}

data class RidesUiState(
    val planTier: PlanTier = PlanTier.FREE,
    val contentState: RidesContentState = RidesContentState.Loading,
    val hasBackupFailure: Boolean = false,
)

class RidesViewModel(
    private val appContext: Context,
    private val container: AppContainer,
) : ViewModel() {

    private val reloadTrigger = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val ridesDataFlow = combine(
        container.riderRepository.observeRider(),
        reloadTrigger,
    ) { rider, _ -> rider }
        .flatMapLatest { rider ->
            container.rideRepository.observeRides(plan = rider.plan)
                .map<List<RideEntity>, Pair<PlanTier, RidesContentState>> { rides ->
                    val state = if (rides.isEmpty()) {
                        RidesContentState.Empty
                    } else {
                        RidesContentState.Ready(rides)
                    }
                    rider.plan to state
                }
                .onStart { emit(rider.plan to RidesContentState.Loading) }
                .catch {
                    emit(rider.plan to RidesContentState.Error("Could not load rides"))
                }
        }

    val uiState: StateFlow<RidesUiState> = ridesDataFlow
        .map { (plan, contentState) ->
            val hasBackupFailure = plan == PlanTier.PRO &&
                contentState is RidesContentState.Ready &&
                contentState.rides.any { it.backupStatus == BackupStatus.FAILED }
            RidesUiState(
                planTier = plan,
                contentState = contentState,
                hasBackupFailure = hasBackupFailure,
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = RidesUiState(),
        )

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

    class Factory(
        private val appContext: Context,
        private val container: AppContainer,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return RidesViewModel(appContext, container) as T
        }
    }
}
