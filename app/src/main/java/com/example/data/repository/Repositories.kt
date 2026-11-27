package com.example.data.repository

import com.example.data.local.dao.OfflineMapDao
import com.example.data.local.dao.OpenMapDao
import com.example.data.local.dao.RideDao
import com.example.data.local.dao.RiderDao
import com.example.data.local.dao.VehicleDao
import com.example.data.local.entity.BackupStatus
import com.example.data.local.entity.OfflineMapRegionEntity
import com.example.data.local.entity.OfflineRegionStatus
import com.example.data.local.entity.OpenMapEntity
import com.example.data.local.entity.OpenMapWithHints
import com.example.data.local.entity.PlanTier
import com.example.data.local.entity.PurchaseEntity
import com.example.data.local.entity.RideEntity
import com.example.data.local.entity.RideWithPoints
import com.example.data.local.entity.RiderEntity
import com.example.data.local.entity.RouteHintEntity
import com.example.data.local.entity.TrackPointEntity
import com.example.data.local.entity.VehicleEntity
import com.example.ui.theme.MapColors
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.concurrent.TimeUnit

object RiderDefaults {
    const val LOCAL_RIDER_ID = "local_rider"
    const val DEFAULT_RIDER_NAME = "Rider"
    const val FREE_HISTORY_DAYS = 30L
}

class RiderRepository(
    private val riderDao: RiderDao,
) {
    fun observeRider(riderId: String = RiderDefaults.LOCAL_RIDER_ID): Flow<RiderEntity> =
        riderDao.observeRider(riderId).map { existing ->
            existing ?: RiderEntity(
                id = riderId,
                displayName = RiderDefaults.DEFAULT_RIDER_NAME,
                plan = PlanTier.FREE,
            )
        }

    suspend fun ensureLocalRiderExists(riderId: String = RiderDefaults.LOCAL_RIDER_ID) {
        if (riderDao.getRider(riderId) == null) {
            riderDao.upsertRider(
                RiderEntity(
                    id = riderId,
                    displayName = RiderDefaults.DEFAULT_RIDER_NAME,
                    plan = PlanTier.FREE,
                ),
            )
        }
    }

    suspend fun setPlan(
        plan: PlanTier,
        riderId: String = RiderDefaults.LOCAL_RIDER_ID,
    ) {
        ensureLocalRiderExists(riderId)
        riderDao.updatePlan(riderId, plan)
    }
}

sealed interface AddVehicleResult {
    data class Success(val vehicleId: Long) : AddVehicleResult
    data object ProRequiredForMultipleVehicles : AddVehicleResult
    data object EmptyName : AddVehicleResult
}

class VehicleRepository(
    private val vehicleDao: VehicleDao,
    private val riderRepository: RiderRepository,
) {
    fun observeVehicles(riderId: String = RiderDefaults.LOCAL_RIDER_ID): Flow<List<VehicleEntity>> =
        vehicleDao.observeVehicles(riderId)

    fun observeActiveVehicle(riderId: String = RiderDefaults.LOCAL_RIDER_ID): Flow<VehicleEntity?> =
        vehicleDao.observeActiveVehicle(riderId)

    suspend fun getActiveVehicle(riderId: String = RiderDefaults.LOCAL_RIDER_ID): VehicleEntity? =
        vehicleDao.getActiveVehicle(riderId)

    suspend fun addVehicle(
        name: String,
        plan: PlanTier,
        riderId: String = RiderDefaults.LOCAL_RIDER_ID,
    ): AddVehicleResult {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return AddVehicleResult.EmptyName

        riderRepository.ensureLocalRiderExists(riderId)
        val existingCount = vehicleDao.getVehicleCount(riderId)
        if (plan == PlanTier.FREE && existingCount >= 1) {
            return AddVehicleResult.ProRequiredForMultipleVehicles
        }

        val assignedColorIndex = existingCount % MapColors.Vehicles.size
        val shouldActivate = existingCount == 0
        val insertedId = vehicleDao.insertVehicle(
            VehicleEntity(
                riderId = riderId,
                name = trimmed,
                colorIndex = assignedColorIndex,
                isActive = shouldActivate,
                createdAtMillis = System.currentTimeMillis(),
            ),
        )
        return AddVehicleResult.Success(insertedId)
    }

    suspend fun setActiveVehicle(
        vehicleId: Long,
        riderId: String = RiderDefaults.LOCAL_RIDER_ID,
    ) {
        vehicleDao.setActiveVehicle(riderId, vehicleId)
    }

    suspend fun deleteVehicle(vehicleId: Long) {
        vehicleDao.deleteVehicle(vehicleId)
    }
}

class RideRepository(
    private val rideDao: RideDao,
    private val riderRepository: RiderRepository,
) {
    fun freeCutoffMillis(nowMillis: Long = System.currentTimeMillis()): Long =
        nowMillis - TimeUnit.DAYS.toMillis(RiderDefaults.FREE_HISTORY_DAYS)

    fun observeRides(
        plan: PlanTier,
        riderId: String = RiderDefaults.LOCAL_RIDER_ID,
        nowMillis: Long = System.currentTimeMillis(),
    ): Flow<List<RideEntity>> =
        when (plan) {
            PlanTier.FREE -> rideDao.observeRidesSince(riderId, freeCutoffMillis(nowMillis))
            PlanTier.PRO -> rideDao.observeAllRides(riderId)
        }

    fun observeRidesWithPoints(
        plan: PlanTier,
        riderId: String = RiderDefaults.LOCAL_RIDER_ID,
        nowMillis: Long = System.currentTimeMillis(),
    ): Flow<List<RideWithPoints>> =
        when (plan) {
            PlanTier.FREE -> rideDao.observeRidesWithPointsSince(riderId, freeCutoffMillis(nowMillis))
            PlanTier.PRO -> rideDao.observeAllRidesWithPoints(riderId)
        }

    suspend fun getRideWithPoints(rideId: Long): RideWithPoints? =
        rideDao.getRideWithPoints(rideId)

    suspend fun getHistoricalPointsForComparison(
        plan: PlanTier,
        riderId: String = RiderDefaults.LOCAL_RIDER_ID,
        nowMillis: Long = System.currentTimeMillis(),
    ): List<TrackPointEntity> =
        when (plan) {
            PlanTier.FREE -> rideDao.getHistoricalPointsSince(riderId, freeCutoffMillis(nowMillis))
            PlanTier.PRO -> rideDao.getAllHistoricalPoints(riderId)
        }

    suspend fun saveCompletedRide(
        vehicleId: Long,
        vehicleName: String,
        vehicleColorIndex: Int,
        startedAtMillis: Long,
        endedAtMillis: Long,
        points: List<TrackPointEntity>,
        plan: PlanTier,
        riderId: String = RiderDefaults.LOCAL_RIDER_ID,
    ): Long {
        riderRepository.ensureLocalRiderExists(riderId)
        val hasNewRoads = points.any { it.isNewRoad }
        val backupStatus = if (plan == PlanTier.PRO) {
            BackupStatus.PENDING
        } else {
            BackupStatus.LOCAL_ONLY
        }
        val ride = RideEntity(
            riderId = riderId,
            vehicleId = vehicleId,
            vehicleName = vehicleName,
            vehicleColorIndex = vehicleColorIndex,
            startedAtMillis = startedAtMillis,
            endedAtMillis = endedAtMillis,
            hasNewRoads = hasNewRoads,
            backupStatus = backupStatus,
        )
        return rideDao.saveCompletedRide(ride, points)
    }

    suspend fun updateBackupStatus(rideId: Long, status: BackupStatus) {
        rideDao.updateBackupStatus(rideId, status)
    }

    suspend fun getRidesNeedingBackup(
        riderId: String = RiderDefaults.LOCAL_RIDER_ID,
    ): List<RideEntity> = rideDao.getRidesNeedingBackup(riderId)
}

class OpenMapRepository(
    private val openMapDao: OpenMapDao,
) {
    fun observeAllOpenMaps(): Flow<List<OpenMapWithHints>> =
        openMapDao.observeAllOpenMapsWithHints()

    fun observeOpenMap(openMapId: Long): Flow<OpenMapWithHints?> =
        openMapDao.observeOpenMapWithHints(openMapId)

    fun observePurchasedMapIds(
        riderId: String = RiderDefaults.LOCAL_RIDER_ID,
    ): Flow<Set<Long>> =
        openMapDao.observePurchasedOpenMapIds(riderId).map { it.toSet() }

    fun observePurchases(
        riderId: String = RiderDefaults.LOCAL_RIDER_ID,
    ): Flow<List<PurchaseEntity>> = openMapDao.observePurchasesForRider(riderId)

    suspend fun publishOpenMap(
        title: String,
        openerName: String,
        sourceRideId: Long,
        openerPriceAmount: Long,
        appTaxAmount: Long,
        hints: List<RouteHintEntity>,
        openerRiderId: String = RiderDefaults.LOCAL_RIDER_ID,
    ): Long {
        val openMap = OpenMapEntity(
            title = title.trim(),
            openerRiderId = openerRiderId,
            openerName = openerName,
            sourceRideId = sourceRideId,
            openerPriceAmount = openerPriceAmount,
            appTaxAmount = appTaxAmount,
            createdAtMillis = System.currentTimeMillis(),
        )
        return openMapDao.publishOpenMap(openMap, hints)
    }

    suspend fun recordPurchase(
        openMapId: Long,
        openerPricePaid: Long,
        appTaxPaid: Long,
        buyerRiderId: String = RiderDefaults.LOCAL_RIDER_ID,
    ): Long {
        return openMapDao.insertPurchase(
            PurchaseEntity(
                openMapId = openMapId,
                buyerRiderId = buyerRiderId,
                openerPricePaid = openerPricePaid,
                appTaxPaid = appTaxPaid,
                totalPaid = openerPricePaid + appTaxPaid,
                purchasedAtMillis = System.currentTimeMillis(),
            ),
        )
    }
}

class OfflineMapRepository(
    private val offlineMapDao: OfflineMapDao,
) {
    fun observeRegions(): Flow<List<OfflineMapRegionEntity>> = offlineMapDao.observeRegions()

    suspend fun upsertRegion(region: OfflineMapRegionEntity): Long =
        offlineMapDao.upsertRegion(region)

    suspend fun updateDownloadState(
        regionId: Long,
        status: OfflineRegionStatus,
        progressPercent: Int,
    ) {
        offlineMapDao.updateDownloadState(
            regionId = regionId,
            status = status,
            progressPercent = progressPercent,
            updatedAtMillis = System.currentTimeMillis(),
        )
    }
}
