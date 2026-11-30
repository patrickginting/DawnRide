package com.example.ui.screens.settings

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.entity.PlanTier
import com.example.data.worker.RideBackupWorker
import com.example.domain.PlanEntitlement
import com.example.domain.PlanEntitlementResolver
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

sealed interface SettingsContentState {
    data object Loading : SettingsContentState
    data class Error(val message: String) : SettingsContentState
    data class Ready(
        val entitlement: PlanEntitlement,
        val hasLocationPermission: Boolean,
        val hasNotificationPermission: Boolean,
    ) : SettingsContentState
}

data class SettingsUiState(
    val contentState: SettingsContentState = SettingsContentState.Loading,
    val statusNotice: String? = null,
)

class SettingsViewModel(
    private val appContext: Context,
    private val container: AppContainer,
) : ViewModel() {

    private val reloadTrigger = MutableStateFlow(0)
    private val statusNotice = MutableStateFlow<String?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val contentFlow = reloadTrigger.flatMapLatest {
        container.riderRepository.observeRider()
            .combine(MutableStateFlow(Unit)) { rider, _ ->
                val hasLoc = ContextCompat.checkSelfPermission(
                    appContext,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
                    appContext,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ) == PackageManager.PERMISSION_GRANTED

                val hasNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    ContextCompat.checkSelfPermission(
                        appContext,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) == PackageManager.PERMISSION_GRANTED
                } else {
                    true
                }

                SettingsContentState.Ready(
                    entitlement = PlanEntitlementResolver.resolve(rider),
                    hasLocationPermission = hasLoc,
                    hasNotificationPermission = hasNotif,
                ) as SettingsContentState
            }
            .onStart { emit(SettingsContentState.Loading) }
            .catch { emit(SettingsContentState.Error("Gagal memuat pengaturan")) }
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        contentFlow,
        statusNotice,
    ) { content, notice ->
        SettingsUiState(
            contentState = content,
            statusNotice = notice,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(),
    )

    fun triggerManualCloudBackup() {
        RideBackupWorker.enqueue(appContext)
        statusNotice.value = "Sinkronisasi cloud backup dijadwalkan."
    }

    fun setDevPlanFree() {
        viewModelScope.launch {
            container.riderRepository.setPlan(PlanTier.FREE)
            statusNotice.value = "Mode paket disetel ke FREE."
        }
    }

    fun setDevPlanProActive() {
        viewModelScope.launch {
            container.billingRepository.purchaseProSubscription()
            container.rideRepository.flushPendingRideIfAllowed(container.trackingStateHolder)
            statusNotice.value = "Mode paket disetel ke PRO aktif."
        }
    }

    fun simulateDevProExpired() {
        viewModelScope.launch {
            container.riderRepository.simulateExpiredProDowngrade()
            statusNotice.value = "Simulasi downgrade PRO berakhir diaktifkan."
        }
    }

    fun refreshPermissions() {
        reloadTrigger.value += 1
    }

    fun retryLoad() {
        reloadTrigger.value += 1
    }

    class Factory(
        private val appContext: Context,
        private val container: AppContainer,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(appContext, container) as T
        }
    }
}
