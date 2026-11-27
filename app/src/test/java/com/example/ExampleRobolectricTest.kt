package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DawnRideDatabase
import com.example.data.local.entity.BackupStatus
import com.example.data.local.entity.PlanTier
import com.example.data.local.entity.RouteHintEntity
import com.example.data.local.entity.TrackPointEntity
import com.example.data.repository.AddVehicleResult
import com.example.data.repository.OpenMapRepository
import com.example.data.repository.RideRepository
import com.example.data.repository.RiderRepository
import com.example.data.repository.VehicleRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

    private lateinit var database: DawnRideDatabase
    private lateinit var riderRepository: RiderRepository
    private lateinit var vehicleRepository: VehicleRepository
    private lateinit var rideRepository: RideRepository
    private lateinit var openMapRepository: OpenMapRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, DawnRideDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        riderRepository = RiderRepository(database.riderDao())
        vehicleRepository = VehicleRepository(database.vehicleDao(), riderRepository)
        rideRepository = RideRepository(database.rideDao(), riderRepository)
        openMapRepository = OpenMapRepository(database.openMapDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun appNameMatchesBlueprintIdentity() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("DawnRide", context.getString(R.string.app_name))
    }

    @Test
    fun freePlanFiltersRidesOlderThan30DaysWhileProKeepsLifetime() = runTest {
        val now = 1_800_000_000_000L
        val olderThan30Days = now - TimeUnit.DAYS.toMillis(35)
        val within30Days = now - TimeUnit.DAYS.toMillis(5)

        val vehicleResult = vehicleRepository.addVehicle("Honda CB150R", PlanTier.FREE)
        val vehicleId = (vehicleResult as AddVehicleResult.Success).vehicleId

        rideRepository.saveCompletedRide(
            vehicleId = vehicleId,
            vehicleName = "Honda CB150R",
            vehicleColorIndex = 0,
            startedAtMillis = olderThan30Days,
            endedAtMillis = olderThan30Days + 600_000L,
            points = listOf(
                TrackPointEntity(
                    rideId = 0L,
                    sequenceIndex = 0,
                    latitude = -6.9175,
                    longitude = 107.6191,
                    isNewRoad = true,
                    recordedAtMillis = olderThan30Days,
                ),
            ),
            plan = PlanTier.FREE,
        )

        rideRepository.saveCompletedRide(
            vehicleId = vehicleId,
            vehicleName = "Honda CB150R",
            vehicleColorIndex = 0,
            startedAtMillis = within30Days,
            endedAtMillis = within30Days + 600_000L,
            points = listOf(
                TrackPointEntity(
                    rideId = 0L,
                    sequenceIndex = 0,
                    latitude = -6.9200,
                    longitude = 107.6210,
                    isNewRoad = false,
                    recordedAtMillis = within30Days,
                ),
            ),
            plan = PlanTier.FREE,
        )

        val freeRides = rideRepository.observeRides(PlanTier.FREE, nowMillis = now).first()
        assertEquals(1, freeRides.size)
        assertEquals(within30Days, freeRides.first().startedAtMillis)
        assertEquals(BackupStatus.LOCAL_ONLY, freeRides.first().backupStatus)

        val proRides = rideRepository.observeRides(PlanTier.PRO, nowMillis = now).first()
        assertEquals(2, proRides.size)
    }

    @Test
    fun vehicleLimitEnforcedForFreeAndColorAssignedForPro() = runTest {
        val first = vehicleRepository.addVehicle("Honda CB150R", PlanTier.FREE)
        assertTrue(first is AddVehicleResult.Success)

        val secondOnFree = vehicleRepository.addVehicle("Vespa Sprint", PlanTier.FREE)
        assertEquals(AddVehicleResult.ProRequiredForMultipleVehicles, secondOnFree)

        val secondOnPro = vehicleRepository.addVehicle("Vespa Sprint", PlanTier.PRO)
        assertTrue(secondOnPro is AddVehicleResult.Success)

        val vehicles = vehicleRepository.observeVehicles().first()
        assertEquals(2, vehicles.size)
        assertEquals(0, vehicles[0].colorIndex)
        assertEquals(1, vehicles[1].colorIndex)
    }

    @Test
    fun openMapPublishAndPurchaseRoundTrip() = runTest {
        val openMapId = openMapRepository.publishOpenMap(
            title = "Lembang Ridge Loop",
            openerName = "Patrick",
            sourceRideId = 1L,
            openerPriceAmount = 15000L,
            appTaxAmount = 1500L,
            hints = listOf(
                RouteHintEntity(
                    openMapId = 0L,
                    latitude = -6.8168,
                    longitude = 107.6175,
                    hintText = "Sharp hairpin turn after pine forest",
                    orderIndex = 0,
                ),
            ),
        )

        openMapRepository.recordPurchase(
            openMapId = openMapId,
            openerPricePaid = 15000L,
            appTaxPaid = 1500L,
        )

        val loaded = openMapRepository.observeOpenMap(openMapId).first()
        assertEquals("Lembang Ridge Loop", loaded?.openMap?.title)
        assertEquals(1, loaded?.hints?.size)

        val purchasedIds = openMapRepository.observePurchasedMapIds().first()
        assertTrue(openMapId in purchasedIds)
    }
}
