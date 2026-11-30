package com.example.ui.screens.promote

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.entity.OpenMapEntity
import com.example.data.local.entity.RiderEntity
import com.example.data.local.entity.RoutePromotionEntity
import com.example.data.repository.RiderDefaults
import com.example.domain.BillingPurchaseResult
import com.example.domain.PlanEntitlement
import com.example.domain.PlanEntitlementResolver
import com.example.domain.PromotionPackageOption
import com.example.domain.PromotionPricingCalculator
import com.example.domain.PromotionQuote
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

sealed interface PromoteRoutesContentState {
    data object Loading : PromoteRoutesContentState
    data object Empty : PromoteRoutesContentState
    data class Error(val message: String) : PromoteRoutesContentState
    data class Ready(val routes: List<OpenMapEntity>) : PromoteRoutesContentState
}

data class PromoteRouteUiState(
    val rider: RiderEntity = RiderEntity(
        id = RiderDefaults.LOCAL_RIDER_ID,
        displayName = RiderDefaults.DEFAULT_RIDER_NAME,
    ),
    val entitlement: PlanEntitlement = PlanEntitlementResolver.resolve(rider),
    val routesContentState: PromoteRoutesContentState = PromoteRoutesContentState.Loading,
    val selectedOpenMapId: Long? = null,
    val packages: List<PromotionPackageOption> = PromotionPricingCalculator.defaultPackages,
    val selectedPackageId: String = PromotionPricingCalculator.defaultPackages.first().id,
    val quote: PromotionQuote = PromotionPricingCalculator.calculateQuote(
        normalFee = 0L,
        discountPercent = 0,
        isProActive = false,
        isLivePriceConfigured = false,
    ),
    val activePromotedOpenMapIds: Set<Long> = emptySet(),
    val isSubmitting: Boolean = false,
    val submitError: String? = null,
    val promotionSuccess: Boolean = false,
)

class PromoteRouteViewModel(
    private val container: AppContainer,
) : ViewModel() {

    private val reloadTrigger = MutableStateFlow(0)
    private val selectedOpenMapId = MutableStateFlow<Long?>(null)
    private val selectedPackageId = MutableStateFlow(
        container.billingRepository.getPromotionPackages().first().id,
    )
    private val isSubmitting = MutableStateFlow(false)
    private val submitError = MutableStateFlow<String?>(null)
    private val promotionSuccess = MutableStateFlow(false)

    private val packages: List<PromotionPackageOption> =
        container.billingRepository.getPromotionPackages()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val sellerRoutesFlow = reloadTrigger.flatMapLatest {
        combine(
            container.openMapRepository.observeSellerPublishedMaps(),
            container.openMapRepository.observeActivePromotionsForSeller(),
        ) { routes, activePromos ->
            val state = if (routes.isEmpty()) {
                PromoteRoutesContentState.Empty
            } else {
                PromoteRoutesContentState.Ready(routes)
            }
            state to activePromos
        }
            .onStart { emit(PromoteRoutesContentState.Loading to emptyList()) }
            .catch { emit(PromoteRoutesContentState.Error("Gagal memuat rute terpublikasi") to emptyList()) }
    }

    val uiState: StateFlow<PromoteRouteUiState> = combine(
        container.riderRepository.observeRider(),
        sellerRoutesFlow,
        selectedOpenMapId,
        selectedPackageId,
        combine(isSubmitting, submitError, promotionSuccess) { sub, err, ok ->
            Triple(sub, err, ok)
        },
    ) { rider, (routesState, activePromos), mapId, pkgId, (submitting, err, ok) ->
        val entitlement = PlanEntitlementResolver.resolve(rider)
        val routes = (routesState as? PromoteRoutesContentState.Ready)?.routes.orEmpty()
        val effectiveSelectedMapId = when {
            mapId != null && routes.any { it.id == mapId } -> mapId
            else -> routes.firstOrNull()?.id
        }
        val selectedPkg = packages.firstOrNull { it.id == pkgId } ?: packages.first()
        val quote = PromotionPricingCalculator.calculateQuote(
            normalFee = selectedPkg.normalFeeAmount ?: 0L,
            discountPercent = entitlement.promotionDiscountPercent,
            isProActive = entitlement.isProActive,
            isLivePriceConfigured = selectedPkg.normalFeeAmount != null,
        )

        PromoteRouteUiState(
            rider = rider,
            entitlement = entitlement,
            routesContentState = routesState,
            selectedOpenMapId = effectiveSelectedMapId,
            packages = packages,
            selectedPackageId = selectedPkg.id,
            quote = quote,
            activePromotedOpenMapIds = activePromos.map { it.openMapId }.toSet(),
            isSubmitting = submitting,
            submitError = err,
            promotionSuccess = ok,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PromoteRouteUiState(),
    )

    fun selectOpenMap(openMapId: Long) {
        selectedOpenMapId.value = openMapId
        submitError.value = null
        promotionSuccess.value = false
    }

    fun selectPackage(packageId: String) {
        selectedPackageId.value = packageId
        submitError.value = null
        promotionSuccess.value = false
    }

    fun submitPromotion(onSuccess: () -> Unit) {
        val current = uiState.value
        val openMapId = current.selectedOpenMapId
        if (openMapId == null) {
            submitError.value = "Pilih rute terpublikasi terlebih dahulu."
            return
        }
        val selectedPkg = current.packages.firstOrNull { it.id == current.selectedPackageId }
            ?: current.packages.first()

        viewModelScope.launch {
            isSubmitting.value = true
            submitError.value = null
            promotionSuccess.value = false
            try {
                when (
                    val result = container.billingRepository.purchaseRoutePromotion(
                        openMapId = openMapId,
                        packageOption = selectedPkg,
                        rider = current.rider,
                    )
                ) {
                    is BillingPurchaseResult.Success -> {
                        promotionSuccess.value = true
                        onSuccess()
                    }
                    is BillingPurchaseResult.Error -> {
                        submitError.value = result.message
                    }
                    is BillingPurchaseResult.NotConfigured -> {
                        submitError.value = "Billing produksi belum terkonfigurasi."
                    }
                }
            } catch (_: Exception) {
                submitError.value = "Gagal memproses promosi rute."
            } finally {
                isSubmitting.value = false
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
            return PromoteRouteViewModel(container) as T
        }
    }
}
