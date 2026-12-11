package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.CommunityDao
import com.example.data.local.dao.OfflineMapDao
import com.example.data.local.dao.OpenMapDao
import com.example.data.local.dao.RideDao
import com.example.data.local.dao.RiderDao
import com.example.data.local.dao.VehicleDao
import com.example.data.local.entity.CrewEntity
import com.example.data.local.entity.CrewFavoriteRouteEntity
import com.example.data.local.entity.CrewMemberEntity
import com.example.data.local.entity.DawnCallEntity
import com.example.data.local.entity.DawnCallRsvpEntity
import com.example.data.local.entity.OfflineMapRegionEntity
import com.example.data.local.entity.OpenMapEntity
import com.example.data.local.entity.PurchaseEntity
import com.example.data.local.entity.RideEntity
import com.example.data.local.entity.RiderEntity
import com.example.data.local.entity.RouteAttemptEntity
import com.example.data.local.entity.RouteHintEntity
import com.example.data.local.entity.RoutePromotionEntity
import com.example.data.local.entity.RouteReviewEntity
import com.example.data.local.entity.TrackPointEntity
import com.example.data.local.entity.VehicleEntity

@Database(
    entities = [
        RiderEntity::class,
        VehicleEntity::class,
        RideEntity::class,
        TrackPointEntity::class,
        OpenMapEntity::class,
        RouteHintEntity::class,
        RoutePromotionEntity::class,
        PurchaseEntity::class,
        OfflineMapRegionEntity::class,
        CrewEntity::class,
        CrewMemberEntity::class,
        CrewFavoriteRouteEntity::class,
        DawnCallEntity::class,
        DawnCallRsvpEntity::class,
        RouteReviewEntity::class,
        RouteAttemptEntity::class,
    ],
    version = 4,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class DawnRideDatabase : RoomDatabase() {
    abstract fun riderDao(): RiderDao
    abstract fun vehicleDao(): VehicleDao
    abstract fun rideDao(): RideDao
    abstract fun openMapDao(): OpenMapDao
    abstract fun offlineMapDao(): OfflineMapDao
    abstract fun communityDao(): CommunityDao

    companion object {
        private const val DATABASE_NAME = "dawnride.db"

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE riders ADD COLUMN email TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE riders ADD COLUMN subscriptionStartedAtMillis INTEGER")
                db.execSQL("ALTER TABLE riders ADD COLUMN planExpiresAtMillis INTEGER")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS route_promotions (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        openMapId INTEGER NOT NULL,
                        sellerRiderId TEXT NOT NULL,
                        durationDays INTEGER NOT NULL,
                        normalFeeAmount INTEGER NOT NULL,
                        discountAmount INTEGER NOT NULL,
                        finalPaidAmount INTEGER NOT NULL,
                        startsAtMillis INTEGER NOT NULL,
                        expiresAtMillis INTEGER NOT NULL,
                        status TEXT NOT NULL,
                        FOREIGN KEY(openMapId) REFERENCES open_maps(id) ON DELETE CASCADE,
                        FOREIGN KEY(sellerRiderId) REFERENCES riders(id) ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_route_promotions_openMapId ON route_promotions(openMapId)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_route_promotions_sellerRiderId ON route_promotions(sellerRiderId)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_route_promotions_status_expiresAtMillis ON route_promotions(status, expiresAtMillis)",
                )
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS crews (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        description TEXT NOT NULL,
                        inviteCode TEXT NOT NULL,
                        founderRiderId TEXT NOT NULL,
                        createdAtMillis INTEGER NOT NULL,
                        syncStatus TEXT NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_crews_inviteCode ON crews(inviteCode)",
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS crew_members (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        crewId INTEGER NOT NULL,
                        riderId TEXT NOT NULL,
                        displayName TEXT NOT NULL,
                        vehicleName TEXT NOT NULL,
                        vehicleColorIndex INTEGER NOT NULL,
                        role TEXT NOT NULL,
                        joinedAtMillis INTEGER NOT NULL,
                        syncStatus TEXT NOT NULL,
                        FOREIGN KEY(crewId) REFERENCES crews(id) ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_crew_members_crewId ON crew_members(crewId)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_crew_members_crewId_riderId ON crew_members(crewId, riderId)",
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS crew_favorite_routes (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        crewId INTEGER NOT NULL,
                        title TEXT NOT NULL,
                        sourceRideId INTEGER,
                        openMapId INTEGER,
                        distanceMeters REAL NOT NULL,
                        addedByRiderId TEXT NOT NULL,
                        createdAtMillis INTEGER NOT NULL,
                        FOREIGN KEY(crewId) REFERENCES crews(id) ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_crew_favorite_routes_crewId ON crew_favorite_routes(crewId)",
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS dawn_calls (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        crewId INTEGER NOT NULL,
                        creatorRiderId TEXT NOT NULL,
                        title TEXT NOT NULL,
                        sourceRideId INTEGER,
                        openMapId INTEGER,
                        routeTitle TEXT NOT NULL,
                        departureAtMillis INTEGER NOT NULL,
                        quota INTEGER NOT NULL,
                        meetingPointName TEXT NOT NULL,
                        meetingLat REAL NOT NULL,
                        meetingLon REAL NOT NULL,
                        recurrenceRule TEXT NOT NULL,
                        syncStatus TEXT NOT NULL,
                        createdAtMillis INTEGER NOT NULL,
                        FOREIGN KEY(crewId) REFERENCES crews(id) ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_dawn_calls_crewId ON dawn_calls(crewId)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_dawn_calls_departureAtMillis ON dawn_calls(departureAtMillis)",
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS dawn_call_rsvps (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        dawnCallId INTEGER NOT NULL,
                        riderId TEXT NOT NULL,
                        riderName TEXT NOT NULL,
                        vehicleId INTEGER NOT NULL,
                        vehicleName TEXT NOT NULL,
                        vehicleColorIndex INTEGER NOT NULL,
                        status TEXT NOT NULL,
                        rsvpAtMillis INTEGER NOT NULL,
                        syncStatus TEXT NOT NULL,
                        FOREIGN KEY(dawnCallId) REFERENCES dawn_calls(id) ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_dawn_call_rsvps_dawnCallId ON dawn_call_rsvps(dawnCallId)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_dawn_call_rsvps_dawnCallId_riderId ON dawn_call_rsvps(dawnCallId, riderId)",
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS route_reviews (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        dawnCallId INTEGER,
                        sourceRideId INTEGER,
                        openMapId INTEGER,
                        routeTitle TEXT NOT NULL,
                        reviewerRiderId TEXT NOT NULL,
                        reviewerName TEXT NOT NULL,
                        recordedRideId INTEGER NOT NULL,
                        matchPercent REAL NOT NULL,
                        isVerifiedFinisher INTEGER NOT NULL,
                        rating INTEGER NOT NULL,
                        comment TEXT NOT NULL,
                        roadCondition TEXT NOT NULL,
                        createdAtMillis INTEGER NOT NULL,
                        syncStatus TEXT NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_route_reviews_dawnCallId ON route_reviews(dawnCallId)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_route_reviews_sourceRideId ON route_reviews(sourceRideId)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_route_reviews_openMapId ON route_reviews(openMapId)",
                )
            }
        }

        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS route_attempts (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        openMapId INTEGER NOT NULL,
                        rideId INTEGER NOT NULL,
                        riderId TEXT NOT NULL,
                        riderName TEXT NOT NULL,
                        vehicleName TEXT NOT NULL,
                        vehicleColorIndex INTEGER NOT NULL,
                        durationMillis INTEGER NOT NULL,
                        distanceMeters REAL NOT NULL,
                        avgSpeedKmh REAL NOT NULL,
                        matchPercent REAL NOT NULL,
                        isVerifiedFinisher INTEGER NOT NULL,
                        recordedAtMillis INTEGER NOT NULL,
                        FOREIGN KEY(openMapId) REFERENCES open_maps(id) ON DELETE CASCADE,
                        FOREIGN KEY(rideId) REFERENCES rides(id) ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_route_attempts_openMapId ON route_attempts(openMapId)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_route_attempts_rideId ON route_attempts(rideId)",
                )
                db.execSQL(
                    """
                    INSERT INTO route_attempts (
                        openMapId, rideId, riderId, riderName, vehicleName, vehicleColorIndex,
                        durationMillis, distanceMeters, avgSpeedKmh, matchPercent, isVerifiedFinisher, recordedAtMillis
                    )
                    SELECT
                        om.id,
                        r.id,
                        om.openerRiderId,
                        om.openerName,
                        r.vehicleName,
                        r.vehicleColorIndex,
                        CASE WHEN (COALESCE(r.endedAtMillis, r.startedAtMillis) - r.startedAtMillis) > 1000 THEN (COALESCE(r.endedAtMillis, r.startedAtMillis) - r.startedAtMillis) ELSE 1000 END,
                        0.0,
                        0.0,
                        100.0,
                        1,
                        COALESCE(r.endedAtMillis, r.startedAtMillis)
                    FROM open_maps om
                    INNER JOIN rides r ON r.id = om.sourceRideId
                    WHERE NOT EXISTS (
                        SELECT 1 FROM route_attempts ra
                        WHERE ra.openMapId = om.id AND ra.rideId = r.id
                    )
                    """.trimIndent(),
                )
            }
        }

        @Volatile
        private var instance: DawnRideDatabase? = null

        fun getInstance(context: Context): DawnRideDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    DawnRideDatabase::class.java,
                    DATABASE_NAME,
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
