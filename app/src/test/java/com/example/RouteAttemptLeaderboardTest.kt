package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DawnRideDatabase
import com.example.data.local.entity.PlanTier
import com.example.data.local.entity.RouteAttemptEntity
import com.example.data.local.entity.RouteHintEntity
import com.example.data.local.entity.TrackPointEntity
import com.example.data.repository.OpenMapRepository
import com.example.data.repository.RideRepository
import com.example.data.repository.RiderDefaults
import com.example.data.repository.RiderRepository
import com.example.data.repository.SaveRideOutcome
import com.example.data.repository.VehicleRepository
import com.example.domain.PlanEntitlementResolver
import com.example.location.TrackingStateHolder
import com.example.ui.components.RideShareCardData
import com.example.ui.components.RideShareCardSheetContent
import com.example.ui.theme.DawnRideTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RouteAttemptLeaderboardTest {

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
        rideRepository = RideRepository(database.rideDao(), riderRepository, database.openMapDao())
        openMapRepository = OpenMapRepository(database.openMapDao(), riderRepository, database.rideDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun buildSampleTrack(count: Int = 10, baseTime: Long = 1_800_000_000_000L): List<TrackPointEntity> {
        return (0 until count).map { idx ->
            TrackPointEntity(
                rideId = 0L,
                sequenceIndex = idx,
                latitude = -6.8800 + idx * 0.002,
                longitude = 107.6100,
                isNewRoad = idx % 2 == 0,
                recordedAtMillis = baseTime + idx * 1_000L,
            )
        }
    }

    @Test
    fun routeAttemptDaoOrdersVerifiedFastestFirstAndReturnsRiderBest() = runTest {
        val now = 1_800_000_000_000L
        riderRepository.ensureLocalRiderExists("seller_1")
        riderRepository.ensureLocalRiderExists("challenger_a")
        riderRepository.ensureLocalRiderExists("challenger_b")

        val refRideId = rideRepository.saveCompletedRide(
            vehicleId = 1L,
            vehicleName = "ZX-25R",
            vehicleColorIndex = 0,
            startedAtMillis = now - 300_000L,
            endedAtMillis = now,
            points = buildSampleTrack(),
            plan = PlanTier.PRO,
            riderId = "seller_1",
        )
        val openMapId = openMapRepository.publishOpenMap(
            title = "Punclut Ridge",
            openerName = "Raka",
            sourceRideId = refRideId,
            openerPriceAmount = 25_000L,
            appTaxAmount = 0L,
            hints = listOf(
                RouteHintEntity(
                    openMapId = 0L,
                    latitude = -6.88,
                    longitude = 107.61,
                    hintText = "Stay left",
                    orderIndex = 0,
                ),
            ),
            openerRiderId = "seller_1",
        )

        // Unverified fast attempt should rank AFTER verified attempts
        openMapRepository.insertRouteAttempt(
            RouteAttemptEntity(
                openMapId = openMapId,
                rideId = refRideId,
                riderId = "challenger_b",
                riderName = "Shortcut Rider",
                vehicleName = "Beat",
                vehicleColorIndex = 1,
                durationMillis = 90_000L,
                distanceMeters = 1_000.0,
                avgSpeedKmh = 40.0,
                matchPercent = 40.0,
                isVerifiedFinisher = false,
                recordedAtMillis = now + 1_000L,
            ),
        )
        // Verified slower attempt by challenger_a
        openMapRepository.insertRouteAttempt(
            RouteAttemptEntity(
                openMapId = openMapId,
                rideId = refRideId,
                riderId = "challenger_a",
                riderName = "Dimas",
                vehicleName = "CB150X",
                vehicleColorIndex = 2,
                durationMillis = 250_000L,
                distanceMeters = 1_800.0,
                avgSpeedKmh = 25.9,
                matchPercent = 90.0,
                isVerifiedFinisher = true,
                recordedAtMillis = now + 2_000L,
            ),
        )
        // Verified faster attempt by challenger_a
        openMapRepository.insertRouteAttempt(
            RouteAttemptEntity(
                openMapId = openMapId,
                rideId = refRideId,
                riderId = "challenger_a",
                riderName = "Dimas",
                vehicleName = "CB150X",
                vehicleColorIndex = 2,
                durationMillis = 200_000L,
                distanceMeters = 1_800.0,
                avgSpeedKmh = 32.4,
                matchPercent = 95.0,
                isVerifiedFinisher = true,
                recordedAtMillis = now + 3_000L,
            ),
        )

        val leaderboard = openMapRepository.observeLeaderboard(openMapId).first()
        assertEquals(4, leaderboard.size)
        // Order: Verified fastest (200s challenger_a), 250s challenger_a, 300s seller_1, unverified 90s challenger_b
        assertEquals(200_000L, leaderboard[0].durationMillis)
        assertTrue(leaderboard[0].isVerifiedFinisher)
        assertEquals(250_000L, leaderboard[1].durationMillis)
        assertEquals(300_000L, leaderboard[2].durationMillis)
        assertFalse(leaderboard[3].isVerifiedFinisher)

        val bestForA = openMapRepository.getBestAttemptForRider(openMapId, "challenger_a")
        assertNotNull(bestForA)
        assertEquals(200_000L, bestForA?.durationMillis)
    }

    @Test
    fun publishOpenMapAutomaticallyRecordsSellerVerifiedAttempt() = runTest {
        val now = 1_800_000_000_000L
        riderRepository.ensureLocalRiderExists("seller_1")
        val rideId = rideRepository.saveCompletedRide(
            vehicleId = 1L,
            vehicleName = "Yamaha XSR 155",
            vehicleColorIndex = 1,
            startedAtMillis = now - 600_000L,
            endedAtMillis = now,
            points = buildSampleTrack(),
            plan = PlanTier.FREE,
            riderId = "seller_1",
        )

        val openMapId = openMapRepository.publishOpenMap(
            title = "Cikole Loop",
            openerName = "Raka",
            sourceRideId = rideId,
            openerPriceAmount = 30_000L,
            appTaxAmount = 0L,
            hints = emptyList(),
            openerRiderId = "seller_1",
        )

        val attempts = openMapRepository.getLeaderboardSnapshot(openMapId)
        assertEquals(1, attempts.size)
        val initial = attempts.first()
        assertEquals("seller_1", initial.riderId)
        assertEquals(rideId, initial.rideId)
        assertEquals(600_000L, initial.durationMillis)
        assertEquals(100.0, initial.matchPercent, 0.01)
        assertTrue(initial.isVerifiedFinisher)
        assertTrue(initial.distanceMeters > 0.0)
    }

    @Test
    fun rideRepositoryAutoMatchesPurchasedOpenMapIncludingQuotaPendingFlush() = runTest {
        val now = 1_800_000_000_000L
        riderRepository.ensureLocalRiderExists("seller_1")
        riderRepository.ensureLocalRiderExists(RiderDefaults.LOCAL_RIDER_ID)

        val refPoints = buildSampleTrack(count = 10, baseTime = now - 1_000_000L)
        val sellerRideId = rideRepository.saveCompletedRide(
            vehicleId = 99L,
            vehicleName = "ZX-25R",
            vehicleColorIndex = 0,
            startedAtMillis = now - 900_000L,
            endedAtMillis = now - 300_000L,
            points = refPoints,
            plan = PlanTier.PRO,
            riderId = "seller_1",
        )
        val openMapId = openMapRepository.publishOpenMap(
            title = "Lembang Challenge",
            openerName = "Raka",
            sourceRideId = sellerRideId,
            openerPriceAmount = 20_000L,
            appTaxAmount = 0L,
            hints = emptyList(),
            openerRiderId = "seller_1",
        )
        // Local FREE rider buys the Open Map
        openMapRepository.recordPurchase(
            openMapId = openMapId,
            openerPricePaid = 20_000L,
            appTaxPaid = 0L,
            buyerRiderId = RiderDefaults.LOCAL_RIDER_ID,
        )

        val trackingStateHolder = TrackingStateHolder()

        // 1) Verified attempt (8/10 = 80% >= 70%)
        val verifiedRideId = rideRepository.saveCompletedRide(
            vehicleId = 1L,
            vehicleName = "CBR150R",
            vehicleColorIndex = 0,
            startedAtMillis = now - 200_000L,
            endedAtMillis = now - 50_000L,
            points = refPoints.take(8).mapIndexed { i, p -> p.copy(id = 0L, rideId = 0L, sequenceIndex = i) },
            plan = PlanTier.FREE,
            riderId = RiderDefaults.LOCAL_RIDER_ID,
        )

        // 2) Unverified partial attempt (5/10 = 50% < 70%)
        val unverifiedRideId = rideRepository.saveCompletedRide(
            vehicleId = 1L,
            vehicleName = "CBR150R",
            vehicleColorIndex = 0,
            startedAtMillis = now - 180_000L,
            endedAtMillis = now - 40_000L,
            points = refPoints.take(5).mapIndexed { i, p -> p.copy(id = 0L, rideId = 0L, sequenceIndex = i) },
            plan = PlanTier.FREE,
            riderId = RiderDefaults.LOCAL_RIDER_ID,
        )

        // Fill up to FREE 20-ride quota
        val savedIds = mutableListOf(verifiedRideId, unverifiedRideId)
        val unrelatedPoints = listOf(
            TrackPointEntity(rideId = 0L, sequenceIndex = 0, latitude = -7.25, longitude = 112.75, isNewRoad = true, recordedAtMillis = now),
            TrackPointEntity(rideId = 0L, sequenceIndex = 1, latitude = -7.26, longitude = 112.76, isNewRoad = true, recordedAtMillis = now + 5_000L),
        )
        repeat(PlanEntitlementResolver.FREE_MAX_SAVED_RIDES - 2) { idx ->
            val id = rideRepository.saveCompletedRide(
                vehicleId = 1L,
                vehicleName = "CBR150R",
                vehicleColorIndex = 0,
                startedAtMillis = now - 10_000_000L + idx * 10_000L,
                endedAtMillis = now - 10_000_000L + idx * 10_000L + 5_000L,
                points = unrelatedPoints,
                plan = PlanTier.FREE,
                riderId = RiderDefaults.LOCAL_RIDER_ID,
            )
            savedIds.add(id)
        }

        // 21st ride is faster & covers 100% -> blocked by quota first
        val blockedOutcome = rideRepository.attemptSaveCompletedRide(
            vehicleId = 1L,
            vehicleName = "CBR150R",
            vehicleColorIndex = 0,
            startedAtMillis = now - 100_000L,
            endedAtMillis = now,
            points = refPoints.mapIndexed { i, p -> p.copy(id = 0L, rideId = 0L, sequenceIndex = i) },
            trackingStateHolder = trackingStateHolder,
            riderId = RiderDefaults.LOCAL_RIDER_ID,
            nowMillis = now,
        )
        assertTrue(blockedOutcome is SaveRideOutcome.QuotaReached)

        // Delete 1 old unrelated ride -> flushes pending 21st ride & auto-matches Open Map!
        val oldestUnrelatedId = savedIds.last()
        val flushedRideId = rideRepository.deleteRidesAndFlushPending(
            rideIds = listOf(oldestUnrelatedId),
            trackingStateHolder = trackingStateHolder,
        )
        assertNotNull(flushedRideId)

        val leaderboard = openMapRepository.getLeaderboardSnapshot(openMapId)
        // Expected entries: seller (1) + verifiedRide (80%) + unverifiedRide (50%) + flushedRide (100%) = 4
        assertEquals(4, leaderboard.size)

        val verifiedAttempt = leaderboard.first { it.rideId == verifiedRideId }
        assertTrue(verifiedAttempt.isVerifiedFinisher)
        assertEquals(80.0, verifiedAttempt.matchPercent, 0.01)

        val unverifiedAttempt = leaderboard.first { it.rideId == unverifiedRideId }
        assertFalse(unverifiedAttempt.isVerifiedFinisher)
        assertEquals(50.0, unverifiedAttempt.matchPercent, 0.01)

        val flushedAttempt = leaderboard.first { it.rideId == flushedRideId }
        assertTrue(flushedAttempt.isVerifiedFinisher)
        assertEquals(100.0, flushedAttempt.matchPercent, 0.01)
        assertEquals(flushedRideId, leaderboard.first().rideId) // fastest verified (100s) is Rank #1
    }

    @Test
    fun rideShareCardSheetUnpublishedShowsPublishCtaAndInkToggle() {
        var publishedRideId: Long? = null
        val data = RideShareCardData(
            rideId = 42L,
            rideTitle = "Morning Sunmori",
            riderName = "Rider",
            vehicleName = "ZX-25R",
            vehicleColorIndex = 0,
            points = buildSampleTrack(count = 6),
            durationMillis = 1_230_000L,
            distanceMeters = 18_400.0,
            avgSpeedKmh = 53.8,
            hasNewRoads = true,
            openMapId = null,
        )

        composeRule.setContent {
            DawnRideTheme {
                RideShareCardSheetContent(
                    data = data,
                    onDismiss = {},
                    onPublishToOpenMaps = { id -> publishedRideId = id },
                )
            }
        }

        // Default mode is Transparent Sticker with Ink toggles visible
        composeRule.onNodeWithTag("share_mode_transparent").assertIsDisplayed()
        composeRule.onNodeWithTag("share_mode_obsidian").assertIsDisplayed()
        composeRule.onNodeWithTag("share_ink_light").assertIsDisplayed()
        composeRule.onNodeWithTag("share_ink_dark").assertIsDisplayed()
        composeRule.onNodeWithTag("share_card_preview_transparent").assertIsDisplayed()
        composeRule.onNodeWithText("NEW ROAD").assertIsDisplayed()
        composeRule.onNodeWithText("DAWNRIDE").assertIsDisplayed()

        // Switch ink toggle
        composeRule.onNodeWithTag("share_ink_dark").performClick()
        composeRule.waitForIdle()

        // Switch to Obsidian Card -> ink toggles hidden, Obsidian preview shown
        composeRule.onNodeWithTag("share_mode_obsidian").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("share_ink_light").assertDoesNotExist()
        composeRule.onNodeWithTag("share_card_preview_obsidian").assertIsDisplayed()

        // Publish ke Open Maps CTA visible for unpublished ride & triggers callback
        composeRule.onNodeWithTag("share_publish_open_maps_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertEquals(42L, publishedRideId)
    }

    @Test
    fun rideShareCardSheetPublishedShowsRankAndChallengeCallout() {
        val data = RideShareCardData(
            rideId = 99L,
            rideTitle = "Dago - Punclut - Lembang",
            riderName = "Raka Pratama",
            vehicleName = "Yamaha XSR 155",
            vehicleColorIndex = 1,
            points = buildSampleTrack(count = 6),
            durationMillis = 1_140_000L,
            distanceMeters = 12_600.0,
            avgSpeedKmh = 39.8,
            hasNewRoads = false,
            openMapId = 1L,
            openMapCode = "DR-OM-001",
            openMapTitle = "Dago - Punclut - Lembang",
            rank = 1,
            isVerifiedFinisher = true,
        )

        composeRule.setContent {
            DawnRideTheme {
                RideShareCardSheetContent(
                    data = data,
                    onDismiss = {},
                    onPublishToOpenMaps = null,
                )
            }
        }

        composeRule.onNodeWithText("RANK #1 • VERIFIED").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Beat this record on DawnRide").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("DR-OM-001 • Dago - Punclut - Lembang").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("share_ig_story_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("share_image_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("share_save_png_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("share_publish_open_maps_button").assertDoesNotExist()
    }
}
