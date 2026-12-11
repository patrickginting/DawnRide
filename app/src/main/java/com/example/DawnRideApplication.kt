package com.example

import android.app.Application
import android.content.Context
import com.example.data.local.DawnRideDatabase
import com.example.data.repository.CommunityRepository
import com.example.data.repository.OfflineMapRepository
import com.example.data.repository.OpenMapRepository
import com.example.data.repository.RideRepository
import com.example.data.repository.RiderRepository
import com.example.data.repository.VehicleRepository
import com.example.domain.BillingRepository
import com.example.domain.LocalMockBillingRepository
import com.example.location.TrackingStateHolder

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val database: DawnRideDatabase = DawnRideDatabase.getInstance(appContext)

    val riderRepository: RiderRepository = RiderRepository(database.riderDao())
    val vehicleRepository: VehicleRepository = VehicleRepository(
        vehicleDao = database.vehicleDao(),
        riderRepository = riderRepository,
    )
    val rideRepository: RideRepository = RideRepository(
        rideDao = database.rideDao(),
        riderRepository = riderRepository,
        openMapDao = database.openMapDao(),
    )
    val openMapRepository: OpenMapRepository = OpenMapRepository(
        openMapDao = database.openMapDao(),
        riderRepository = riderRepository,
        rideDao = database.rideDao(),
    )
    val offlineMapRepository: OfflineMapRepository = OfflineMapRepository(database.offlineMapDao())
    val communityRepository: CommunityRepository = CommunityRepository(
        communityDao = database.communityDao(),
        riderRepository = riderRepository,
        vehicleDao = database.vehicleDao(),
        rideDao = database.rideDao(),
        openMapDao = database.openMapDao(),
        appContext = appContext,
    )
    val billingRepository: BillingRepository = LocalMockBillingRepository(
        riderRepository = riderRepository,
        openMapRepository = openMapRepository,
    )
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
