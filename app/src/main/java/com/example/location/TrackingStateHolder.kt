package com.example.location

import com.example.data.local.entity.PlanTier
import com.example.data.local.entity.TrackPointEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

sealed interface TrackingStatus {
    data object Idle : TrackingStatus
    data object AcquiringPosition : TrackingStatus
    data object Recording : TrackingStatus
    data class Error(val message: String) : TrackingStatus
}

data class ActiveRideState(
    val status: TrackingStatus = TrackingStatus.Idle,
    val activeVehicleId: Long = 0L,
    val activeVehicleName: String = "",
    val activeVehicleColorIndex: Int = 0,
    val planTier: PlanTier = PlanTier.FREE,
    val startedAtMillis: Long = 0L,
    val livePoints: List<TrackPointEntity> = emptyList(),
    val hasDetectedNewRoad: Boolean = false,
) {
    val isTracking: Boolean
        get() = status is TrackingStatus.AcquiringPosition || status is TrackingStatus.Recording
}

data class PendingCompletedRide(
    val riderId: String,
    val vehicleId: Long,
    val vehicleName: String,
    val vehicleColorIndex: Int,
    val startedAtMillis: Long,
    val endedAtMillis: Long,
    val points: List<TrackPointEntity>,
)

data class PendingRideQuotaState(
    val pendingRide: PendingCompletedRide? = null,
    val showLimitSheet: Boolean = false,
    val savedCountAtBlock: Int = 20,
    val maxAllowed: Int = 20,
) {
    val hasPendingRide: Boolean
        get() = pendingRide != null
}

class TrackingStateHolder {
    private val _state = MutableStateFlow(ActiveRideState())
    val state: StateFlow<ActiveRideState> = _state.asStateFlow()

    private val _pendingQuotaState = MutableStateFlow(PendingRideQuotaState())
    val pendingQuotaState: StateFlow<PendingRideQuotaState> = _pendingQuotaState.asStateFlow()

    val isTracking: Boolean
        get() = _state.value.isTracking

    fun beginSession(
        vehicleId: Long,
        vehicleName: String,
        vehicleColorIndex: Int,
        planTier: PlanTier,
        startedAtMillis: Long,
    ) {
        _state.value = ActiveRideState(
            status = TrackingStatus.AcquiringPosition,
            activeVehicleId = vehicleId,
            activeVehicleName = vehicleName,
            activeVehicleColorIndex = vehicleColorIndex,
            planTier = planTier,
            startedAtMillis = startedAtMillis,
            livePoints = emptyList(),
            hasDetectedNewRoad = false,
        )
    }

    fun appendPoint(point: TrackPointEntity) {
        _state.update { current ->
            current.copy(
                status = TrackingStatus.Recording,
                livePoints = current.livePoints + point,
                hasDetectedNewRoad = current.hasDetectedNewRoad || point.isNewRoad,
            )
        }
    }

    fun reportError(message: String) {
        _state.update { current ->
            current.copy(status = TrackingStatus.Error(message))
        }
    }

    fun resetToIdle() {
        _state.value = ActiveRideState()
    }

    fun holdPendingRide(
        pendingRide: PendingCompletedRide,
        savedCount: Int,
        maxAllowed: Int,
    ) {
        _pendingQuotaState.value = PendingRideQuotaState(
            pendingRide = pendingRide,
            showLimitSheet = true,
            savedCountAtBlock = savedCount,
            maxAllowed = maxAllowed,
        )
    }

    fun dismissLimitSheetKeepPending() {
        _pendingQuotaState.update { current ->
            current.copy(showLimitSheet = false)
        }
    }

    fun reopenLimitSheet() {
        _pendingQuotaState.update { current ->
            if (current.pendingRide != null) {
                current.copy(showLimitSheet = true)
            } else {
                current
            }
        }
    }

    fun clearPendingRide() {
        _pendingQuotaState.value = PendingRideQuotaState()
    }
}
