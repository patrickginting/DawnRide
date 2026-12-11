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
    val email: String = "",
    val subscriptionStartedAtMillis: Long? = null,
    val planExpiresAtMillis: Long? = null,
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
    tableName = "route_promotions",
    foreignKeys = [
        ForeignKey(
            entity = OpenMapEntity::class,
            parentColumns = ["id"],
            childColumns = ["openMapId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = RiderEntity::class,
            parentColumns = ["id"],
            childColumns = ["sellerRiderId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["openMapId"]),
        Index(value = ["sellerRiderId"]),
        Index(value = ["status", "expiresAtMillis"]),
    ],
)
data class RoutePromotionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val openMapId: Long,
    val sellerRiderId: String,
    val durationDays: Int,
    val normalFeeAmount: Long,
    val discountAmount: Long,
    val finalPaidAmount: Long,
    val startsAtMillis: Long,
    val expiresAtMillis: Long,
    val status: PromotionStatus = PromotionStatus.ACTIVE,
)

data class PromotedOpenMapRow(
    @Embedded val openMap: OpenMapEntity,
    val isPromotedActive: Boolean,
    val promotedAtMillis: Long?,
    val promotionExpiresAtMillis: Long?,
)

data class PromotedOpenMapWithHints(
    @Embedded val row: PromotedOpenMapRow,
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

@Entity(
    tableName = "crews",
    indices = [Index(value = ["inviteCode"], unique = true)],
)
data class CrewEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String,
    val inviteCode: String,
    val founderRiderId: String,
    val createdAtMillis: Long,
    val syncStatus: CommunitySyncStatus = CommunitySyncStatus.PENDING,
)

@Entity(
    tableName = "crew_members",
    foreignKeys = [
        ForeignKey(
            entity = CrewEntity::class,
            parentColumns = ["id"],
            childColumns = ["crewId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["crewId"]),
        Index(value = ["crewId", "riderId"], unique = true),
    ],
)
data class CrewMemberEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val crewId: Long,
    val riderId: String,
    val displayName: String,
    val vehicleName: String,
    val vehicleColorIndex: Int,
    val role: CrewRole,
    val joinedAtMillis: Long,
    val syncStatus: CommunitySyncStatus = CommunitySyncStatus.PENDING,
)

@Entity(
    tableName = "crew_favorite_routes",
    foreignKeys = [
        ForeignKey(
            entity = CrewEntity::class,
            parentColumns = ["id"],
            childColumns = ["crewId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["crewId"])],
)
data class CrewFavoriteRouteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val crewId: Long,
    val title: String,
    val sourceRideId: Long? = null,
    val openMapId: Long? = null,
    val distanceMeters: Double,
    val addedByRiderId: String,
    val createdAtMillis: Long,
)

@Entity(
    tableName = "dawn_calls",
    foreignKeys = [
        ForeignKey(
            entity = CrewEntity::class,
            parentColumns = ["id"],
            childColumns = ["crewId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["crewId"]),
        Index(value = ["departureAtMillis"]),
    ],
)
data class DawnCallEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val crewId: Long,
    val creatorRiderId: String,
    val title: String,
    val sourceRideId: Long? = null,
    val openMapId: Long? = null,
    val routeTitle: String,
    val departureAtMillis: Long,
    val quota: Int,
    val meetingPointName: String,
    val meetingLat: Double,
    val meetingLon: Double,
    val recurrenceRule: RecurrenceRule = RecurrenceRule.NONE,
    val syncStatus: CommunitySyncStatus = CommunitySyncStatus.PENDING,
    val createdAtMillis: Long,
)

@Entity(
    tableName = "dawn_call_rsvps",
    foreignKeys = [
        ForeignKey(
            entity = DawnCallEntity::class,
            parentColumns = ["id"],
            childColumns = ["dawnCallId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["dawnCallId"]),
        Index(value = ["dawnCallId", "riderId"], unique = true),
    ],
)
data class DawnCallRsvpEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dawnCallId: Long,
    val riderId: String,
    val riderName: String,
    val vehicleId: Long,
    val vehicleName: String,
    val vehicleColorIndex: Int,
    val status: RsvpStatus,
    val rsvpAtMillis: Long,
    val syncStatus: CommunitySyncStatus = CommunitySyncStatus.PENDING,
)

@Entity(
    tableName = "route_reviews",
    indices = [
        Index(value = ["dawnCallId"]),
        Index(value = ["sourceRideId"]),
        Index(value = ["openMapId"]),
    ],
)
data class RouteReviewEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dawnCallId: Long? = null,
    val sourceRideId: Long? = null,
    val openMapId: Long? = null,
    val routeTitle: String,
    val reviewerRiderId: String,
    val reviewerName: String,
    val recordedRideId: Long,
    val matchPercent: Double,
    val isVerifiedFinisher: Boolean,
    val rating: Int,
    val comment: String,
    val roadCondition: RoadConditionTag,
    val createdAtMillis: Long,
    val syncStatus: CommunitySyncStatus = CommunitySyncStatus.PENDING,
)

data class CrewWithDetails(
    @Embedded val crew: CrewEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "crewId",
    )
    val members: List<CrewMemberEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "crewId",
    )
    val favoriteRoutes: List<CrewFavoriteRouteEntity>,
)

data class DawnCallWithRsvps(
    @Embedded val dawnCall: DawnCallEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "dawnCallId",
    )
    val rsvps: List<DawnCallRsvpEntity>,
)

@Entity(
    tableName = "route_attempts",
    foreignKeys = [
        ForeignKey(
            entity = OpenMapEntity::class,
            parentColumns = ["id"],
            childColumns = ["openMapId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = RideEntity::class,
            parentColumns = ["id"],
            childColumns = ["rideId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["openMapId"]),
        Index(value = ["rideId"]),
    ],
)
data class RouteAttemptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val openMapId: Long,
    val rideId: Long,
    val riderId: String,
    val riderName: String,
    val vehicleName: String,
    val vehicleColorIndex: Int,
    val durationMillis: Long,
    val distanceMeters: Double,
    val avgSpeedKmh: Double,
    val matchPercent: Double,
    val isVerifiedFinisher: Boolean,
    val recordedAtMillis: Long,
)
