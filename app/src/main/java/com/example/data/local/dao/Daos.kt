package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.local.entity.BackupStatus
import com.example.data.local.entity.CommunitySyncStatus
import com.example.data.local.entity.CrewEntity
import com.example.data.local.entity.CrewFavoriteRouteEntity
import com.example.data.local.entity.CrewMemberEntity
import com.example.data.local.entity.CrewWithDetails
import com.example.data.local.entity.DawnCallEntity
import com.example.data.local.entity.DawnCallRsvpEntity
import com.example.data.local.entity.DawnCallWithRsvps
import com.example.data.local.entity.OfflineMapRegionEntity
import com.example.data.local.entity.OfflineRegionStatus
import com.example.data.local.entity.OpenMapEntity
import com.example.data.local.entity.OpenMapWithHints
import com.example.data.local.entity.PlanTier
import com.example.data.local.entity.PromotedOpenMapWithHints
import com.example.data.local.entity.PurchaseEntity
import com.example.data.local.entity.RideEntity
import com.example.data.local.entity.RideWithPoints
import com.example.data.local.entity.RiderEntity
import com.example.data.local.entity.RouteAttemptEntity
import com.example.data.local.entity.RouteHintEntity
import com.example.data.local.entity.RoutePromotionEntity
import com.example.data.local.entity.RouteReviewEntity
import com.example.data.local.entity.TrackPointEntity
import com.example.data.local.entity.VehicleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RiderDao {
    @Query("SELECT * FROM riders WHERE id = :riderId LIMIT 1")
    fun observeRider(riderId: String): Flow<RiderEntity?>

    @Query("SELECT * FROM riders WHERE id = :riderId LIMIT 1")
    suspend fun getRider(riderId: String): RiderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRider(rider: RiderEntity)

    @Query("UPDATE riders SET plan = :plan WHERE id = :riderId")
    suspend fun updatePlan(riderId: String, plan: PlanTier)

    @Query("UPDATE riders SET displayName = :displayName, email = :email WHERE id = :riderId")
    suspend fun updateProfile(riderId: String, displayName: String, email: String)

    @Query(
        "UPDATE riders SET plan = :plan, subscriptionStartedAtMillis = :subscriptionStartedAtMillis, " +
            "planExpiresAtMillis = :planExpiresAtMillis WHERE id = :riderId",
    )
    suspend fun updateSubscription(
        riderId: String,
        plan: PlanTier,
        subscriptionStartedAtMillis: Long?,
        planExpiresAtMillis: Long?,
    )
}

@Dao
interface VehicleDao {
    @Query("SELECT * FROM vehicles WHERE riderId = :riderId ORDER BY createdAtMillis ASC")
    fun observeVehicles(riderId: String): Flow<List<VehicleEntity>>

    @Query("SELECT * FROM vehicles WHERE riderId = :riderId ORDER BY createdAtMillis ASC")
    suspend fun getVehicles(riderId: String): List<VehicleEntity>

    @Query("SELECT * FROM vehicles WHERE riderId = :riderId AND isActive = 1 LIMIT 1")
    fun observeActiveVehicle(riderId: String): Flow<VehicleEntity?>

    @Query("SELECT * FROM vehicles WHERE riderId = :riderId AND isActive = 1 LIMIT 1")
    suspend fun getActiveVehicle(riderId: String): VehicleEntity?

    @Query("SELECT COUNT(*) FROM vehicles WHERE riderId = :riderId")
    suspend fun getVehicleCount(riderId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVehicle(vehicle: VehicleEntity): Long

    @Query("UPDATE vehicles SET isActive = 0 WHERE riderId = :riderId")
    suspend fun clearActiveForRider(riderId: String)

    @Query("UPDATE vehicles SET isActive = 1 WHERE id = :vehicleId")
    suspend fun markActive(vehicleId: Long)

    @Transaction
    suspend fun setActiveVehicle(riderId: String, vehicleId: Long) {
        clearActiveForRider(riderId)
        markActive(vehicleId)
    }

    @Query("DELETE FROM vehicles WHERE id = :vehicleId")
    suspend fun deleteVehicle(vehicleId: Long)
}

@Dao
interface RideDao {
    // Pro tier: lifetime route history
    @Query("SELECT * FROM rides WHERE riderId = :riderId ORDER BY startedAtMillis DESC")
    fun observeAllRides(riderId: String): Flow<List<RideEntity>>

    @Query("SELECT * FROM rides WHERE riderId = :riderId ORDER BY startedAtMillis DESC")
    suspend fun getAllRidesSnapshot(riderId: String): List<RideEntity>

    // Free tier: local history filtered to the last 30 days
    @Query(
        "SELECT * FROM rides WHERE riderId = :riderId AND startedAtMillis >= :minStartedAtMillis " +
            "ORDER BY startedAtMillis DESC",
    )
    fun observeRidesSince(riderId: String, minStartedAtMillis: Long): Flow<List<RideEntity>>

    @Transaction
    @Query("SELECT * FROM rides WHERE riderId = :riderId ORDER BY startedAtMillis DESC")
    fun observeAllRidesWithPoints(riderId: String): Flow<List<RideWithPoints>>

    @Transaction
    @Query(
        "SELECT * FROM rides WHERE riderId = :riderId AND startedAtMillis >= :minStartedAtMillis " +
            "ORDER BY startedAtMillis DESC",
    )
    fun observeRidesWithPointsSince(
        riderId: String,
        minStartedAtMillis: Long,
    ): Flow<List<RideWithPoints>>

    @Transaction
    @Query("SELECT * FROM rides WHERE id = :rideId LIMIT 1")
    suspend fun getRideWithPoints(rideId: Long): RideWithPoints?

    @Query("SELECT COUNT(*) FROM rides WHERE riderId = :riderId")
    fun observeSavedRideCount(riderId: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM rides WHERE riderId = :riderId")
    suspend fun getSavedRideCount(riderId: String): Int

    @Query("DELETE FROM rides WHERE id = :rideId")
    suspend fun deleteRide(rideId: Long)

    @Query("DELETE FROM rides WHERE id IN (:rideIds)")
    suspend fun deleteRides(rideIds: List<Long>)

    // Historical track points for FR-02 unexplored route comparison (Pro: all time)
    @Query(
        "SELECT tp.* FROM track_points tp INNER JOIN rides r ON tp.rideId = r.id " +
            "WHERE r.riderId = :riderId",
    )
    suspend fun getAllHistoricalPoints(riderId: String): List<TrackPointEntity>

    // Historical track points for FR-02 unexplored route comparison (Free: last 30 days)
    @Query(
        "SELECT tp.* FROM track_points tp INNER JOIN rides r ON tp.rideId = r.id " +
            "WHERE r.riderId = :riderId AND r.startedAtMillis >= :minStartedAtMillis",
    )
    suspend fun getHistoricalPointsSince(
        riderId: String,
        minStartedAtMillis: Long,
    ): List<TrackPointEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRide(ride: RideEntity): Long

    @Update
    suspend fun updateRide(ride: RideEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrackPoints(points: List<TrackPointEntity>)

    @Transaction
    suspend fun saveCompletedRide(
        ride: RideEntity,
        points: List<TrackPointEntity>,
    ): Long {
        val rideId = insertRide(ride)
        if (points.isNotEmpty()) {
            insertTrackPoints(points.map { it.copy(rideId = rideId) })
        }
        return rideId
    }

    @Query("UPDATE rides SET backupStatus = :status WHERE id = :rideId")
    suspend fun updateBackupStatus(rideId: Long, status: BackupStatus)

    @Query(
        "SELECT * FROM rides WHERE riderId = :riderId AND backupStatus IN ('PENDING', 'FAILED') " +
            "ORDER BY startedAtMillis ASC",
    )
    suspend fun getRidesNeedingBackup(riderId: String): List<RideEntity>
}

@Dao
interface OpenMapDao {
    @Transaction
    @Query("SELECT * FROM open_maps ORDER BY createdAtMillis DESC")
    fun observeAllOpenMapsWithHints(): Flow<List<OpenMapWithHints>>

    @Transaction
    @Query(
        "SELECT om.*, " +
            "CASE WHEN COUNT(rp.id) > 0 THEN 1 ELSE 0 END AS isPromotedActive, " +
            "MAX(rp.startsAtMillis) AS promotedAtMillis, " +
            "MAX(rp.expiresAtMillis) AS promotionExpiresAtMillis " +
            "FROM open_maps om " +
            "LEFT JOIN route_promotions rp ON rp.openMapId = om.id " +
            "AND rp.status = 'ACTIVE' AND rp.expiresAtMillis > :nowMillis " +
            "GROUP BY om.id " +
            "ORDER BY isPromotedActive DESC, promotedAtMillis DESC, om.createdAtMillis DESC",
    )
    fun observePromotedOpenMapsWithHints(nowMillis: Long): Flow<List<PromotedOpenMapWithHints>>

    @Query("SELECT * FROM open_maps WHERE openerRiderId = :riderId ORDER BY createdAtMillis DESC")
    fun observePublishedOpenMapsBySeller(riderId: String): Flow<List<OpenMapEntity>>

    @Query(
        "SELECT * FROM route_promotions WHERE sellerRiderId = :riderId " +
            "AND status = 'ACTIVE' AND expiresAtMillis > :nowMillis " +
            "ORDER BY startsAtMillis DESC",
    )
    fun observeActivePromotionsForSeller(
        riderId: String,
        nowMillis: Long,
    ): Flow<List<RoutePromotionEntity>>

    @Transaction
    @Query("SELECT * FROM open_maps WHERE id = :openMapId LIMIT 1")
    fun observeOpenMapWithHints(openMapId: Long): Flow<OpenMapWithHints?>

    @Query("SELECT * FROM open_maps WHERE id = :openMapId LIMIT 1")
    suspend fun getOpenMap(openMapId: Long): OpenMapEntity?

    @Query("SELECT openMapId FROM purchases WHERE buyerRiderId = :riderId")
    fun observePurchasedOpenMapIds(riderId: String): Flow<List<Long>>

    @Query("SELECT * FROM purchases WHERE buyerRiderId = :riderId ORDER BY purchasedAtMillis DESC")
    fun observePurchasesForRider(riderId: String): Flow<List<PurchaseEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOpenMap(openMap: OpenMapEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHints(hints: List<RouteHintEntity>)

    @Transaction
    suspend fun publishOpenMap(
        openMap: OpenMapEntity,
        hints: List<RouteHintEntity>,
    ): Long {
        val openMapId = insertOpenMap(openMap)
        if (hints.isNotEmpty()) {
            insertHints(hints.map { it.copy(openMapId = openMapId) })
        }
        return openMapId
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPromotion(promotion: RoutePromotionEntity): Long

    @Query(
        "UPDATE route_promotions SET status = 'EXPIRED' " +
            "WHERE status = 'ACTIVE' AND expiresAtMillis <= :nowMillis",
    )
    suspend fun expireStalePromotions(nowMillis: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPurchase(purchase: PurchaseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRouteAttempt(attempt: RouteAttemptEntity): Long

    @Query(
        "SELECT * FROM route_attempts WHERE openMapId = :openMapId " +
            "ORDER BY isVerifiedFinisher DESC, durationMillis ASC, recordedAtMillis ASC",
    )
    fun getLeaderboardForOpenMap(openMapId: Long): Flow<List<RouteAttemptEntity>>

    @Query(
        "SELECT * FROM route_attempts WHERE openMapId = :openMapId " +
            "ORDER BY isVerifiedFinisher DESC, durationMillis ASC, recordedAtMillis ASC",
    )
    suspend fun getLeaderboardSnapshotForOpenMap(openMapId: Long): List<RouteAttemptEntity>

    @Query(
        "SELECT * FROM route_attempts WHERE openMapId = :openMapId AND riderId = :riderId " +
            "ORDER BY isVerifiedFinisher DESC, durationMillis ASC, recordedAtMillis ASC LIMIT 1",
    )
    suspend fun getBestAttemptForRider(openMapId: Long, riderId: String): RouteAttemptEntity?

    @Query(
        "SELECT * FROM route_attempts WHERE openMapId = :openMapId AND rideId = :rideId LIMIT 1",
    )
    suspend fun getAttemptByOpenMapAndRide(openMapId: Long, rideId: Long): RouteAttemptEntity?

    @Query(
        "SELECT * FROM route_attempts WHERE rideId = :rideId " +
            "ORDER BY isVerifiedFinisher DESC, matchPercent DESC, durationMillis ASC",
    )
    suspend fun getAttemptsForRide(rideId: Long): List<RouteAttemptEntity>

    @Query("SELECT * FROM open_maps WHERE sourceRideId = :sourceRideId LIMIT 1")
    suspend fun getOpenMapBySourceRideId(sourceRideId: Long): OpenMapEntity?

    @Query("SELECT * FROM open_maps WHERE id = :openMapId LIMIT 1")
    suspend fun getOpenMapByIdSnapshot(openMapId: Long): OpenMapEntity?

    @Query(
        "SELECT DISTINCT om.* FROM open_maps om " +
            "LEFT JOIN purchases p ON p.openMapId = om.id AND p.buyerRiderId = :riderId " +
            "WHERE om.openerRiderId = :riderId OR p.id IS NOT NULL",
    )
    suspend fun getAccessibleOpenMapsForRider(riderId: String): List<OpenMapEntity>

    @Query("SELECT COUNT(*) FROM open_maps")
    suspend fun getOpenMapCount(): Int

    @Query("SELECT COUNT(*) FROM route_attempts WHERE openMapId = :openMapId")
    suspend fun getAttemptCountForOpenMap(openMapId: Long): Int
}

@Dao
interface OfflineMapDao {
    @Query("SELECT * FROM offline_map_regions ORDER BY regionName ASC")
    fun observeRegions(): Flow<List<OfflineMapRegionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRegion(region: OfflineMapRegionEntity): Long

    @Query(
        "UPDATE offline_map_regions SET status = :status, progressPercent = :progressPercent, " +
            "updatedAtMillis = :updatedAtMillis WHERE id = :regionId",
    )
    suspend fun updateDownloadState(
        regionId: Long,
        status: OfflineRegionStatus,
        progressPercent: Int,
        updatedAtMillis: Long,
    )
}

@Dao
interface CommunityDao {
    @Transaction
    @Query("SELECT * FROM crews ORDER BY createdAtMillis DESC")
    fun observeAllCrewsWithDetails(): Flow<List<CrewWithDetails>>

    @Transaction
    @Query(
        "SELECT c.* FROM crews c " +
            "INNER JOIN crew_members cm ON cm.crewId = c.id " +
            "WHERE cm.riderId = :riderId " +
            "ORDER BY cm.joinedAtMillis DESC",
    )
    fun observeJoinedCrewsWithDetails(riderId: String): Flow<List<CrewWithDetails>>

    @Transaction
    @Query("SELECT * FROM crews WHERE id = :crewId LIMIT 1")
    fun observeCrewWithDetails(crewId: Long): Flow<CrewWithDetails?>

    @Query("SELECT * FROM crews WHERE id = :crewId LIMIT 1")
    suspend fun getCrew(crewId: Long): CrewEntity?

    @Query("SELECT * FROM crews WHERE UPPER(inviteCode) = UPPER(:inviteCode) LIMIT 1")
    suspend fun getCrewByInviteCode(inviteCode: String): CrewEntity?

    @Query("SELECT COUNT(*) FROM crews")
    suspend fun getCrewCount(): Int

    @Query("SELECT COUNT(*) FROM crew_members WHERE riderId = :riderId")
    suspend fun getJoinedCrewCount(riderId: String): Int

    @Query("SELECT * FROM crew_members WHERE crewId = :crewId AND riderId = :riderId LIMIT 1")
    suspend fun getCrewMember(crewId: Long, riderId: String): CrewMemberEntity?

    @Query("SELECT * FROM crew_members WHERE crewId = :crewId ORDER BY role ASC, joinedAtMillis ASC")
    fun observeCrewMembers(crewId: Long): Flow<List<CrewMemberEntity>>

    @Query("DELETE FROM crew_members WHERE crewId = :crewId AND riderId = :riderId")
    suspend fun removeCrewMember(crewId: Long, riderId: String)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCrew(crew: CrewEntity): Long

    @Query("UPDATE crews SET inviteCode = :inviteCode, syncStatus = :syncStatus WHERE id = :crewId")
    suspend fun updateInviteCode(
        crewId: Long,
        inviteCode: String,
        syncStatus: CommunitySyncStatus = CommunitySyncStatus.PENDING,
    )

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCrewMember(member: CrewMemberEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavoriteRoute(route: CrewFavoriteRouteEntity): Long

    @Query("SELECT * FROM crew_favorite_routes WHERE crewId = :crewId ORDER BY createdAtMillis DESC")
    fun observeFavoriteRoutes(crewId: Long): Flow<List<CrewFavoriteRouteEntity>>

    @Transaction
    @Query("SELECT * FROM dawn_calls ORDER BY departureAtMillis ASC")
    fun observeAllDawnCallsWithRsvps(): Flow<List<DawnCallWithRsvps>>

    @Transaction
    @Query(
        "SELECT dc.* FROM dawn_calls dc " +
            "INNER JOIN crew_members cm ON cm.crewId = dc.crewId " +
            "WHERE cm.riderId = :riderId " +
            "ORDER BY dc.departureAtMillis ASC",
    )
    fun observeJoinedDawnCallsWithRsvps(riderId: String): Flow<List<DawnCallWithRsvps>>

    @Transaction
    @Query("SELECT * FROM dawn_calls WHERE crewId = :crewId ORDER BY departureAtMillis ASC")
    fun observeDawnCallsForCrew(crewId: Long): Flow<List<DawnCallWithRsvps>>

    @Transaction
    @Query("SELECT * FROM dawn_calls WHERE id = :dawnCallId LIMIT 1")
    fun observeDawnCallWithRsvps(dawnCallId: Long): Flow<DawnCallWithRsvps?>

    @Query("SELECT * FROM dawn_calls WHERE id = :dawnCallId LIMIT 1")
    suspend fun getDawnCall(dawnCallId: Long): DawnCallEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDawnCall(dawnCall: DawnCallEntity): Long

    @Query("SELECT * FROM dawn_call_rsvps WHERE dawnCallId = :dawnCallId ORDER BY rsvpAtMillis ASC")
    fun observeRsvpsForDawnCall(dawnCallId: Long): Flow<List<DawnCallRsvpEntity>>

    @Query("SELECT * FROM dawn_call_rsvps WHERE dawnCallId = :dawnCallId AND riderId = :riderId LIMIT 1")
    suspend fun getRsvp(dawnCallId: Long, riderId: String): DawnCallRsvpEntity?

    @Query("SELECT COUNT(*) FROM dawn_call_rsvps WHERE dawnCallId = :dawnCallId AND status = 'GOING'")
    suspend fun countGoingRsvps(dawnCallId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRsvp(rsvp: DawnCallRsvpEntity): Long

    @Query("SELECT * FROM route_reviews ORDER BY createdAtMillis DESC")
    fun observeAllReviews(): Flow<List<RouteReviewEntity>>

    @Query("SELECT * FROM route_reviews WHERE dawnCallId = :dawnCallId ORDER BY createdAtMillis DESC")
    fun observeReviewsForDawnCall(dawnCallId: Long): Flow<List<RouteReviewEntity>>

    @Query("SELECT * FROM route_reviews WHERE openMapId = :openMapId ORDER BY createdAtMillis DESC")
    fun observeReviewsForOpenMap(openMapId: Long): Flow<List<RouteReviewEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReview(review: RouteReviewEntity): Long

    @Query(
        "SELECT (" +
            "(SELECT COUNT(*) FROM crews WHERE syncStatus = 'PENDING') + " +
            "(SELECT COUNT(*) FROM crew_members WHERE syncStatus = 'PENDING') + " +
            "(SELECT COUNT(*) FROM dawn_calls WHERE syncStatus = 'PENDING') + " +
            "(SELECT COUNT(*) FROM dawn_call_rsvps WHERE syncStatus = 'PENDING') + " +
            "(SELECT COUNT(*) FROM route_reviews WHERE syncStatus = 'PENDING')" +
            ")",
    )
    fun observePendingSyncCount(): Flow<Int>

    @Query("UPDATE crews SET syncStatus = 'SYNCED' WHERE syncStatus = 'PENDING'")
    suspend fun markCrewsSynced()

    @Query("UPDATE crew_members SET syncStatus = 'SYNCED' WHERE syncStatus = 'PENDING'")
    suspend fun markCrewMembersSynced()

    @Query("UPDATE dawn_calls SET syncStatus = 'SYNCED' WHERE syncStatus = 'PENDING'")
    suspend fun markDawnCallsSynced()

    @Query("UPDATE dawn_call_rsvps SET syncStatus = 'SYNCED' WHERE syncStatus = 'PENDING'")
    suspend fun markDawnCallRsvpsSynced()

    @Query("UPDATE route_reviews SET syncStatus = 'SYNCED' WHERE syncStatus = 'PENDING'")
    suspend fun markRouteReviewsSynced()

    @Transaction
    suspend fun markAllPendingSynced() {
        markCrewsSynced()
        markCrewMembersSynced()
        markDawnCallsSynced()
        markDawnCallRsvpsSynced()
        markRouteReviewsSynced()
    }
}
