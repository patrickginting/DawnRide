package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.OfflineMapDao
import com.example.data.local.dao.OpenMapDao
import com.example.data.local.dao.RideDao
import com.example.data.local.dao.RiderDao
import com.example.data.local.dao.VehicleDao
import com.example.data.local.entity.OfflineMapRegionEntity
import com.example.data.local.entity.OpenMapEntity
import com.example.data.local.entity.PurchaseEntity
import com.example.data.local.entity.RideEntity
import com.example.data.local.entity.RiderEntity
import com.example.data.local.entity.RouteHintEntity
import com.example.data.local.entity.RoutePromotionEntity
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
    ],
    version = 2,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class DawnRideDatabase : RoomDatabase() {
    abstract fun riderDao(): RiderDao
    abstract fun vehicleDao(): VehicleDao
    abstract fun rideDao(): RideDao
    abstract fun openMapDao(): OpenMapDao
    abstract fun offlineMapDao(): OfflineMapDao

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

        @Volatile
        private var instance: DawnRideDatabase? = null

        fun getInstance(context: Context): DawnRideDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    DawnRideDatabase::class.java,
                    DATABASE_NAME,
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
