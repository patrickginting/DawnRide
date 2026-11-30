package com.example

import android.content.Context
import android.os.Bundle
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DawnRideDatabase
import com.example.data.local.entity.PlanTier
import com.example.data.local.entity.RiderEntity
import com.example.data.local.entity.RouteHintEntity
import com.example.data.local.entity.TrackPointEntity
import com.example.data.repository.AddVehicleResult
import com.example.data.repository.OpenMapRepository
import com.example.data.repository.RideRepository
import com.example.data.repository.RiderRepository
import com.example.data.repository.SaveRideOutcome
import com.example.data.repository.VehicleRepository
import com.example.domain.PlanEntitlementResolver
import com.example.domain.PromotionPricingCalculator
import com.example.domain.PromotionQuote
import com.example.location.ActiveRideState
import com.example.location.TrackingStateHolder
import com.example.location.TrackingStatus
import com.example.ui.components.DawnRideSidebarContainer
import com.example.ui.navigation.AppNavigationShell
import com.example.ui.navigation.NullableLongNavType
import com.example.ui.theme.AccentCrimson
import com.example.ui.theme.BackgroundObsidian
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.DawnRideTheme
import com.example.ui.theme.MapExplored
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceGraphite
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DawnRideV4VerificationTest {

    @get:Rule
    val composeRule = createComposeRule()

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
        openMapRepository = OpenMapRepository(database.openMapDao(), riderRepository)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun obsidianAndCrimsonColorTokensMatchBlueprint() {
        assertEquals(0xFF0F1013.toInt(), BackgroundObsidian.toArgb())
        assertEquals(0xFF17181D.toInt(), SurfaceGraphite.toArgb())
        assertEquals(0xFF24252A.toInt(), SurfaceElevated.toArgb())
        assertEquals(0xFF2A2D36.toInt(), BorderHairline.toArgb())
        assertEquals(0xFFFA3E32.toInt(), AccentCrimson.toArgb())
        assertEquals(0xFFF5F6FA.toInt(), TextPrimary.toArgb())
        assertEquals(0xFF8E939E.toInt(), TextSecondary.toArgb())
        assertEquals(0xFF8A94A6.toInt(), MapExplored.toArgb())
    }

    @Test
    fun planEntitlementResolverHandlesFreeProAndExpiredDowngrade() {
        val now = 1_800_000_000_000L

        val freeEntitlement = PlanEntitlementResolver.resolve(
            rider = RiderEntity(id = "r1", displayName = "A", plan = PlanTier.FREE),
            nowMillis = now,
        )
        assertFalse(freeEntitlement.isProActive)
        assertFalse(freeEntitlement.isDowngradedFromPro)
        assertEquals(1, freeEntitlement.maxVehicles)
        assertEquals(20, freeEntitlement.maxSavedRides)
        assertFalse(freeEntitlement.canUseOfflineMaps)
        assertEquals(0, freeEntitlement.promotionDiscountPercent)

        val proEntitlement = PlanEntitlementResolver.resolve(
            rider = RiderEntity(
                id = "r1",
                displayName = "A",
                plan = PlanTier.PRO,
                subscriptionStartedAtMillis = now - 10_000L,
                planExpiresAtMillis = now + TimeUnit.DAYS.toMillis(10),
            ),
            nowMillis = now,
        )
        assertTrue(proEntitlement.isProActive)
        assertFalse(proEntitlement.isDowngradedFromPro)
        assertEquals(Int.MAX_VALUE, proEntitlement.maxVehicles)
        assertEquals(Int.MAX_VALUE, proEntitlement.maxSavedRides)
        assertTrue(proEntitlement.canUseOfflineMaps)
        assertEquals(20, proEntitlement.promotionDiscountPercent)

        val expiredProEntitlement = PlanEntitlementResolver.resolve(
            rider = RiderEntity(
                id = "r1",
                displayName = "A",
                plan = PlanTier.PRO,
                subscriptionStartedAtMillis = now - TimeUnit.DAYS.toMillis(31),
                planExpiresAtMillis = now - 1_000L,
            ),
            nowMillis = now,
        )
        assertFalse(expiredProEntitlement.isProActive)
        assertTrue(expiredProEntitlement.isDowngradedFromPro)
        assertEquals(1, expiredProEntitlement.maxVehicles)
        assertEquals(20, expiredProEntitlement.maxSavedRides)
        assertFalse(expiredProEntitlement.canUseOfflineMaps)
        assertEquals(0, expiredProEntitlement.promotionDiscountPercent)
    }

    @Test
    fun promotionPricingCalculatorComputesDeterministicDiscounts() {
        val freeQuote = PromotionPricingCalculator.calculateQuote(
            normalFee = 50_000L,
            discountPercent = 20,
            isProActive = false,
        )
        assertEquals(50_000L, freeQuote.normalFee)
        assertEquals(0L, freeQuote.discountAmount)
        assertEquals(50_000L, freeQuote.finalFee)
        assertFalse(freeQuote.isProDiscountApplied)

        val proQuote = PromotionPricingCalculator.calculateQuote(
            normalFee = 50_000L,
            discountPercent = 20,
            isProActive = true,
        )
        assertEquals(50_000L, proQuote.normalFee)
        assertEquals(10_000L, proQuote.discountAmount)
        assertEquals(40_000L, proQuote.finalFee)
        assertTrue(proQuote.isProDiscountApplied)
    }

    @Test
    fun free20RideQuotaHolds21stRideAndAutoSavesAfterDeletingOldRide() = runTest {
        val trackingStateHolder = TrackingStateHolder()
        val now = 1_800_000_000_000L
        val vehicleId = (vehicleRepository.addVehicle("Yamaha R15", PlanTier.FREE) as AddVehicleResult.Success).vehicleId

        val savedIds = mutableListOf<Long>()
        for (i in 1..20) {
            val outcome = rideRepository.attemptSaveCompletedRide(
                vehicleId = vehicleId,
                vehicleName = "Yamaha R15",
                vehicleColorIndex = 0,
                startedAtMillis = now + i * 1_000L,
                endedAtMillis = now + i * 1_000L + 500L,
                points = listOf(
                    TrackPointEntity(
                        rideId = 0L,
                        sequenceIndex = 0,
                        latitude = -6.9175,
                        longitude = 107.6191,
                        isNewRoad = true,
                        recordedAtMillis = now + i * 1_000L,
                    ),
                ),
                trackingStateHolder = trackingStateHolder,
                nowMillis = now,
            )
            assertTrue(outcome is SaveRideOutcome.Saved)
            savedIds.add((outcome as SaveRideOutcome.Saved).rideId)
        }

        assertEquals(20, rideRepository.getSavedRideCount())

        // 21st ride hits quota without coercion and holds pending ride
        val pendingStartedAt = now + 99_000L
        val outcome21 = rideRepository.attemptSaveCompletedRide(
            vehicleId = vehicleId,
            vehicleName = "Yamaha R15",
            vehicleColorIndex = 0,
            startedAtMillis = pendingStartedAt,
            endedAtMillis = pendingStartedAt + 500L,
            points = listOf(
                TrackPointEntity(
                    rideId = 0L,
                    sequenceIndex = 0,
                    latitude = -6.9300,
                    longitude = 107.6300,
                    isNewRoad = true,
                    recordedAtMillis = pendingStartedAt,
                ),
            ),
            trackingStateHolder = trackingStateHolder,
            nowMillis = now,
        )

        assertTrue(outcome21 is SaveRideOutcome.QuotaReached)
        assertEquals(20, rideRepository.getSavedRideCount())
        assertTrue(trackingStateHolder.pendingQuotaState.value.showLimitSheet)
        assertNotNull(trackingStateHolder.pendingQuotaState.value.pendingRide)

        // User chooses "Nanti Saja" -> pending ride remains preserved
        trackingStateHolder.dismissLimitSheetKeepPending()
        assertFalse(trackingStateHolder.pendingQuotaState.value.showLimitSheet)
        assertNotNull(trackingStateHolder.pendingQuotaState.value.pendingRide)

        // Delete 1 old ride -> 21st pending ride auto-saves
        val autoSavedId = rideRepository.deleteRidesAndFlushPending(
            rideIds = listOf(savedIds.first()),
            trackingStateHolder = trackingStateHolder,
        )
        assertNotNull(autoSavedId)
        assertEquals(20, rideRepository.getSavedRideCount())
        assertNull(trackingStateHolder.pendingQuotaState.value.pendingRide)
        assertEquals(pendingStartedAt, rideRepository.getRideWithPoints(autoSavedId!!)?.ride?.startedAtMillis)
    }

    @Test
    fun downgradeFromProPreservesVehiclesAndMarksExtrasReadOnly() = runTest {
        val now = 1_800_000_000_000L
        riderRepository.activateProSubscription(
            startsAtMillis = now - 10_000L,
            expiresAtMillis = now + TimeUnit.DAYS.toMillis(30),
        )
        vehicleRepository.addVehicle("Motor Pertama", PlanTier.PRO)
        vehicleRepository.addVehicle("Motor Kedua", PlanTier.PRO)

        assertEquals(2, vehicleRepository.observeVehicles().first().size)

        // Simulate subscription expiration (downgrade to FREE)
        riderRepository.simulateExpiredProDowngrade(nowMillis = now)
        val rider = riderRepository.getRiderOrDefault()
        val entitlement = PlanEntitlementResolver.resolve(rider, nowMillis = now)

        val vehicles = vehicleRepository.observeVehicles().first()
        assertEquals(2, vehicles.size) // Never deleted
        assertFalse(PlanEntitlementResolver.isVehicleReadOnly(entitlement, 0))
        assertTrue(PlanEntitlementResolver.isVehicleReadOnly(entitlement, 1))
        assertFalse(vehicleRepository.setActiveVehicle(vehicles[1].id, nowMillis = now))
    }

    @Test
    fun promotedOpenMapsRankFirstWithTopStatusAndExpireCleanly() = runTest {
        val now = 1_800_000_000_000L
        val regularId = openMapRepository.publishOpenMap(
            title = "Regular Route",
            openerName = "Rider",
            sourceRideId = 1L,
            openerPriceAmount = 10_000L,
            appTaxAmount = 0L,
            hints = listOf(
                RouteHintEntity(
                    openMapId = 0L,
                    latitude = -6.9,
                    longitude = 107.6,
                    hintText = "Hint 1",
                    orderIndex = 0,
                ),
            ),
        )
        val promotedTargetId = openMapRepository.publishOpenMap(
            title = "Promoted Route",
            openerName = "Rider",
            sourceRideId = 2L,
            openerPriceAmount = 15_000L,
            appTaxAmount = 0L,
            hints = listOf(
                RouteHintEntity(
                    openMapId = 0L,
                    latitude = -6.8,
                    longitude = 107.7,
                    hintText = "Hint 2",
                    orderIndex = 0,
                ),
            ),
        )

        openMapRepository.promoteOpenMap(
            openMapId = promotedTargetId,
            sellerRiderId = "local_rider",
            durationDays = 3,
            quote = PromotionQuote(
                normalFee = 10_000L,
                discountAmount = 2_000L,
                finalFee = 8_000L,
                discountPercent = 20,
                isProDiscountApplied = true,
                isLivePriceConfigured = true,
            ),
            startsAtMillis = now,
        )

        val ranked = openMapRepository.observePromotedOpenMaps(nowMillis = now + 1_000L).first()
        assertEquals(2, ranked.size)
        assertEquals(promotedTargetId, ranked.first().row.openMap.id)
        assertTrue(ranked.first().row.isPromotedActive)
        assertEquals(regularId, ranked.last().row.openMap.id)
        assertFalse(ranked.last().row.isPromotedActive)

        // After expiration window, promoted status drops and stale promotions expire
        val afterExpiry = now + TimeUnit.DAYS.toMillis(4)
        openMapRepository.expireStalePromotions(nowMillis = afterExpiry)
        val rankedAfterExpiry = openMapRepository.observePromotedOpenMaps(nowMillis = afterExpiry).first()
        assertFalse(rankedAfterExpiry.any { it.row.isPromotedActive })
    }

    @Test
    fun nullableLongNavTypePreservesNullAndValidIds() {
        val bundle = Bundle()
        NullableLongNavType.put(bundle, "focusRideId", null)
        assertNull(NullableLongNavType[bundle, "focusRideId"])
        assertNull(NullableLongNavType.parseValue("null"))
        assertEquals("null", NullableLongNavType.serializeAsValue(null))

        NullableLongNavType.put(bundle, "focusRideId", 42L)
        assertEquals(42L, NullableLongNavType[bundle, "focusRideId"])
        assertEquals(42L, NullableLongNavType.parseValue("42"))
        assertEquals("42", NullableLongNavType.serializeAsValue(42L))
    }

    @Test
    fun sidebarShowsIdleScrimAndDismissesWhenNotTracking() {
        var dismissed = false
        val rider = RiderEntity(id = "local_rider", displayName = "Naufal", email = "naufal@dawnride.app")

        composeRule.setContent {
            DawnRideTheme {
                DawnRideSidebarContainer(
                    isOpen = true,
                    onDismiss = { dismissed = true },
                    rider = rider,
                    activeRideState = ActiveRideState(status = TrackingStatus.Idle),
                    historicalRides = emptyList(),
                    isOffline = true,
                    hasOfflineMap = false,
                    onSelectDestination = {},
                ) {
                    Box(modifier = Modifier.fillMaxSize())
                }
            }
        }

        composeRule.onNodeWithTag("sidebar_idle_scrim").assertIsDisplayed()
        composeRule.onNodeWithTag("sidebar_live_map_pane").assertDoesNotExist()
        composeRule.onNodeWithTag("sidebar_idle_scrim").performClick()
        assertTrue(dismissed)
    }

    @Test
    fun sidebarShowsLiveMapPaneWithoutScrimWhenTracking() {
        val rider = RiderEntity(id = "local_rider", displayName = "Naufal", email = "naufal@dawnride.app")

        composeRule.setContent {
            DawnRideTheme {
                DawnRideSidebarContainer(
                    isOpen = true,
                    onDismiss = {},
                    rider = rider,
                    activeRideState = ActiveRideState(
                        status = TrackingStatus.Recording,
                        livePoints = listOf(
                            TrackPointEntity(
                                rideId = 0L,
                                sequenceIndex = 0,
                                latitude = -6.9175,
                                longitude = 107.6191,
                                isNewRoad = true,
                                recordedAtMillis = 1_000L,
                            ),
                        ),
                    ),
                    historicalRides = emptyList(),
                    isOffline = true,
                    hasOfflineMap = false,
                    onSelectDestination = {},
                ) {
                    Box(modifier = Modifier.fillMaxSize())
                }
            }
        }

        composeRule.onNodeWithTag("sidebar_live_map_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("sidebar_live_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("sidebar_live_map_my_location").assertIsDisplayed()
        composeRule.onNodeWithTag("sidebar_idle_scrim").assertDoesNotExist()
    }

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    @Test
    fun reTappingRidesBottomTabDoesNotPopOrRecreateRidesDestination() {
        lateinit var navController: NavHostController

        composeRule.setContent {
            navController = rememberNavController()
            val windowSizeClass = WindowSizeClass.calculateFromSize(DpSize(390.dp, 844.dp))
            DawnRideTheme {
                AppNavigationShell(
                    windowSizeClass = windowSizeClass,
                    navController = navController,
                )
            }
        }

        composeRule.onNodeWithTag("nav_item_rides").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rides_tab_LIVE_TRACK").assertIsDisplayed()

        val firstEntryId = navController.currentBackStackEntry?.id
        assertNotNull(firstEntryId)

        // Switch internal tab on Rides, then re-tap bottom nav Rides multiple times
        composeRule.onNodeWithTag("rides_tab_OPEN_MAPS").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("nav_item_rides").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_item_rides").performClick()
        composeRule.waitForIdle()

        assertEquals(firstEntryId, navController.currentBackStackEntry?.id)
        composeRule.onNodeWithTag("rides_tab_OPEN_MAPS").assertIsDisplayed()
    }
}
