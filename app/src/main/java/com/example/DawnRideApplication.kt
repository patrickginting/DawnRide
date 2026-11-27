package com.example

import android.app.Application
import android.content.Context
import com.example.data.local.DawnRideDatabase
import com.example.data.repository.OfflineMapRepository
import com.example.data.repository.OpenMapRepository
import com.example.data.repository.RideRepository
import com.example.data.repository.RiderRepository
import com.example.data.repository.VehicleRepository
import com.example.location.TrackingStateHolder

class AppContainer(context: Context) {
    private val database: DawnRideDatabase = DawnRideDatabase.getInstance(context)

    val riderRepository: RiderRepository = RiderRepository(database.riderDao())
    val vehicleRepository: VehicleRepository = VehicleRepository(
        vehicleDao = database.vehicleDao(),
        riderRepository = riderRepository,
    )
    val rideRepository: RideRepository = RideRepository(
        rideDao = database.rideDao(),
        riderRepository = riderRepository,
    )
    val openMapRepository: OpenMapRepository = OpenMapRepository(database.openMapDao())
    val offlineMapRepository: OfflineMapRepository = OfflineMapRepository(database.offlineMapDao())
    val trackingStateHolder: TrackingStateHolder = TrackingStateHolder()
}

class DawnRideApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
