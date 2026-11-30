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
import com.example.data.local.entity.PromotedOpenMapWithHints
import com.example.data.local.entity.PromotionStatus
import com.example.data.local.entity.PurchaseEntity
import com.example.data.local.entity.RideEntity
import com.example.data.local.entity.RideWithPoints
import com.example.data.local.entity.RiderEntity
import com.example.data.local.entity.RouteHintEntity
import com.example.data.local.entity.RoutePromotionEntity
import com.example.data.local.entity.TrackPointEntity
import com.example.data.local.entity.VehicleEntity
import com.example.domain.PlanEntitlementResolver
import com.example.domain.PromotionQuote
import com.example.location.PendingCompletedRide
import com.example.location.TrackingStateHolder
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

    suspend fun getRiderOrDefault(riderId: String = RiderDefaults.LOCAL_RIDER_ID): RiderEntity {
        return riderDao.getRider(riderId) ?: RiderEntity(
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

    suspend fun updateProfile(
        displayName: String,
        email: String,
        riderId: String = RiderDefaults.LOCAL_RIDER_ID,
    ) {
        ensureLocalRiderExists(riderId)
        val trimmedName = displayName.trim().ifBlank { RiderDefaults.DEFAULT_RIDER_NAME }
        val trimmedEmail = email.trim()
        riderDao.updateProfile(
            riderId = riderId,
            displayName = trimmedName,
            email = trimmedEmail,
        )
    }

    suspend fun setPlan(
        plan: PlanTier,
        riderId: String = RiderDefaults.LOCAL_RIDER_ID,
    ) {
        ensureLocalRiderExists(riderId)
        if (plan == PlanTier.FREE) {
            riderDao.updateSubscription(
                riderId = riderId,
                plan = PlanTier.FREE,
                subscriptionStartedAtMillis = null,
                planExpiresAtMillis = null,
            )
        } else {
            riderDao.updatePlan(riderId, plan)
        }
    }

    suspend fun activateProSubscription(
        startsAtMillis: Long = System.currentTimeMillis(),
        expiresAtMillis: Long? = null,
        riderId: String = RiderDefaults.LOCAL_RIDER_ID,
    ) {
        ensureLocalRiderExists(riderId)
        riderDao.updateSubscription(
            riderId = riderId,
            plan = PlanTier.PRO,
            subscriptionStartedAtMillis = startsAtMillis,
            planExpiresAtMillis = expiresAtMillis,
        )
    }

    suspend fun simulateExpiredProDowngrade(
        nowMillis: Long = System.currentTimeMillis(),
        riderId: String = RiderDefaults.LOCAL_RIDER_ID,
    ) {
        ensureLocalRiderExists(riderId)
        riderDao.updateSubscription(
            riderId = riderId,
            plan = PlanTier.PRO,
            subscriptionStartedAtMillis = nowMillis - TimeUnit.DAYS.toMillis(31),
            planExpiresAtMillis = nowMillis - TimeUnit.MINUTES.toMillis(1),
        )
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
        nowMillis: Long = System.currentTimeMillis(),
    ): AddVehicleResult {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return AddVehicleResult.EmptyName

        riderRepository.ensureLocalRiderExists(riderId)
        val rider = riderRepository.getRiderOrDefault(riderId)
        val entitlement = PlanEntitlementResolver.resolve(rider.copy(plan = plan), nowMillis)
        val existingCount = vehicleDao.getVehicleCount(riderId)
        if (existingCount >= entitlement.maxVehicles) {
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
                createdAtMillis = nowMillis,
            ),
        )
        return AddVehicleResult.Success(insertedId)
    }

    suspend fun setActiveVehicle(
        vehicleId: Long,
        riderId: String = RiderDefaults.LOCAL_RIDER_ID,
        nowMillis: Long = System.currentTimeMillis(),
    ): Boolean {
        val rider = riderRepository.getRiderOrDefault(riderId)
        val entitlement = PlanEntitlementResolver.resolve(rider, nowMillis)
        val vehiclesInOrder = vehicleDao.getVehicles(riderId)
        val targetIndex = vehiclesInOrder.indexOfFirst { it.id == vehicleId }
        if (targetIndex < 0) return false
        if (PlanEntitlementResolver.isVehicleReadOnly(entitlement, targetIndex)) {
            return false
        }
        vehicleDao.setActiveVehicle(riderId, vehicleId)
        return true
    }

    suspend fun deleteVehicle(vehicleId: Long) {
        vehicleDao.deleteVehicle(vehicleId)
    }
}

sealed interface SaveRideOutcome {
    data class Saved(val rideId: Long) : SaveRideOutcome
    data class QuotaReached(
        val savedCount: Int,
        val maxAllowed: Int,
        val pendingRide: PendingCompletedRide,
    ) : SaveRideOutcome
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

    fun observeSavedRideCount(riderId: String = RiderDefaults.LOCAL_RIDER_ID): Flow<Int> =
        rideDao.observeSavedRideCount(riderId)

    suspend fun getSavedRideCount(riderId: String = RiderDefaults.LOCAL_RIDER_ID): Int =
        rideDao.getSavedRideCount(riderId)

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

    suspend fun attemptSaveCompletedRide(
        vehicleId: Long,
        vehicleName: String,
        vehicleColorIndex: Int,
        startedAtMillis: Long,
        endedAtMillis: Long,
        points: List<TrackPointEntity>,
        trackingStateHolder: TrackingStateHolder,
        riderId: String = RiderDefaults.LOCAL_RIDER_ID,
        nowMillis: Long = System.currentTimeMillis(),
    ): SaveRideOutcome {
        riderRepository.ensureLocalRiderExists(riderId)
        val rider = riderRepository.getRiderOrDefault(riderId)
        val entitlement = PlanEntitlementResolver.resolve(rider, nowMillis)
        val savedCount = rideDao.getSavedRideCount(riderId)

        if (!PlanEntitlementResolver.canSaveNewRide(entitlement, savedCount)) {
            val pendingRide = PendingCompletedRide(
                riderId = riderId,
                vehicleId = vehicleId,
                vehicleName = vehicleName,
                vehicleColorIndex = vehicleColorIndex,
                startedAtMillis = startedAtMillis,
                endedAtMillis = endedAtMillis,
                points = points,
            )
            trackingStateHolder.holdPendingRide(
                pendingRide = pendingRide,
                savedCount = savedCount,
                maxAllowed = entitlement.maxSavedRides,
            )
            return SaveRideOutcome.QuotaReached(
                savedCount = savedCount,
                maxAllowed = entitlement.maxSavedRides,
                pendingRide = pendingRide,
            )
        }

        val rideId = saveCompletedRide(
            vehicleId = vehicleId,
            vehicleName = vehicleName,
            vehicleColorIndex = vehicleColorIndex,
            startedAtMillis = startedAtMillis,
            endedAtMillis = endedAtMillis,
            points = points,
            plan = entitlement.effectivePlan,
            riderId = riderId,
        )
        trackingStateHolder.clearPendingRide()
        return SaveRideOutcome.Saved(rideId)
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

    suspend fun deleteRide(rideId: Long) {
        rideDao.deleteRide(rideId)
    }

    suspend fun deleteRides(rideIds: List<Long>) {
        if (rideIds.isNotEmpty()) {
            rideDao.deleteRides(rideIds)
        }
    }

    suspend fun deleteRidesAndFlushPending(
        rideIds: List<Long>,
        trackingStateHolder: TrackingStateHolder,
    ): Long? {
        if (rideIds.isNotEmpty()) {
            rideDao.deleteRides(rideIds)
        }
        return flushPendingRideIfAllowed(trackingStateHolder)
    }

    suspend fun flushPendingRideIfAllowed(
        trackingStateHolder: TrackingStateHolder,
        nowMillis: Long = System.currentTimeMillis(),
    ): Long? {
        val pending = trackingStateHolder.pendingQuotaState.value.pendingRide ?: return null
        val rider = riderRepository.getRiderOrDefault(pending.riderId)
        val entitlement = PlanEntitlementResolver.resolve(rider, nowMillis)
        val currentCount = rideDao.getSavedRideCount(pending.riderId)
        if (!PlanEntitlementResolver.canSaveNewRide(entitlement, currentCount)) {
            return null
        }

        val savedId = saveCompletedRide(
            vehicleId = pending.vehicleId,
            vehicleName = pending.vehicleName,
            vehicleColorIndex = pending.vehicleColorIndex,
            startedAtMillis = pending.startedAtMillis,
            endedAtMillis = pending.endedAtMillis,
            points = pending.points,
            plan = entitlement.effectivePlan,
            riderId = pending.riderId,
        )
        trackingStateHolder.clearPendingRide()
        return savedId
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
    private val riderRepository: RiderRepository? = null,
) {
    fun observeAllOpenMaps(): Flow<List<OpenMapWithHints>> =
        openMapDao.observeAllOpenMapsWithHints()

    fun observePromotedOpenMaps(
        nowMillis: Long = System.currentTimeMillis(),
    ): Flow<List<PromotedOpenMapWithHints>> =
        openMapDao.observePromotedOpenMapsWithHints(nowMillis)

    fun observeSellerPublishedMaps(
        sellerRiderId: String = RiderDefaults.LOCAL_RIDER_ID,
    ): Flow<List<OpenMapEntity>> =
        openMapDao.observePublishedOpenMapsBySeller(sellerRiderId)

    fun observeActivePromotionsForSeller(
        sellerRiderId: String = RiderDefaults.LOCAL_RIDER_ID,
        nowMillis: Long = System.currentTimeMillis(),
    ): Flow<List<RoutePromotionEntity>> =
        openMapDao.observeActivePromotionsForSeller(sellerRiderId, nowMillis)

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
        riderRepository?.ensureLocalRiderExists(openerRiderId)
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

    suspend fun promoteOpenMap(
        openMapId: Long,
        sellerRiderId: String,
        durationDays: Int,
        quote: PromotionQuote,
        startsAtMillis: Long = System.currentTimeMillis(),
    ): Long {
        riderRepository?.ensureLocalRiderExists(sellerRiderId)
        openMapDao.expireStalePromotions(startsAtMillis)
        val expiresAtMillis = startsAtMillis + TimeUnit.DAYS.toMillis(durationDays.toLong())
        return openMapDao.insertPromotion(
            RoutePromotionEntity(
                openMapId = openMapId,
                sellerRiderId = sellerRiderId,
                durationDays = durationDays,
                normalFeeAmount = quote.normalFee,
                discountAmount = quote.discountAmount,
                finalPaidAmount = quote.finalFee,
                startsAtMillis = startsAtMillis,
                expiresAtMillis = expiresAtMillis,
                status = PromotionStatus.ACTIVE,
            ),
        )
    }

    suspend fun expireStalePromotions(nowMillis: Long = System.currentTimeMillis()) {
        openMapDao.expireStalePromotions(nowMillis)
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
