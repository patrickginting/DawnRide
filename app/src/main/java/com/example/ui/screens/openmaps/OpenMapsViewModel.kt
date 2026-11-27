package com.example.ui.screens.openmaps

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.entity.OpenMapWithHints
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class OpenMapListingItem(
    val mapWithHints: OpenMapWithHints,
    val isPurchased: Boolean,
) {
    val totalBuyerPays: Long
        get() = mapWithHints.openMap.openerPriceAmount + mapWithHints.openMap.appTaxAmount
}

sealed interface OpenMapsContentState {
    data object Loading : OpenMapsContentState
    data object Empty : OpenMapsContentState
    data class Error(val message: String) : OpenMapsContentState
    data class Ready(val items: List<OpenMapListingItem>) : OpenMapsContentState
}

data class OpenMapsUiState(
    val contentState: OpenMapsContentState = OpenMapsContentState.Loading,
    val pendingPurchase: OpenMapListingItem? = null,
    val isProcessingPayment: Boolean = false,
    val paymentError: String? = null,
)

class OpenMapsViewModel(
    private val container: AppContainer,
) : ViewModel() {

    private val reloadTrigger = MutableStateFlow(0)
    private val pendingPurchase = MutableStateFlow<OpenMapListingItem?>(null)
    private val isProcessingPayment = MutableStateFlow(false)
    private val paymentError = MutableStateFlow<String?>(null)

    private val listingsFlow = combine(
        container.openMapRepository.observeAllOpenMaps(),
        container.openMapRepository.observePurchasedMapIds(),
        reloadTrigger,
    ) { maps, purchasedIds, _ ->
        if (maps.isEmpty()) {
            OpenMapsContentState.Empty
        } else {
            OpenMapsContentState.Ready(
                items = maps.map { item ->
                    OpenMapListingItem(
                        mapWithHints = item,
                        isPurchased = item.openMap.id in purchasedIds,
                    )
                },
            )
        }
    }
        .onStart { emit(OpenMapsContentState.Loading) }
        .catch { emit(OpenMapsContentState.Error("Could not load maps")) }

    val uiState: StateFlow<OpenMapsUiState> = combine(
        listingsFlow,
        pendingPurchase,
        isProcessingPayment,
        paymentError,
    ) { content, pending, paying, payErr ->
        OpenMapsUiState(
            contentState = content,
            pendingPurchase = pending,
            isProcessingPayment = paying,
            paymentError = payErr,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = OpenMapsUiState(),
    )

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
                // TODO: Wire Google Play Billing / payment gateway once Q7, Q8, and Q20 are confirmed.
                val map = target.mapWithHints.openMap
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

    fun retryLoad() {
        reloadTrigger.value += 1
    }

    class Factory(
        private val container: AppContainer,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return OpenMapsViewModel(container) as T
        }
    }
}
