package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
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
}

@Dao
interface VehicleDao {
    @Query("SELECT * FROM vehicles WHERE riderId = :riderId ORDER BY createdAtMillis ASC")
    fun observeVehicles(riderId: String): Flow<List<VehicleEntity>>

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
    @Query("SELECT * FROM open_maps WHERE id = :openMapId LIMIT 1")
    fun observeOpenMapWithHints(openMapId: Long): Flow<OpenMapWithHints?>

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
    suspend fun insertPurchase(purchase: PurchaseEntity): Long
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
