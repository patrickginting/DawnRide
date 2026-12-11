package com.example.ui.screens.openmaps

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.entity.RideWithPoints
import com.example.data.local.entity.RouteHintEntity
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class WizardStep {
    ROUTE,
    HINTS,
    PRICE,
}

data class DraftRouteHint(
    val localId: Long,
    val latitude: Double,
    val longitude: Double,
    val hintText: String,
    val checkpointLabel: String,
)

data class OpenMapWizardUiState(
    val step: WizardStep = WizardStep.ROUTE,
    val openerDisplayName: String = "Rider",
    val availableRides: List<RideWithPoints> = emptyList(),
    val isLoadingRides: Boolean = true,
    val selectedRideId: Long? = null,
    val titleInput: String = "",
    val selectedPointIndex: Int = 0,
    val hintDraftInput: String = "",
    val addedHints: List<DraftRouteHint> = emptyList(),
    val priceInput: String = "",
    val stepValidationError: String? = null,
    val publishError: String? = null,
    val isPublishing: Boolean = false,
) {
    val selectedRide: RideWithPoints?
        get() = availableRides.firstOrNull { it.ride.id == selectedRideId }
}

class OpenMapWizardViewModel(
    private val container: AppContainer,
    preselectedRideId: Long? = null,
) : ViewModel() {

    private data class WizardFormState(
        val step: WizardStep = WizardStep.ROUTE,
        val selectedRideId: Long? = null,
        val titleInput: String = "",
        val selectedPointIndex: Int = 0,
        val hintDraftInput: String = "",
        val addedHints: List<DraftRouteHint> = emptyList(),
        val priceInput: String = "",
        val stepValidationError: String? = null,
        val publishError: String? = null,
        val isPublishing: Boolean = false,
    )

    private val formState = MutableStateFlow(WizardFormState(selectedRideId = preselectedRideId))
    private var nextHintLocalId = 1L

    @OptIn(ExperimentalCoroutinesApi::class)
    private val ridesSourceFlow = container.riderRepository.observeRider()
        .flatMapLatest { rider ->
            val entitlement = PlanEntitlementResolver.resolve(rider)
            container.rideRepository.observeRidesWithPoints(plan = entitlement.effectivePlan)
                .combine(MutableStateFlow(rider.displayName)) { rides, name ->
                    Triple(name, rides, false)
                }
        }
        .onStart { emit(Triple("Rider", emptyList(), true)) }
        .catch { emit(Triple("Rider", emptyList(), false)) }

    val uiState: StateFlow<OpenMapWizardUiState> = combine(
        ridesSourceFlow,
        formState,
    ) { (openerName, rides, isLoading), form ->
        OpenMapWizardUiState(
            step = form.step,
            openerDisplayName = openerName,
            availableRides = rides,
            isLoadingRides = isLoading,
            selectedRideId = form.selectedRideId,
            titleInput = form.titleInput,
            selectedPointIndex = form.selectedPointIndex,
            hintDraftInput = form.hintDraftInput,
            addedHints = form.addedHints,
            priceInput = form.priceInput,
            stepValidationError = form.stepValidationError,
            publishError = form.publishError,
            isPublishing = form.isPublishing,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = OpenMapWizardUiState(),
    )

    fun selectRide(rideId: Long) {
        formState.update {
            it.copy(
                selectedRideId = rideId,
                selectedPointIndex = 0,
                addedHints = emptyList(),
                stepValidationError = null,
            )
        }
    }

    fun onTitleChange(value: String) {
        formState.update { it.copy(titleInput = value, stepValidationError = null) }
    }

    fun selectPointIndex(index: Int) {
        formState.update { it.copy(selectedPointIndex = index, stepValidationError = null) }
    }

    fun onHintDraftChange(value: String) {
        formState.update { it.copy(hintDraftInput = value, stepValidationError = null) }
    }

    fun addHint() {
        val current = uiState.value
        val ridePoints = current.selectedRide?.points.orEmpty().sortedBy { it.sequenceIndex }
        val text = current.hintDraftInput.trim()
        if (text.isEmpty()) {
            formState.update { it.copy(stepValidationError = "Enter hint text before adding") }
            return
        }
        val point = ridePoints.getOrNull(current.selectedPointIndex) ?: ridePoints.firstOrNull()
        val lat = point?.latitude ?: -6.9175
        val lon = point?.longitude ?: 107.6191
        val checkpointLabel = if (point != null) {
            "Point ${current.selectedPointIndex + 1}"
        } else {
            "Route start"
        }

        val draft = DraftRouteHint(
            localId = nextHintLocalId++,
            latitude = lat,
            longitude = lon,
            hintText = text,
            checkpointLabel = checkpointLabel,
        )
        formState.update {
            it.copy(
                addedHints = it.addedHints + draft,
                hintDraftInput = "",
                stepValidationError = null,
            )
        }
    }

    fun removeHint(localId: Long) {
        formState.update { current ->
            current.copy(addedHints = current.addedHints.filterNot { it.localId == localId })
        }
    }

    fun onPriceChange(value: String) {
        val digitsOnly = value.filter { it.isDigit() }
        formState.update {
            it.copy(
                priceInput = digitsOnly,
                stepValidationError = null,
                publishError = null,
            )
        }
    }

    fun nextStep() {
        val current = uiState.value
        when (current.step) {
            WizardStep.ROUTE -> {
                if (current.selectedRideId == null) {
                    formState.update {
                        it.copy(stepValidationError = "Select one of your recorded rides")
                    }
                    return
                }
                if (current.titleInput.trim().isEmpty()) {
                    formState.update {
                        it.copy(stepValidationError = "Enter a title for this open map")
                    }
                    return
                }
                formState.update {
                    it.copy(step = WizardStep.HINTS, stepValidationError = null)
                }
            }

            WizardStep.HINTS -> {
                if (current.addedHints.isEmpty()) {
                    formState.update {
                        it.copy(stepValidationError = "Add at least one hint along the route")
                    }
                    return
                }
                formState.update {
                    it.copy(step = WizardStep.PRICE, stepValidationError = null)
                }
            }

            WizardStep.PRICE -> Unit
        }
    }

    fun previousStep(): Boolean {
        return when (formState.value.step) {
            WizardStep.ROUTE -> false
            WizardStep.HINTS -> {
                formState.update { it.copy(step = WizardStep.ROUTE, stepValidationError = null) }
                true
            }
            WizardStep.PRICE -> {
                formState.update {
                    it.copy(step = WizardStep.HINTS, stepValidationError = null, publishError = null)
                }
                true
            }
        }
    }

    fun publish(onPublished: () -> Unit) {
        val current = uiState.value
        val rideId = current.selectedRideId
        val title = current.titleInput.trim()
        val price = current.priceInput.toLongOrNull()

        if (rideId == null || title.isEmpty()) {
            formState.update {
                it.copy(step = WizardStep.ROUTE, stepValidationError = "Complete route details first")
            }
            return
        }
        if (current.addedHints.isEmpty()) {
            formState.update {
                it.copy(
                    step = WizardStep.HINTS,
                    stepValidationError = "Add at least one hint along the route",
                )
            }
            return
        }
        if (price == null || price <= 0L) {
            formState.update {
                it.copy(stepValidationError = "Enter a valid amount greater than 0")
            }
            return
        }

        viewModelScope.launch {
            formState.update { it.copy(isPublishing = true, publishError = null) }
            try {
                val hintEntities = current.addedHints.mapIndexed { index, draft ->
                    RouteHintEntity(
                        openMapId = 0L,
                        latitude = draft.latitude,
                        longitude = draft.longitude,
                        hintText = draft.hintText,
                        orderIndex = index,
                    )
                }
                container.openMapRepository.publishOpenMap(
                    title = title,
                    openerName = current.openerDisplayName,
                    sourceRideId = rideId,
                    openerPriceAmount = price,
                    appTaxAmount = 0L,
                    hints = hintEntities,
                )
                onPublished()
            } catch (_: Exception) {
                formState.update { it.copy(publishError = "Publish failed") }
            } finally {
                formState.update { it.copy(isPublishing = false) }
            }
        }
    }

    class Factory(
        private val container: AppContainer,
        private val preselectedRideId: Long? = null,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return OpenMapWizardViewModel(container, preselectedRideId) as T
        }
    }
}
