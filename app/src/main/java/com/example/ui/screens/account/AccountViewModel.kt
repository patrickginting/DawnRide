package com.example.ui.screens.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.entity.RiderEntity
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

sealed interface AccountContentState {
    data object Loading : AccountContentState
    data class Error(val message: String) : AccountContentState
    data class Ready(
        val rider: RiderEntity,
        val entitlement: PlanEntitlement,
        val savedRideCount: Int,
        val vehicleCount: Int,
    ) : AccountContentState
}

data class AccountUiState(
    val contentState: AccountContentState = AccountContentState.Loading,
    val displayNameInput: String = "",
    val emailInput: String = "",
    val isSaving: Boolean = false,
    val saveSuccess: Boolean = false,
    val saveError: String? = null,
)

class AccountViewModel(
    private val container: AppContainer,
) : ViewModel() {

    private val reloadTrigger = MutableStateFlow(0)
    private val displayNameInput = MutableStateFlow("")
    private val emailInput = MutableStateFlow("")
    private val isInitialized = MutableStateFlow(false)
    private val isSaving = MutableStateFlow(false)
    private val saveSuccess = MutableStateFlow(false)
    private val saveError = MutableStateFlow<String?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val contentFlow = reloadTrigger.flatMapLatest {
        combine(
            container.riderRepository.observeRider(),
            container.rideRepository.observeSavedRideCount(),
            container.vehicleRepository.observeVehicles(),
        ) { rider, rideCount, vehicles ->
            if (!isInitialized.value) {
                displayNameInput.value = rider.displayName
                emailInput.value = rider.email
                isInitialized.value = true
            }
            AccountContentState.Ready(
                rider = rider,
                entitlement = PlanEntitlementResolver.resolve(rider),
                savedRideCount = rideCount,
                vehicleCount = vehicles.size,
            ) as AccountContentState
        }
            .onStart { emit(AccountContentState.Loading) }
            .catch { emit(AccountContentState.Error("Gagal memuat data akun")) }
    }

    val uiState: StateFlow<AccountUiState> = combine(
        contentFlow,
        displayNameInput,
        emailInput,
        combine(isSaving, saveSuccess, saveError) { saving, ok, err -> Triple(saving, ok, err) },
    ) { content, name, email, (saving, ok, err) ->
        AccountUiState(
            contentState = content,
            displayNameInput = name,
            emailInput = email,
            isSaving = saving,
            saveSuccess = ok,
            saveError = err,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AccountUiState(),
    )

    fun onDisplayNameChange(value: String) {
        displayNameInput.value = value
        saveSuccess.value = false
        saveError.value = null
    }

    fun onEmailChange(value: String) {
        emailInput.value = value
        saveSuccess.value = false
        saveError.value = null
    }

    fun saveProfile() {
        viewModelScope.launch {
            isSaving.value = true
            saveError.value = null
            saveSuccess.value = false
            try {
                container.riderRepository.updateProfile(
                    displayName = displayNameInput.value,
                    email = emailInput.value,
                )
                saveSuccess.value = true
            } catch (_: Exception) {
                saveError.value = "Gagal menyimpan profil."
            } finally {
                isSaving.value = false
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
            return AccountViewModel(container) as T
        }
    }
}
