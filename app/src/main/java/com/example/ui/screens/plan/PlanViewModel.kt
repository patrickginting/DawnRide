package com.example.ui.screens.plan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.entity.PlanTier
import com.example.domain.BillingPurchaseResult
import com.example.domain.PlanEntitlement
import com.example.domain.PlanEntitlementResolver
import com.example.domain.ProSubscriptionProduct
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface PlanContentState {
    data object Loading : PlanContentState
    data class Error(val message: String) : PlanContentState
    data class Ready(
        val currentPlan: PlanTier,
        val entitlement: PlanEntitlement,
        val proProduct: ProSubscriptionProduct,
    ) : PlanContentState
}

data class PlanUiState(
    val contentState: PlanContentState = PlanContentState.Loading,
    val isUpgrading: Boolean = false,
    val upgradeError: String? = null,
)

class PlanViewModel(
    private val container: AppContainer,
) : ViewModel() {

    private val reloadTrigger = MutableStateFlow(0)
    private val isUpgrading = MutableStateFlow(false)
    private val upgradeError = MutableStateFlow<String?>(null)
    private val proProduct = container.billingRepository.getProProduct()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val contentFlow = reloadTrigger.flatMapLatest {
        container.riderRepository.observeRider()
            .combine(MutableStateFlow(Unit)) { rider, _ ->
                val entitlement = PlanEntitlementResolver.resolve(rider)
                PlanContentState.Ready(
                    currentPlan = entitlement.effectivePlan,
                    entitlement = entitlement,
                    proProduct = proProduct,
                ) as PlanContentState
            }
            .onStart { emit(PlanContentState.Loading) }
            .catch { emit(PlanContentState.Error("Could not load plan status")) }
    }

    val uiState: StateFlow<PlanUiState> = combine(
        contentFlow,
        isUpgrading,
        upgradeError,
    ) { content, upgrading, error ->
        PlanUiState(
            contentState = content,
            isUpgrading = upgrading,
            upgradeError = error,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PlanUiState(),
    )

    fun activateProPlan() {
        viewModelScope.launch {
            isUpgrading.value = true
            upgradeError.value = null
            try {
                when (val result = container.billingRepository.purchaseProSubscription()) {
                    is BillingPurchaseResult.Success -> {
                        container.rideRepository.flushPendingRideIfAllowed(
                            trackingStateHolder = container.trackingStateHolder,
                        )
                    }
                    is BillingPurchaseResult.Error -> {
                        upgradeError.value = result.message
                    }
                    is BillingPurchaseResult.NotConfigured -> {
                        upgradeError.value = "Billing produksi belum terkonfigurasi."
                    }
                }
            } catch (_: Exception) {
                upgradeError.value = "Gagal mengaktifkan paket PRO."
            } finally {
                isUpgrading.value = false
            }
        }
    }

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
