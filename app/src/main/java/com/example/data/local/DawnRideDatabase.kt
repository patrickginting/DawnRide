package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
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
        PurchaseEntity::class,
        OfflineMapRegionEntity::class,
    ],
    version = 1,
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

        @Volatile
        private var instance: DawnRideDatabase? = null

        fun getInstance(context: Context): DawnRideDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    DawnRideDatabase::class.java,
                    DATABASE_NAME,
                ).build().also { instance = it }
            }
        }
    }
}
