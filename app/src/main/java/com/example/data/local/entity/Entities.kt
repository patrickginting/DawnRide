package com.example.data.local.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "riders")
data class RiderEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    val plan: PlanTier = PlanTier.FREE,
)

@Entity(
    tableName = "vehicles",
    foreignKeys = [
        ForeignKey(
            entity = RiderEntity::class,
            parentColumns = ["id"],
            childColumns = ["riderId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["riderId"])],
)
data class VehicleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val riderId: String,
    val name: String,
    // Maps to MapColors.Vehicles (0, 1, 2) per Blueprint Section 7.5 and D-14
    val colorIndex: Int,
    val isActive: Boolean = false,
    val createdAtMillis: Long,
)

@Entity(
    tableName = "rides",
    foreignKeys = [
        ForeignKey(
            entity = RiderEntity::class,
            parentColumns = ["id"],
            childColumns = ["riderId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["riderId", "startedAtMillis"])],
)
data class RideEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val riderId: String,
    val vehicleId: Long,
    val vehicleName: String,
    val vehicleColorIndex: Int,
    val startedAtMillis: Long,
    val endedAtMillis: Long?,
    val hasNewRoads: Boolean,
    val backupStatus: BackupStatus = BackupStatus.LOCAL_ONLY,
)

@Entity(
    tableName = "track_points",
    foreignKeys = [
        ForeignKey(
            entity = RideEntity::class,
            parentColumns = ["id"],
            childColumns = ["rideId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["rideId"])],
)
data class TrackPointEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val rideId: Long,
    val sequenceIndex: Int,
    val latitude: Double,
    val longitude: Double,
    val isNewRoad: Boolean,
    val recordedAtMillis: Long,
)

data class RideWithPoints(
    @Embedded val ride: RideEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "rideId",
    )
    val points: List<TrackPointEntity>,
)

@Entity(tableName = "open_maps")
data class OpenMapEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val openerRiderId: String,
    val openerName: String,
    val sourceRideId: Long,
    val openerPriceAmount: Long,
    val appTaxAmount: Long,
    val createdAtMillis: Long,
)

@Entity(
    tableName = "route_hints",
    foreignKeys = [
        ForeignKey(
            entity = OpenMapEntity::class,
            parentColumns = ["id"],
            childColumns = ["openMapId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["openMapId"])],
)
data class RouteHintEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val openMapId: Long,
    val latitude: Double,
    val longitude: Double,
    val hintText: String,
    val orderIndex: Int,
)

data class OpenMapWithHints(
    @Embedded val openMap: OpenMapEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "openMapId",
    )
    val hints: List<RouteHintEntity>,
)

@Entity(
    tableName = "purchases",
    foreignKeys = [
        ForeignKey(
            entity = OpenMapEntity::class,
            parentColumns = ["id"],
            childColumns = ["openMapId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["buyerRiderId", "openMapId"])],
)
data class PurchaseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val openMapId: Long,
    val buyerRiderId: String,
    val openerPricePaid: Long,
    val appTaxPaid: Long,
    val totalPaid: Long,
    val purchasedAtMillis: Long,
)

@Entity(tableName = "offline_map_regions")
data class OfflineMapRegionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val regionName: String,
    val minLat: Double,
    val maxLat: Double,
    val minLon: Double,
    val maxLon: Double,
    val status: OfflineRegionStatus = OfflineRegionStatus.NOT_DOWNLOADED,
    val progressPercent: Int = 0,
    val updatedAtMillis: Long,
)
