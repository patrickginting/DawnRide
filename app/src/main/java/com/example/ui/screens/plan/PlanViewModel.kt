package com.example.ui.screens.plan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.entity.PlanTier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

sealed interface PlanContentState {
    data object Loading : PlanContentState
    data class Error(val message: String) : PlanContentState
    data class Ready(val currentPlan: PlanTier) : PlanContentState
}

data class PlanUiState(
    val contentState: PlanContentState = PlanContentState.Loading,
)

class PlanViewModel(
    private val container: AppContainer,
) : ViewModel() {

    private val reloadTrigger = MutableStateFlow(0)

    val uiState: StateFlow<PlanUiState> = combine(
        container.riderRepository.observeRider(),
        reloadTrigger,
    ) { rider, _ -> rider.plan }
        .map<PlanTier, PlanContentState> { plan -> PlanContentState.Ready(plan) }
        .onStart { emit(PlanContentState.Loading) }
        .catch { emit(PlanContentState.Error("Could not load plan status")) }
        .map { PlanUiState(contentState = it) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = PlanUiState(),
        )

    fun retryLoad() {
        reloadTrigger.value += 1
    }

    class Factory(
        private val container: AppContainer,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PlanViewModel(container) as T
        }
    }
}
