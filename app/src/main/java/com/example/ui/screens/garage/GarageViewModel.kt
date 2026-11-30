package com.example.ui.screens.garage

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.entity.PlanTier
import com.example.data.local.entity.VehicleEntity
import com.example.data.repository.AddVehicleResult
import com.example.domain.PlanEntitlement
import com.example.domain.PlanEntitlementResolver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class GarageVehicleItem(
    val vehicle: VehicleEntity,
    val isReadOnly: Boolean,
)

sealed interface GarageContentState {
    data object Loading : GarageContentState
    data object Empty : GarageContentState
    data class Error(val message: String) : GarageContentState
    data class Ready(val items: List<GarageVehicleItem>) : GarageContentState
}

data class GarageUiState(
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
    val contentState: GarageContentState = GarageContentState.Loading,
    val vehicleNameInput: String = "",
    val inputError: String? = null,
    val saveError: String? = null,
    val isSaving: Boolean = false,
    val showProUpgradePrompt: Boolean = false,
)

class GarageViewModel(
    private val container: AppContainer,
) : ViewModel() {

    private val reloadTrigger = MutableStateFlow(0)
    private val vehicleNameInput = MutableStateFlow("")
    private val inputError = MutableStateFlow<String?>(null)
    private val saveError = MutableStateFlow<String?>(null)
    private val isSaving = MutableStateFlow(false)
    private val showProPrompt = MutableStateFlow(false)

    private val vehiclesFlow = combine(
        container.riderRepository.observeRider(),
        container.vehicleRepository.observeVehicles(),
        reloadTrigger,
    ) { rider, vehicles, _ ->
        val entitlement = PlanEntitlementResolver.resolve(rider)
        val content = if (vehicles.isEmpty()) {
            GarageContentState.Empty
        } else {
            // Preserve creation order for read-only index determination on downgrade,
            // then keep active vehicle first.
            val items = vehicles.mapIndexed { index, vehicle ->
                GarageVehicleItem(
                    vehicle = vehicle,
                    isReadOnly = PlanEntitlementResolver.isVehicleReadOnly(entitlement, index),
                )
            }.sortedByDescending { it.vehicle.isActive }
            GarageContentState.Ready(items)
        }
        entitlement to content
    }
        .onStart {
            val defaultEnt = GarageUiState().entitlement
            emit(defaultEnt to GarageContentState.Loading)
        }
        .catch {
            val defaultEnt = GarageUiState().entitlement
            emit(defaultEnt to GarageContentState.Error("Could not load vehicles"))
        }

    val uiState: StateFlow<GarageUiState> = combine(
        vehiclesFlow,
        vehicleNameInput,
        inputError,
        saveError,
        combine(isSaving, showProPrompt) { saving, prompt -> saving to prompt },
    ) { (entitlement, content), name, nameErr, saveErr, (saving, prompt) ->
        GarageUiState(
            planTier = entitlement.effectivePlan,
            entitlement = entitlement,
            contentState = content,
            vehicleNameInput = name,
            inputError = nameErr,
            saveError = saveErr,
            isSaving = saving,
            showProUpgradePrompt = prompt,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = GarageUiState(),
    )

    fun onVehicleNameChange(value: String) {
        vehicleNameInput.value = value
        if (inputError.value != null) inputError.value = null
        if (saveError.value != null) saveError.value = null
    }

    fun onAddVehicleClicked() {
        val current = uiState.value
        val existingCount = (current.contentState as? GarageContentState.Ready)?.items?.size ?: 0
        if (!current.entitlement.isProActive && existingCount >= current.entitlement.maxVehicles) {
            showProPrompt.value = true
            return
        }

        val name = vehicleNameInput.value.trim()
        if (name.isEmpty()) {
            inputError.value = "Enter a vehicle name"
            return
        }

        viewModelScope.launch {
            isSaving.value = true
            saveError.value = null
            try {
                when (
                    container.vehicleRepository.addVehicle(
                        name = name,
                        plan = current.entitlement.effectivePlan,
                    )
                ) {
                    is AddVehicleResult.Success -> {
                        vehicleNameInput.value = ""
                        inputError.value = null
                    }
                    AddVehicleResult.ProRequiredForMultipleVehicles -> {
                        showProPrompt.value = true
                    }
                    AddVehicleResult.EmptyName -> {
                        inputError.value = "Enter a vehicle name"
                    }
                }
            } catch (_: Exception) {
                saveError.value = "Could not save the vehicle"
            } finally {
                isSaving.value = false
            }
        }
    }

    fun setActiveVehicle(vehicleId: Long) {
        viewModelScope.launch {
            try {
                val switched = container.vehicleRepository.setActiveVehicle(vehicleId)
                if (!switched) {
                    showProPrompt.value = true
                }
            } catch (_: Exception) {
                saveError.value = "Could not save the vehicle"
            }
        }
    }

    fun deleteVehicle(vehicle: VehicleEntity) {
        viewModelScope.launch {
            try {
                container.vehicleRepository.deleteVehicle(vehicle.id)
                if (vehicle.isActive) {
                    val remaining = (uiState.value.contentState as? GarageContentState.Ready)
                        ?.items
                        ?.firstOrNull { it.vehicle.id != vehicle.id && !it.isReadOnly }
                        ?.vehicle
                    if (remaining != null) {
                        container.vehicleRepository.setActiveVehicle(remaining.id)
                    }
                }
            } catch (_: Exception) {
                saveError.value = "Could not save the vehicle"
            }
        }
    }

    fun dismissProPrompt() {
        showProPrompt.value = false
    }

    fun retryLoad() {
        reloadTrigger.value += 1
    }

    class Factory(
        private val container: AppContainer,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return GarageViewModel(container) as T
        }
    }
}
