package com.example

import android.content.Context
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.rememberNavController
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DawnRideDatabase
import com.example.data.local.entity.DawnCallEntity
import com.example.data.local.entity.DawnCallRsvpEntity
import com.example.data.local.entity.DawnCallWithRsvps
import com.example.data.local.entity.OpenMapEntity
import com.example.data.local.entity.OpenMapWithHints
import com.example.data.local.entity.PlanTier
import com.example.data.local.entity.RecurrenceRule
import com.example.data.local.entity.RideEntity
import com.example.data.local.entity.RideWithPoints
import com.example.data.local.entity.RiderEntity
import com.example.data.local.entity.RoadConditionTag
import com.example.data.local.entity.RouteHintEntity
import com.example.data.local.entity.RsvpStatus
import com.example.data.local.entity.TrackPointEntity
import com.example.data.repository.CommunityRepository
import com.example.data.repository.CreateCrewResult
import com.example.data.repository.CreateDawnCallResult
import com.example.data.repository.JoinCrewResult
import com.example.data.repository.OpenMapRepository
import com.example.data.repository.RideRepository
import com.example.data.repository.RiderDefaults
import com.example.data.repository.RiderRepository
import com.example.data.repository.RsvpResult
import com.example.data.repository.SubmitReviewResult
import com.example.data.repository.VehicleRepository
import com.example.domain.PlanEntitlementResolver
import com.example.domain.RouteComparator
import com.example.ui.navigation.AppNavigationShell
import com.example.ui.screens.community.AddFavoriteRouteDialog
import com.example.ui.screens.community.CrewDetailUiState
import com.example.ui.screens.community.DawnCallSummaryCard
import com.example.ui.theme.DawnRideTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class CommunityFeatureTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var database: DawnRideDatabase
    private lateinit var riderRepository: RiderRepository
    private lateinit var vehicleRepository: VehicleRepository
    private lateinit var rideRepository: RideRepository
    private lateinit var communityRepository: CommunityRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, DawnRideDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        riderRepository = RiderRepository(database.riderDao())
        vehicleRepository = VehicleRepository(database.vehicleDao(), riderRepository)
        rideRepository = RideRepository(database.rideDao(), riderRepository)
        communityRepository = CommunityRepository(
            communityDao = database.communityDao(),
            riderRepository = riderRepository,
            vehicleDao = database.vehicleDao(),
            rideDao = database.rideDao(),
            openMapDao = database.openMapDao(),
            appContext = null,
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun planEntitlementResolverEnforcesFreeVsProCommunityRules() {
        val now = 1_800_000_000_000L

        val free = PlanEntitlementResolver.resolve(
            rider = RiderEntity(id = "r_free", displayName = "Free", plan = PlanTier.FREE),
            nowMillis = now,
        )
        assertEquals(1, free.maxJoinedCrews)
        assertFalse(free.canCreateCrew)
        assertFalse(free.canCreateRecurringDawnCall)
        assertEquals(30L, free.dawnCallArchiveWindowDays)
        assertTrue(PlanEntitlementResolver.canJoinAnotherCrew(free, 0))
        assertFalse(PlanEntitlementResolver.canJoinAnotherCrew(free, 1))
        assertTrue(PlanEntitlementResolver.isDawnCallArchiveVisible(free, now + TimeUnit.DAYS.toMillis(1), now))
        assertFalse(PlanEntitlementResolver.isDawnCallArchiveVisible(free, now - TimeUnit.DAYS.toMillis(35), now))

        val pro = PlanEntitlementResolver.resolve(
            rider = RiderEntity(
                id = "r_pro",
                displayName = "Pro",
                plan = PlanTier.PRO,
                subscriptionStartedAtMillis = now - 1_000L,
                planExpiresAtMillis = now + TimeUnit.DAYS.toMillis(30),
            ),
            nowMillis = now,
        )
        assertEquals(Int.MAX_VALUE, pro.maxJoinedCrews)
        assertTrue(pro.canCreateCrew)
        assertTrue(pro.canCreateRecurringDawnCall)
        assertEquals(null, pro.dawnCallArchiveWindowDays)
        assertTrue(PlanEntitlementResolver.canJoinAnotherCrew(pro, 5))
        assertTrue(PlanEntitlementResolver.isDawnCallArchiveVisible(pro, now - TimeUnit.DAYS.toMillis(90), now))
    }

    @Test
    fun routeComparatorVerifyTrackEnforces70PercentThreshold() {
        val reference = (0 until 10).map { idx ->
            TrackPointEntity(
                rideId = 1L,
                sequenceIndex = idx,
                latitude = -6.8800 + idx * 0.002,
                longitude = 107.6100,
                isNewRoad = true,
                recordedAtMillis = 1_000L + idx * 1_000L,
            )
        }

        val partial60 = reference.take(6)
        val failResult = RouteComparator.verifyTrackAgainstReference(reference, partial60)
        assertEquals(60.0, failResult.matchPercent, 0.01)
        assertFalse(failResult.isVerifiedFinisher)

        val partial70 = reference.take(7)
        val passResult = RouteComparator.verifyTrackAgainstReference(reference, partial70)
        assertEquals(70.0, passResult.matchPercent, 0.01)
        assertTrue(passResult.isVerifiedFinisher)

        val emptyResult = RouteComparator.verifyTrackAgainstReference(reference, emptyList())
        assertEquals(0.0, emptyResult.matchPercent, 0.01)
        assertFalse(emptyResult.isVerifiedFinisher)
    }

    @Test
    fun communityRepositoryEnforcesFreeCrewLimitAndProCreation() = runTest {
        communityRepository.ensureSeedData()

        // FREE rider joins 1st crew successfully
        val firstJoin = communityRepository.joinCrewByCode("DAWN-BDG1")
        assertTrue(firstJoin is JoinCrewResult.Success)

        // FREE rider blocked on 2nd crew
        val secondJoin = communityRepository.joinCrewByCode("LMBG-2026")
        assertEquals(JoinCrewResult.FreeLimitReached, secondJoin)

        // FREE rider cannot create a crew
        val freeCreate = communityRepository.createCrew("Bandung Night", "Ride malam")
        assertEquals(CreateCrewResult.ProRequired, freeCreate)

        // Upgrade to PRO -> can join 2nd crew and create new crew
        riderRepository.activateProSubscription()
        val proJoin = communityRepository.joinCrewByCode("LMBG-2026")
        assertTrue(proJoin is JoinCrewResult.Success)

        val proCreate = communityRepository.createCrew("Bandung Night", "Ride malam")
        assertTrue(proCreate is CreateCrewResult.Success)
    }

    @Test
    fun rsvpGoingAllowsUnlimitedParticipantsAndUpdatesOrCancels() = runTest {
        val now = 1_800_000_000_000L

        // Prepare 3 riders each with a vehicle; rider_1 has PRO to create Crew
        listOf("rider_1", "rider_2", "rider_3").forEach { id ->
            riderRepository.ensureLocalRiderExists(id)
            vehicleRepository.addVehicle(name = "Motor $id", plan = PlanTier.PRO, riderId = id, nowMillis = now)
        }
        riderRepository.activateProSubscription(
            startsAtMillis = now - 10_000L,
            expiresAtMillis = now + 100_000L,
            riderId = "rider_1",
        )
        val v1 = database.vehicleDao().getVehicles("rider_1").first().id
        val v2 = database.vehicleDao().getVehicles("rider_2").first().id
        val v3 = database.vehicleDao().getVehicles("rider_3").first().id

        // Create crew & reference ride
        val createdCrew = communityRepository.createCrew("Unlimited Test Crew", "Test", riderId = "rider_1", nowMillis = now)
        val crewId = (createdCrew as CreateCrewResult.Success).crewId
        val refRideId = rideRepository.saveCompletedRide(
            vehicleId = v1,
            vehicleName = "Motor rider_1",
            vehicleColorIndex = 0,
            startedAtMillis = now - 5_000L,
            endedAtMillis = now - 1_000L,
            points = listOf(
                TrackPointEntity(rideId = 0L, sequenceIndex = 0, latitude = -6.88, longitude = 107.61, isNewRoad = true, recordedAtMillis = now - 5_000L),
                TrackPointEntity(rideId = 0L, sequenceIndex = 1, latitude = -6.87, longitude = 107.62, isNewRoad = true, recordedAtMillis = now - 3_000L),
            ),
            plan = PlanTier.PRO,
            riderId = "rider_1",
        )

        val createdCall = communityRepository.createDawnCall(
            crewId = crewId,
            title = "Sunmori Tanpa Batas",
            sourceRideId = refRideId,
            openMapId = null,
            routeTitle = "Dago Loop",
            departureAtMillis = now + 86_400_000L,
            meetingPointName = "SPBU Dago",
            meetingLat = -6.88,
            meetingLon = 107.61,
            recurrenceRule = RecurrenceRule.NONE,
            riderId = "rider_1",
            nowMillis = now,
        )
        val dawnCallId = (createdCall as CreateDawnCallResult.Success).dawnCallId

        assertEquals(RsvpResult.Success, communityRepository.submitRsvp(dawnCallId, v1, RsvpStatus.GOING, "rider_1", now))
        assertEquals(RsvpResult.Success, communityRepository.submitRsvp(dawnCallId, v2, RsvpStatus.GOING, "rider_2", now))
        assertEquals(RsvpResult.Success, communityRepository.submitRsvp(dawnCallId, v3, RsvpStatus.GOING, "rider_3", now))

        val afterThree = communityRepository.observeDawnCall(dawnCallId).first()!!
        assertEquals(3, afterThree.rsvps.count { it.status == RsvpStatus.GOING })

        // Existing GOING rider updating RSVP still succeeds
        assertEquals(RsvpResult.Success, communityRepository.submitRsvp(dawnCallId, v1, RsvpStatus.GOING, "rider_1", now))

        // Rider 2 cancels -> count becomes 2
        assertEquals(RsvpResult.Success, communityRepository.submitRsvp(dawnCallId, v2, RsvpStatus.CANCELLED, "rider_2", now))
        val afterCancel = communityRepository.observeDawnCall(dawnCallId).first()!!
        assertEquals(2, afterCancel.rsvps.count { it.status == RsvpStatus.GOING })
    }

    @Test
    fun addFavoriteRouteSupportsPurchasedOpenMapAndResolvesDistance() = runTest {
        val now = 1_800_000_000_000L
        val openMapRepository = OpenMapRepository(database.openMapDao(), riderRepository, database.rideDao())
        riderRepository.ensureLocalRiderExists("seller_1")
        riderRepository.ensureLocalRiderExists(RiderDefaults.LOCAL_RIDER_ID)
        riderRepository.activateProSubscription(
            startsAtMillis = now - 10_000L,
            expiresAtMillis = now + 100_000L,
            riderId = RiderDefaults.LOCAL_RIDER_ID,
        )
        val createdCrew = communityRepository.createCrew("Bandung Explorer", "Rute dibeli", riderId = RiderDefaults.LOCAL_RIDER_ID, nowMillis = now)
        val crewId = (createdCrew as CreateCrewResult.Success).crewId

        val sellerRideId = rideRepository.saveCompletedRide(
            vehicleId = 1L,
            vehicleName = "ZX-25R",
            vehicleColorIndex = 0,
            startedAtMillis = now - 600_000L,
            endedAtMillis = now,
            points = listOf(
                TrackPointEntity(rideId = 0L, sequenceIndex = 0, latitude = -6.8842, longitude = 107.6134, isNewRoad = true, recordedAtMillis = now - 600_000L),
                TrackPointEntity(rideId = 0L, sequenceIndex = 1, latitude = -6.8580, longitude = 107.6230, isNewRoad = true, recordedAtMillis = now - 300_000L),
                TrackPointEntity(rideId = 0L, sequenceIndex = 2, latitude = -6.8124, longitude = 107.6180, isNewRoad = true, recordedAtMillis = now),
            ),
            plan = PlanTier.PRO,
            riderId = "seller_1",
        )
        val openMapId = openMapRepository.publishOpenMap(
            title = "Punclut Ridge Express",
            openerName = "Raka",
            sourceRideId = sellerRideId,
            openerPriceAmount = 25_000L,
            appTaxAmount = 0L,
            hints = emptyList(),
            openerRiderId = "seller_1",
        )
        openMapRepository.recordPurchase(
            openMapId = openMapId,
            openerPricePaid = 25_000L,
            appTaxPaid = 0L,
            buyerRiderId = RiderDefaults.LOCAL_RIDER_ID,
        )

        val added = communityRepository.addFavoriteRoute(
            crewId = crewId,
            title = "Dago Beli",
            sourceRideId = null,
            openMapId = openMapId,
            riderId = RiderDefaults.LOCAL_RIDER_ID,
            nowMillis = now,
        )
        assertTrue(added)

        val crew = communityRepository.observeCrew(crewId).first()!!
        assertEquals(1, crew.favoriteRoutes.size)
        val fav = crew.favoriteRoutes.first()
        assertEquals(openMapId, fav.openMapId)
        assertEquals(sellerRideId, fav.sourceRideId)
        assertTrue(fav.distanceMeters > 0.0)
    }

    @Test
    fun dawnCallSummaryCardShowsParticipantCountWithoutQuotaLimit() {
        val now = 1_800_000_000_000L
        val callWithRsvps = DawnCallWithRsvps(
            dawnCall = DawnCallEntity(
                id = 7L,
                crewId = 1L,
                creatorRiderId = "r1",
                title = "Sunmori Subang",
                sourceRideId = 1L,
                openMapId = null,
                routeTitle = "Dago - Subang",
                departureAtMillis = now + 86_400_000L,
                quota = 8,
                meetingPointName = "SPBU Dago",
                meetingLat = -6.88,
                meetingLon = 107.61,
                recurrenceRule = RecurrenceRule.NONE,
                createdAtMillis = now,
            ),
            rsvps = listOf(
                DawnCallRsvpEntity(1L, 7L, "r1", "Raka", 1L, "ZX-25R", 0, RsvpStatus.GOING, now),
                DawnCallRsvpEntity(2L, 7L, "r2", "Dimas", 2L, "XSR 155", 1, RsvpStatus.GOING, now),
            ),
        )

        composeRule.setContent {
            DawnRideTheme {
                DawnCallSummaryCard(
                    callWithRsvps = callWithRsvps,
                    onClick = {},
                )
            }
        }

        composeRule.onNodeWithText("2 Peserta").assertIsDisplayed()
        composeRule.onNodeWithText("2 / 8 Peserta").assertDoesNotExist()
        composeRule.onNodeWithText("2 / 8 Rider").assertDoesNotExist()
        composeRule.onNodeWithText("Penuh (2/8)").assertDoesNotExist()
    }

    @Test
    fun addFavoriteRouteDialogShowsPurchasedOpenMapsEvenWithManyRides() {
        val now = 1_800_000_000_000L
        val rides = (1L..5L).map { idx ->
            RideWithPoints(
                ride = RideEntity(
                    id = idx,
                    riderId = RiderDefaults.LOCAL_RIDER_ID,
                    vehicleId = 1L,
                    vehicleName = "Motor $idx",
                    vehicleColorIndex = 0,
                    startedAtMillis = now - 10_000L,
                    endedAtMillis = now,
                    hasNewRoads = false,
                ),
                points = listOf(
                    TrackPointEntity(rideId = idx, sequenceIndex = 0, latitude = -6.88, longitude = 107.61, isNewRoad = false, recordedAtMillis = now - 10_000L),
                    TrackPointEntity(rideId = idx, sequenceIndex = 1, latitude = -6.87, longitude = 107.62, isNewRoad = false, recordedAtMillis = now),
                ),
            )
        }
        val purchasedMap = OpenMapWithHints(
            openMap = OpenMapEntity(
                id = 55L,
                title = "Dago - Punclut - Lembang",
                openerRiderId = "crew_founder_raka",
                openerName = "Raka Pratama",
                sourceRideId = 99L,
                openerPriceAmount = 25_000L,
                appTaxAmount = 0L,
                createdAtMillis = now,
            ),
            hints = listOf(
                RouteHintEntity(1L, 55L, -6.87, 107.61, "Tikungan tajam", 0),
            ),
        )
        var confirmedTitle: String? = null
        var confirmedRideId: Long? = null
        var confirmedOpenMapId: Long? = null

        composeRule.setContent {
            DawnRideTheme {
                AddFavoriteRouteDialog(
                    uiState = CrewDetailUiState(
                        availableRides = rides,
                        purchasedOpenMaps = listOf(purchasedMap),
                        purchasedMapIds = setOf(55L),
                    ),
                    onDismiss = {},
                    onConfirm = { t, rId, oId ->
                        confirmedTitle = t
                        confirmedRideId = rId
                        confirmedOpenMapId = oId
                    },
                )
            }
        }

        composeRule.onNodeWithTag("favorite_source_purchased").assertIsDisplayed()
        composeRule.onNodeWithTag("favorite_choice_openmap_55").assertIsDisplayed()
        composeRule.onNodeWithTag("favorite_route_save_button").performClick()

        assertEquals("Dago - Punclut - Lembang", confirmedTitle)
        assertEquals(99L, confirmedRideId)
        assertEquals(55L, confirmedOpenMapId)
    }

    @Test
    fun gpsVerifiedReviewRejectsBelow70PercentAndAcceptsAbove70Percent() = runTest {
        val now = 1_800_000_000_000L
        communityRepository.ensureSeedData(now)

        // Get seeded upcoming Dawn Call (6 reference points)
        val seededCalls = communityRepository.observeAllDawnCalls().first()
        val targetCall = seededCalls.first { it.dawnCall.title == "Sunmori Punclut Ridge" }.dawnCall
        val refPoints = communityRepository.getReferenceRideWithPoints(targetCall)!!.points

        // Save a rider's ride with only 3/6 matching points (50%)
        riderRepository.ensureLocalRiderExists()
        val lowMatchRideId = rideRepository.saveCompletedRide(
            vehicleId = 1L,
            vehicleName = "CBR150R",
            vehicleColorIndex = 0,
            startedAtMillis = now - 20_000L,
            endedAtMillis = now - 10_000L,
            points = refPoints.take(3).mapIndexed { i, p -> p.copy(id = 0L, rideId = 0L, sequenceIndex = i) },
            plan = PlanTier.FREE,
        )

        val rejected = communityRepository.submitVerifiedReview(
            dawnCallId = targetCall.id,
            recordedRideId = lowMatchRideId,
            rating = 5,
            comment = "Harusnya ditolak karena belum 70%",
            roadCondition = RoadConditionTag.SMOOTH,
        )
        assertTrue(rejected is SubmitReviewResult.NotVerified)
        assertEquals(50.0, (rejected as SubmitReviewResult.NotVerified).matchPercent, 0.1)

        // Save a rider's ride with 5/6 matching points (~83.3%)
        val highMatchRideId = rideRepository.saveCompletedRide(
            vehicleId = 1L,
            vehicleName = "CBR150R",
            vehicleColorIndex = 0,
            startedAtMillis = now - 9_000L,
            endedAtMillis = now - 1_000L,
            points = refPoints.take(5).mapIndexed { i, p -> p.copy(id = 0L, rideId = 0L, sequenceIndex = i) },
            plan = PlanTier.FREE,
        )

        val accepted = communityRepository.submitVerifiedReview(
            dawnCallId = targetCall.id,
            recordedRideId = highMatchRideId,
            rating = 5,
            comment = "Jalur pagi mantap dan aspal mulus",
            roadCondition = RoadConditionTag.SMOOTH,
        )
        assertTrue(accepted is SubmitReviewResult.Success)
        assertTrue((accepted as SubmitReviewResult.Success).matchPercent >= 70.0)

        // Offline-first: pending count > 0 before sync, becomes 0 after syncPendingChanges()
        assertTrue(communityRepository.observePendingSyncCount().first() > 0)
        communityRepository.syncPendingChanges()
        assertEquals(0, communityRepository.observePendingSyncCount().first())
    }

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    @Test
    fun fourTabBottomBarPreservesOpenMapsAndNavigatesToCommunity() {
        composeRule.setContent {
            val navController = rememberNavController()
            val windowSizeClass = WindowSizeClass.calculateFromSize(DpSize(390.dp, 844.dp))
            DawnRideTheme {
                AppNavigationShell(
                    windowSizeClass = windowSizeClass,
                    navController = navController,
                )
            }
        }

        composeRule.onNodeWithTag("nav_item_dashboard").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_item_rides").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_item_community").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_item_garage").assertIsDisplayed()

        // Ensure Open Maps access in Rides tab works smoothly
        composeRule.onNodeWithTag("nav_item_rides").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rides_tab_OPEN_MAPS").assertIsDisplayed()
        composeRule.onNodeWithTag("rides_tab_OPEN_MAPS").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rides_tab_OPEN_MAPS").assertIsDisplayed()

        // Navigate to Community tab
        composeRule.onNodeWithTag("nav_item_community").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("community_tab_CREW").assertIsDisplayed()
        composeRule.onNodeWithTag("community_tab_DAWN_CALL").assertIsDisplayed()
        composeRule.onNodeWithTag("community_tab_REVIEWS").assertIsDisplayed()
    }
}
