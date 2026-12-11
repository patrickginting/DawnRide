package com.example.data.repository

import android.content.Context
import com.example.data.local.dao.CommunityDao
import com.example.data.local.dao.OpenMapDao
import com.example.data.local.dao.RideDao
import com.example.data.local.dao.VehicleDao
import com.example.data.local.entity.BackupStatus
import com.example.data.local.entity.CommunitySyncStatus
import com.example.data.local.entity.CrewEntity
import com.example.data.local.entity.CrewFavoriteRouteEntity
import com.example.data.local.entity.CrewMemberEntity
import com.example.data.local.entity.CrewRole
import com.example.data.local.entity.CrewWithDetails
import com.example.data.local.entity.DawnCallEntity
import com.example.data.local.entity.DawnCallRsvpEntity
import com.example.data.local.entity.DawnCallWithRsvps
import com.example.data.local.entity.OpenMapEntity
import com.example.data.local.entity.PurchaseEntity
import com.example.data.local.entity.RecurrenceRule
import com.example.data.local.entity.RideEntity
import com.example.data.local.entity.RideWithPoints
import com.example.data.local.entity.RoadConditionTag
import com.example.data.local.entity.RouteAttemptEntity
import com.example.data.local.entity.RouteHintEntity
import com.example.data.local.entity.RouteReviewEntity
import com.example.data.local.entity.RsvpStatus
import com.example.data.local.entity.TrackPointEntity
import com.example.data.worker.CommunitySyncWorker
import com.example.domain.PlanEntitlementResolver
import com.example.domain.RouteComparator
import com.example.domain.RouteVerificationResult
import kotlinx.coroutines.flow.Flow
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.random.Random

sealed interface JoinCrewResult {
    data class Success(val crewId: Long) : JoinCrewResult
    data object InvalidCode : JoinCrewResult
    data class AlreadyMember(val crewId: Long) : JoinCrewResult
    data object FreeLimitReached : JoinCrewResult
}

sealed interface CreateCrewResult {
    data class Success(val crewId: Long, val inviteCode: String) : CreateCrewResult
    data object ProRequired : CreateCrewResult
    data class InvalidInput(val message: String) : CreateCrewResult
}

sealed interface RegenerateCodeResult {
    data class Success(val newCode: String) : RegenerateCodeResult
    data object Unauthorized : RegenerateCodeResult
    data object ProRequired : RegenerateCodeResult
}

sealed interface CreateDawnCallResult {
    data class Success(val dawnCallId: Long) : CreateDawnCallResult
    data object ProRequiredForRecurring : CreateDawnCallResult
    data class InvalidInput(val message: String) : CreateDawnCallResult
}

sealed interface RsvpResult {
    data object Success : RsvpResult
    data class QuotaFull(val maxQuota: Int) : RsvpResult
    data object VehicleRequired : RsvpResult
    data object DawnCallNotFound : RsvpResult
}

sealed interface SubmitReviewResult {
    data class Success(val reviewId: Long, val matchPercent: Double) : SubmitReviewResult
    data class NotVerified(val matchPercent: Double) : SubmitReviewResult
    data class InvalidInput(val message: String) : SubmitReviewResult
}

class CommunityRepository(
    private val communityDao: CommunityDao,
    private val riderRepository: RiderRepository,
    private val vehicleDao: VehicleDao,
    private val rideDao: RideDao,
    private val openMapDao: OpenMapDao,
    private val appContext: Context? = null,
) {
    fun observeAllCrews(): Flow<List<CrewWithDetails>> =
        communityDao.observeAllCrewsWithDetails()

    fun observeJoinedCrews(riderId: String = RiderDefaults.LOCAL_RIDER_ID): Flow<List<CrewWithDetails>> =
        communityDao.observeJoinedCrewsWithDetails(riderId)

    fun observeCrew(crewId: Long): Flow<CrewWithDetails?> =
        communityDao.observeCrewWithDetails(crewId)

    fun observeAllDawnCalls(): Flow<List<DawnCallWithRsvps>> =
        communityDao.observeAllDawnCallsWithRsvps()

    fun observeJoinedDawnCalls(riderId: String = RiderDefaults.LOCAL_RIDER_ID): Flow<List<DawnCallWithRsvps>> =
        communityDao.observeJoinedDawnCallsWithRsvps(riderId)

    fun observeDawnCallsForCrew(crewId: Long): Flow<List<DawnCallWithRsvps>> =
        communityDao.observeDawnCallsForCrew(crewId)

    fun observeDawnCall(dawnCallId: Long): Flow<DawnCallWithRsvps?> =
        communityDao.observeDawnCallWithRsvps(dawnCallId)

    fun observeAllReviews(): Flow<List<RouteReviewEntity>> =
        communityDao.observeAllReviews()

    fun observeReviewsForDawnCall(dawnCallId: Long): Flow<List<RouteReviewEntity>> =
        communityDao.observeReviewsForDawnCall(dawnCallId)

    fun observeReviewsForOpenMap(openMapId: Long): Flow<List<RouteReviewEntity>> =
        communityDao.observeReviewsForOpenMap(openMapId)

    fun observePendingSyncCount(): Flow<Int> =
        communityDao.observePendingSyncCount()

    suspend fun ensureSeedData(nowMillis: Long = System.currentTimeMillis()) {
        val founderId = "crew_founder_raka"
        val memberId = "crew_member_dimas"
        var seededDagoRideId: Long? = null
        var seededCikoleRideId: Long? = null
        var seededDagoPoints: List<TrackPointEntity>? = null

        if (communityDao.getCrewCount() == 0) {
            // Seed system riders for reference tracks so local_rider's My Rides stays clean
            riderRepository.ensureLocalRiderExists(founderId)
            riderRepository.ensureLocalRiderExists(memberId)

            val dagoRidePoints = listOf(
                TrackPointEntity(rideId = 0L, sequenceIndex = 0, latitude = -6.8842, longitude = 107.6134, isNewRoad = true, recordedAtMillis = nowMillis - 10_000L),
                TrackPointEntity(rideId = 0L, sequenceIndex = 1, latitude = -6.8720, longitude = 107.6185, isNewRoad = true, recordedAtMillis = nowMillis - 9_000L),
                TrackPointEntity(rideId = 0L, sequenceIndex = 2, latitude = -6.8580, longitude = 107.6230, isNewRoad = true, recordedAtMillis = nowMillis - 8_000L),
                TrackPointEntity(rideId = 0L, sequenceIndex = 3, latitude = -6.8440, longitude = 107.6245, isNewRoad = true, recordedAtMillis = nowMillis - 7_000L),
                TrackPointEntity(rideId = 0L, sequenceIndex = 4, latitude = -6.8260, longitude = 107.6210, isNewRoad = true, recordedAtMillis = nowMillis - 6_000L),
                TrackPointEntity(rideId = 0L, sequenceIndex = 5, latitude = -6.8124, longitude = 107.6180, isNewRoad = true, recordedAtMillis = nowMillis - 5_000L),
            )
            seededDagoPoints = dagoRidePoints
            val dagoSeedRideId = rideDao.saveCompletedRide(
                ride = RideEntity(
                    riderId = founderId,
                    vehicleId = 0L,
                    vehicleName = "ZX-25R",
                    vehicleColorIndex = 0,
                    startedAtMillis = nowMillis - TimeUnit.DAYS.toMillis(5),
                    endedAtMillis = nowMillis - TimeUnit.DAYS.toMillis(5) + TimeUnit.MINUTES.toMillis(42),
                    hasNewRoads = true,
                    backupStatus = BackupStatus.SYNCED,
                ),
                points = dagoRidePoints,
            )
            seededDagoRideId = dagoSeedRideId

            val cikoleRidePoints = listOf(
                TrackPointEntity(rideId = 0L, sequenceIndex = 0, latitude = -6.8124, longitude = 107.6180, isNewRoad = true, recordedAtMillis = nowMillis - 10_000L),
                TrackPointEntity(rideId = 0L, sequenceIndex = 1, latitude = -6.8015, longitude = 107.6320, isNewRoad = true, recordedAtMillis = nowMillis - 9_000L),
                TrackPointEntity(rideId = 0L, sequenceIndex = 2, latitude = -6.7880, longitude = 107.6480, isNewRoad = true, recordedAtMillis = nowMillis - 8_000L),
                TrackPointEntity(rideId = 0L, sequenceIndex = 3, latitude = -6.7745, longitude = 107.6602, isNewRoad = true, recordedAtMillis = nowMillis - 7_000L),
            )
            val cikoleSeedRideId = rideDao.saveCompletedRide(
                ride = RideEntity(
                    riderId = founderId,
                    vehicleId = 0L,
                    vehicleName = "CB150X",
                    vehicleColorIndex = 2,
                    startedAtMillis = nowMillis - TimeUnit.DAYS.toMillis(45),
                    endedAtMillis = nowMillis - TimeUnit.DAYS.toMillis(45) + TimeUnit.MINUTES.toMillis(55),
                    hasNewRoads = true,
                    backupStatus = BackupStatus.SYNCED,
                ),
                points = cikoleRidePoints,
            )
            seededCikoleRideId = cikoleSeedRideId

            val crew1Id = communityDao.insertCrew(
                CrewEntity(
                    name = "Dawn Patrol Bandung",
                    description = "Komunitas Sunmori pagi area Dago - Punclut - Lembang.",
                    inviteCode = "DAWN-BDG1",
                    founderRiderId = founderId,
                    createdAtMillis = nowMillis - TimeUnit.DAYS.toMillis(60),
                    syncStatus = CommunitySyncStatus.SYNCED,
                ),
            )
            communityDao.insertCrewMember(
                CrewMemberEntity(
                    crewId = crew1Id,
                    riderId = founderId,
                    displayName = "Raka Pratama",
                    vehicleName = "Kawasaki ZX-25R",
                    vehicleColorIndex = 0,
                    role = CrewRole.ADMIN,
                    joinedAtMillis = nowMillis - TimeUnit.DAYS.toMillis(60),
                    syncStatus = CommunitySyncStatus.SYNCED,
                ),
            )
            communityDao.insertCrewMember(
                CrewMemberEntity(
                    crewId = crew1Id,
                    riderId = memberId,
                    displayName = "Dimas Aditya",
                    vehicleName = "Yamaha XSR 155",
                    vehicleColorIndex = 1,
                    role = CrewRole.MEMBER,
                    joinedAtMillis = nowMillis - TimeUnit.DAYS.toMillis(40),
                    syncStatus = CommunitySyncStatus.SYNCED,
                ),
            )
            communityDao.insertFavoriteRoute(
                CrewFavoriteRouteEntity(
                    crewId = crew1Id,
                    title = "Dago - Punclut - Lembang",
                    sourceRideId = dagoSeedRideId,
                    openMapId = null,
                    distanceMeters = RouteComparator.calculateTotalDistanceMeters(dagoRidePoints),
                    addedByRiderId = founderId,
                    createdAtMillis = nowMillis - TimeUnit.DAYS.toMillis(30),
                ),
            )

            val upcomingDawnCallId = communityDao.insertDawnCall(
                DawnCallEntity(
                    crewId = crew1Id,
                    creatorRiderId = founderId,
                    title = "Sunmori Punclut Ridge",
                    sourceRideId = dagoSeedRideId,
                    openMapId = null,
                    routeTitle = "Dago - Punclut - Lembang",
                    departureAtMillis = nowMillis + TimeUnit.DAYS.toMillis(2),
                    quota = 6,
                    meetingPointName = "SPBU Dago Atas",
                    meetingLat = -6.8842,
                    meetingLon = 107.6134,
                    recurrenceRule = RecurrenceRule.WEEKLY,
                    syncStatus = CommunitySyncStatus.SYNCED,
                    createdAtMillis = nowMillis - TimeUnit.DAYS.toMillis(1),
                ),
            )
            communityDao.upsertRsvp(
                DawnCallRsvpEntity(
                    dawnCallId = upcomingDawnCallId,
                    riderId = founderId,
                    riderName = "Raka Pratama",
                    vehicleId = 9001L,
                    vehicleName = "Kawasaki ZX-25R",
                    vehicleColorIndex = 0,
                    status = RsvpStatus.GOING,
                    rsvpAtMillis = nowMillis - TimeUnit.HOURS.toMillis(12),
                    syncStatus = CommunitySyncStatus.SYNCED,
                ),
            )
            communityDao.upsertRsvp(
                DawnCallRsvpEntity(
                    dawnCallId = upcomingDawnCallId,
                    riderId = memberId,
                    riderName = "Dimas Aditya",
                    vehicleId = 9002L,
                    vehicleName = "Yamaha XSR 155",
                    vehicleColorIndex = 1,
                    status = RsvpStatus.GOING,
                    rsvpAtMillis = nowMillis - TimeUnit.HOURS.toMillis(8),
                    syncStatus = CommunitySyncStatus.SYNCED,
                ),
            )

            communityDao.insertReview(
                RouteReviewEntity(
                    dawnCallId = upcomingDawnCallId,
                    sourceRideId = dagoSeedRideId,
                    openMapId = null,
                    routeTitle = "Dago - Punclut - Lembang",
                    reviewerRiderId = founderId,
                    reviewerName = "Raka Pratama",
                    recordedRideId = dagoSeedRideId,
                    matchPercent = 96.0,
                    isVerifiedFinisher = true,
                    rating = 5,
                    comment = "Aspal mulus di jam 05:30, kabut tipis di Punclut.",
                    roadCondition = RoadConditionTag.SCENIC,
                    createdAtMillis = nowMillis - TimeUnit.DAYS.toMillis(4),
                    syncStatus = CommunitySyncStatus.SYNCED,
                ),
            )

            val crew2Id = communityDao.insertCrew(
                CrewEntity(
                    name = "Lembang Morning Crew",
                    description = "Jelajah jalur pinus Cikole dan Subang pagi hari.",
                    inviteCode = "LMBG-2026",
                    founderRiderId = memberId,
                    createdAtMillis = nowMillis - TimeUnit.DAYS.toMillis(50),
                    syncStatus = CommunitySyncStatus.SYNCED,
                ),
            )
            communityDao.insertCrewMember(
                CrewMemberEntity(
                    crewId = crew2Id,
                    riderId = memberId,
                    displayName = "Dimas Aditya",
                    vehicleName = "Honda CB150X",
                    vehicleColorIndex = 2,
                    role = CrewRole.ADMIN,
                    joinedAtMillis = nowMillis - TimeUnit.DAYS.toMillis(50),
                    syncStatus = CommunitySyncStatus.SYNCED,
                ),
            )
            communityDao.insertFavoriteRoute(
                CrewFavoriteRouteEntity(
                    crewId = crew2Id,
                    title = "Lembang - Cikole Pine Ridge",
                    sourceRideId = cikoleSeedRideId,
                    openMapId = null,
                    distanceMeters = RouteComparator.calculateTotalDistanceMeters(cikoleRidePoints),
                    addedByRiderId = memberId,
                    createdAtMillis = nowMillis - TimeUnit.DAYS.toMillis(45),
                ),
            )
            // Archived Dawn Call (> 30 days ago) for testing FREE vs PRO archive access
            communityDao.insertDawnCall(
                DawnCallEntity(
                    crewId = crew1Id,
                    creatorRiderId = founderId,
                    title = "Arsip Sunmori Cikole",
                    sourceRideId = cikoleSeedRideId,
                    openMapId = null,
                    routeTitle = "Lembang - Cikole Pine Ridge",
                    departureAtMillis = nowMillis - TimeUnit.DAYS.toMillis(45),
                    quota = 8,
                    meetingPointName = "Alun-Alun Lembang",
                    meetingLat = -6.8124,
                    meetingLon = 107.6180,
                    recurrenceRule = RecurrenceRule.NONE,
                    syncStatus = CommunitySyncStatus.SYNCED,
                    createdAtMillis = nowMillis - TimeUnit.DAYS.toMillis(50),
                ),
            )
            communityDao.insertDawnCall(
                DawnCallEntity(
                    crewId = crew2Id,
                    creatorRiderId = memberId,
                    title = "Cikole Sunrise Run",
                    sourceRideId = cikoleSeedRideId,
                    openMapId = null,
                    routeTitle = "Lembang - Cikole Pine Ridge",
                    departureAtMillis = nowMillis + TimeUnit.DAYS.toMillis(5),
                    quota = 10,
                    meetingPointName = "Gerbang Orchid Forest",
                    meetingLat = -6.7805,
                    meetingLon = 107.6375,
                    recurrenceRule = RecurrenceRule.BIWEEKLY,
                    syncStatus = CommunitySyncStatus.SYNCED,
                    createdAtMillis = nowMillis - TimeUnit.DAYS.toMillis(1),
                ),
            )
        }

        if (openMapDao.getOpenMapCount() == 0) {
            val dagoRideId = seededDagoRideId
                ?: rideDao.getAllRidesSnapshot(founderId).firstOrNull()?.id
            if (dagoRideId != null) {
                val points = seededDagoPoints
                    ?: rideDao.getRideWithPoints(dagoRideId)?.points.orEmpty()
                val dagoDist = RouteComparator.calculateTotalDistanceMeters(points)
                val openMapId = openMapDao.publishOpenMap(
                    openMap = OpenMapEntity(
                        title = "Dago - Punclut - Lembang",
                        openerRiderId = founderId,
                        openerName = "Raka Pratama",
                        sourceRideId = dagoRideId,
                        openerPriceAmount = 25_000L,
                        appTaxAmount = 0L,
                        createdAtMillis = nowMillis - TimeUnit.DAYS.toMillis(14),
                    ),
                    hints = listOf(
                        RouteHintEntity(
                            openMapId = 0L,
                            latitude = -6.8720,
                            longitude = 107.6185,
                            hintText = "Belok kiri setelah SPBU Dago arah Punclut",
                            orderIndex = 0,
                        ),
                        RouteHintEntity(
                            openMapId = 0L,
                            latitude = -6.8260,
                            longitude = 107.6210,
                            hintText = "Kurangi kecepatan, kabut tipis di tanjakan Lembang",
                            orderIndex = 1,
                        ),
                    ),
                )
                openMapDao.insertPurchase(
                    PurchaseEntity(
                        openMapId = openMapId,
                        buyerRiderId = RiderDefaults.LOCAL_RIDER_ID,
                        openerPricePaid = 25_000L,
                        appTaxPaid = 0L,
                        totalPaid = 25_000L,
                        purchasedAtMillis = nowMillis - TimeUnit.DAYS.toMillis(3),
                    ),
                )
                val secondRideFk = seededCikoleRideId ?: dagoRideId
                val rakaDuration = TimeUnit.MINUTES.toMillis(19)
                val dimasDuration = TimeUnit.MINUTES.toMillis(21) + TimeUnit.SECONDS.toMillis(15)
                val localDuration = TimeUnit.MINUTES.toMillis(22) + TimeUnit.SECONDS.toMillis(40)
                openMapDao.insertRouteAttempt(
                    RouteAttemptEntity(
                        openMapId = openMapId,
                        rideId = dagoRideId,
                        riderId = founderId,
                        riderName = "Raka Pratama",
                        vehicleName = "Yamaha XSR 155",
                        vehicleColorIndex = 1,
                        durationMillis = rakaDuration,
                        distanceMeters = dagoDist,
                        avgSpeedKmh = RouteComparator.computeAvgSpeedKmh(dagoDist, rakaDuration),
                        matchPercent = 100.0,
                        isVerifiedFinisher = true,
                        recordedAtMillis = nowMillis - TimeUnit.DAYS.toMillis(14),
                    ),
                )
                openMapDao.insertRouteAttempt(
                    RouteAttemptEntity(
                        openMapId = openMapId,
                        rideId = secondRideFk,
                        riderId = memberId,
                        riderName = "Dimas Aditya",
                        vehicleName = "Honda CB150X",
                        vehicleColorIndex = 2,
                        durationMillis = dimasDuration,
                        distanceMeters = dagoDist,
                        avgSpeedKmh = RouteComparator.computeAvgSpeedKmh(dagoDist, dimasDuration),
                        matchPercent = 94.0,
                        isVerifiedFinisher = true,
                        recordedAtMillis = nowMillis - TimeUnit.DAYS.toMillis(10),
                    ),
                )
                openMapDao.insertRouteAttempt(
                    RouteAttemptEntity(
                        openMapId = openMapId,
                        rideId = secondRideFk,
                        riderId = RiderDefaults.LOCAL_RIDER_ID,
                        riderName = RiderDefaults.DEFAULT_RIDER_NAME,
                        vehicleName = "DawnRide Bike",
                        vehicleColorIndex = 0,
                        durationMillis = localDuration,
                        distanceMeters = dagoDist,
                        avgSpeedKmh = RouteComparator.computeAvgSpeedKmh(dagoDist, localDuration),
                        matchPercent = 88.0,
                        isVerifiedFinisher = true,
                        recordedAtMillis = nowMillis - TimeUnit.DAYS.toMillis(2),
                    ),
                )
            }
        }
    }

    suspend fun joinCrewByCode(
        inviteCode: String,
        riderId: String = RiderDefaults.LOCAL_RIDER_ID,
        nowMillis: Long = System.currentTimeMillis(),
    ): JoinCrewResult {
        val normalized = inviteCode.trim().uppercase(Locale.US)
        if (normalized.isEmpty()) return JoinCrewResult.InvalidCode

        riderRepository.ensureLocalRiderExists(riderId)
        val crew = communityDao.getCrewByInviteCode(normalized) ?: return JoinCrewResult.InvalidCode

        val existingMember = communityDao.getCrewMember(crew.id, riderId)
        if (existingMember != null) {
            return JoinCrewResult.AlreadyMember(crew.id)
        }

        val rider = riderRepository.getRiderOrDefault(riderId)
        val entitlement = PlanEntitlementResolver.resolve(rider, nowMillis)
        val joinedCount = communityDao.getJoinedCrewCount(riderId)
        if (!PlanEntitlementResolver.canJoinAnotherCrew(entitlement, joinedCount)) {
            return JoinCrewResult.FreeLimitReached
        }

        val activeVehicle = vehicleDao.getActiveVehicle(riderId)
            ?: vehicleDao.getVehicles(riderId).firstOrNull()

        communityDao.insertCrewMember(
            CrewMemberEntity(
                crewId = crew.id,
                riderId = riderId,
                displayName = rider.displayName,
                vehicleName = activeVehicle?.name ?: "Motor Utama",
                vehicleColorIndex = activeVehicle?.colorIndex ?: 0,
                role = CrewRole.MEMBER,
                joinedAtMillis = nowMillis,
                syncStatus = CommunitySyncStatus.PENDING,
            ),
        )
        enqueueSyncIfPossible()
        return JoinCrewResult.Success(crew.id)
    }

    suspend fun createCrew(
        name: String,
        description: String,
        riderId: String = RiderDefaults.LOCAL_RIDER_ID,
        nowMillis: Long = System.currentTimeMillis(),
    ): CreateCrewResult {
        riderRepository.ensureLocalRiderExists(riderId)
        val rider = riderRepository.getRiderOrDefault(riderId)
        val entitlement = PlanEntitlementResolver.resolve(rider, nowMillis)
        if (!entitlement.canCreateCrew) {
            return CreateCrewResult.ProRequired
        }

        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) {
            return CreateCrewResult.InvalidInput("Nama Crew wajib diisi.")
        }

        val inviteCode = generateUniqueInviteCode(trimmedName)
        val crewId = communityDao.insertCrew(
            CrewEntity(
                name = trimmedName,
                description = description.trim().ifBlank { "Komunitas berkendara DawnRide." },
                inviteCode = inviteCode,
                founderRiderId = riderId,
                createdAtMillis = nowMillis,
                syncStatus = CommunitySyncStatus.PENDING,
            ),
        )

        val activeVehicle = vehicleDao.getActiveVehicle(riderId)
            ?: vehicleDao.getVehicles(riderId).firstOrNull()

        communityDao.insertCrewMember(
            CrewMemberEntity(
                crewId = crewId,
                riderId = riderId,
                displayName = rider.displayName,
                vehicleName = activeVehicle?.name ?: "Motor Utama",
                vehicleColorIndex = activeVehicle?.colorIndex ?: 0,
                role = CrewRole.ADMIN,
                joinedAtMillis = nowMillis,
                syncStatus = CommunitySyncStatus.PENDING,
            ),
        )
        enqueueSyncIfPossible()
        return CreateCrewResult.Success(crewId, inviteCode)
    }

    suspend fun regenerateInviteCode(
        crewId: Long,
        riderId: String = RiderDefaults.LOCAL_RIDER_ID,
        nowMillis: Long = System.currentTimeMillis(),
    ): RegenerateCodeResult {
        val rider = riderRepository.getRiderOrDefault(riderId)
        val entitlement = PlanEntitlementResolver.resolve(rider, nowMillis)
        if (!entitlement.canCreateCrew) {
            return RegenerateCodeResult.ProRequired
        }
        val member = communityDao.getCrewMember(crewId, riderId)
        val crew = communityDao.getCrew(crewId)
        if (crew == null || member?.role != CrewRole.ADMIN) {
            return RegenerateCodeResult.Unauthorized
        }
        val newCode = generateUniqueInviteCode(crew.name)
        communityDao.updateInviteCode(crewId, newCode, CommunitySyncStatus.PENDING)
        enqueueSyncIfPossible()
        return RegenerateCodeResult.Success(newCode)
    }

    suspend fun removeMember(
        crewId: Long,
        targetRiderId: String,
        actingRiderId: String = RiderDefaults.LOCAL_RIDER_ID,
        nowMillis: Long = System.currentTimeMillis(),
    ): Boolean {
        val rider = riderRepository.getRiderOrDefault(actingRiderId)
        val entitlement = PlanEntitlementResolver.resolve(rider, nowMillis)
        if (!entitlement.canCreateCrew) return false
        val actingMember = communityDao.getCrewMember(crewId, actingRiderId) ?: return false
        if (actingMember.role != CrewRole.ADMIN || targetRiderId == actingRiderId) return false
        communityDao.removeCrewMember(crewId, targetRiderId)
        enqueueSyncIfPossible()
        return true
    }

    suspend fun addFavoriteRoute(
        crewId: Long,
        title: String,
        sourceRideId: Long?,
        openMapId: Long?,
        riderId: String = RiderDefaults.LOCAL_RIDER_ID,
        nowMillis: Long = System.currentTimeMillis(),
    ): Boolean {
        val trimmedTitle = title.trim()
        if (trimmedTitle.isEmpty()) return false
        val resolvedRideId = sourceRideId ?: openMapId?.let { openMapDao.getOpenMap(it)?.sourceRideId }
        val points = resolvedRideId?.let { rideDao.getRideWithPoints(it)?.points }.orEmpty()
        val distanceMeters = RouteComparator.calculateTotalDistanceMeters(points)
        communityDao.insertFavoriteRoute(
            CrewFavoriteRouteEntity(
                crewId = crewId,
                title = trimmedTitle,
                sourceRideId = resolvedRideId,
                openMapId = openMapId,
                distanceMeters = distanceMeters,
                addedByRiderId = riderId,
                createdAtMillis = nowMillis,
            ),
        )
        return true
    }

    suspend fun createDawnCall(
        crewId: Long,
        title: String,
        sourceRideId: Long?,
        openMapId: Long?,
        routeTitle: String,
        departureAtMillis: Long,
        quota: Int,
        meetingPointName: String,
        meetingLat: Double,
        meetingLon: Double,
        recurrenceRule: RecurrenceRule = RecurrenceRule.NONE,
        riderId: String = RiderDefaults.LOCAL_RIDER_ID,
        nowMillis: Long = System.currentTimeMillis(),
    ): CreateDawnCallResult {
        val trimmedTitle = title.trim()
        val trimmedMeeting = meetingPointName.trim()
        if (trimmedTitle.isEmpty()) {
            return CreateDawnCallResult.InvalidInput("Judul Dawn Call wajib diisi.")
        }
        if (trimmedMeeting.isEmpty()) {
            return CreateDawnCallResult.InvalidInput("Nama titik kumpul wajib diisi.")
        }
        if (quota < 1) {
            return CreateDawnCallResult.InvalidInput("Kuota peserta minimal 1.")
        }
        if (sourceRideId == null && openMapId == null) {
            return CreateDawnCallResult.InvalidInput("Pilih rute acuan dari Riwayat atau Open Maps.")
        }

        riderRepository.ensureLocalRiderExists(riderId)
        val rider = riderRepository.getRiderOrDefault(riderId)
        val entitlement = PlanEntitlementResolver.resolve(rider, nowMillis)
        if (recurrenceRule != RecurrenceRule.NONE && !entitlement.canCreateRecurringDawnCall) {
            return CreateDawnCallResult.ProRequiredForRecurring
        }

        val resolvedRideId = sourceRideId ?: openMapId?.let { openMapDao.getOpenMap(it)?.sourceRideId }
        val dawnCallId = communityDao.insertDawnCall(
            DawnCallEntity(
                crewId = crewId,
                creatorRiderId = riderId,
                title = trimmedTitle,
                sourceRideId = resolvedRideId,
                openMapId = openMapId,
                routeTitle = routeTitle.trim().ifBlank { trimmedTitle },
                departureAtMillis = departureAtMillis,
                quota = quota,
                meetingPointName = trimmedMeeting,
                meetingLat = meetingLat,
                meetingLon = meetingLon,
                recurrenceRule = recurrenceRule,
                syncStatus = CommunitySyncStatus.PENDING,
                createdAtMillis = nowMillis,
            ),
        )
        enqueueSyncIfPossible()
        return CreateDawnCallResult.Success(dawnCallId)
    }

    suspend fun submitRsvp(
        dawnCallId: Long,
        vehicleId: Long?,
        status: RsvpStatus,
        riderId: String = RiderDefaults.LOCAL_RIDER_ID,
        nowMillis: Long = System.currentTimeMillis(),
    ): RsvpResult {
        val dawnCall = communityDao.getDawnCall(dawnCallId) ?: return RsvpResult.DawnCallNotFound
        riderRepository.ensureLocalRiderExists(riderId)
        val rider = riderRepository.getRiderOrDefault(riderId)
        val existingRsvp = communityDao.getRsvp(dawnCallId, riderId)

        if (status == RsvpStatus.GOING) {
            val vehicles = vehicleDao.getVehicles(riderId)
            val chosenVehicle = vehicles.firstOrNull { it.id == vehicleId }
                ?: vehicles.firstOrNull { it.isActive }
                ?: vehicles.firstOrNull()
                ?: return RsvpResult.VehicleRequired

            val alreadyGoing = existingRsvp?.status == RsvpStatus.GOING
            val currentGoingCount = communityDao.countGoingRsvps(dawnCallId)
            if (!alreadyGoing && currentGoingCount >= dawnCall.quota) {
                return RsvpResult.QuotaFull(dawnCall.quota)
            }

            communityDao.upsertRsvp(
                DawnCallRsvpEntity(
                    id = existingRsvp?.id ?: 0L,
                    dawnCallId = dawnCallId,
                    riderId = riderId,
                    riderName = rider.displayName,
                    vehicleId = chosenVehicle.id,
                    vehicleName = chosenVehicle.name,
                    vehicleColorIndex = chosenVehicle.colorIndex,
                    status = RsvpStatus.GOING,
                    rsvpAtMillis = nowMillis,
                    syncStatus = CommunitySyncStatus.PENDING,
                ),
            )
        } else {
            val fallbackVehicleId = existingRsvp?.vehicleId ?: vehicleId ?: 0L
            val fallbackVehicleName = existingRsvp?.vehicleName ?: "-"
            val fallbackColorIndex = existingRsvp?.vehicleColorIndex ?: 0
            communityDao.upsertRsvp(
                DawnCallRsvpEntity(
                    id = existingRsvp?.id ?: 0L,
                    dawnCallId = dawnCallId,
                    riderId = riderId,
                    riderName = rider.displayName,
                    vehicleId = fallbackVehicleId,
                    vehicleName = fallbackVehicleName,
                    vehicleColorIndex = fallbackColorIndex,
                    status = RsvpStatus.CANCELLED,
                    rsvpAtMillis = nowMillis,
                    syncStatus = CommunitySyncStatus.PENDING,
                ),
            )
        }

        enqueueSyncIfPossible()
        return RsvpResult.Success
    }

    suspend fun getReferenceRideWithPoints(dawnCall: DawnCallEntity): RideWithPoints? {
        val resolvedRideId = dawnCall.sourceRideId
            ?: dawnCall.openMapId?.let { openMapDao.getOpenMap(it)?.sourceRideId }
            ?: return null
        return rideDao.getRideWithPoints(resolvedRideId)
    }

    suspend fun evaluateRideMatchForDawnCall(
        dawnCallId: Long,
        recordedRideId: Long,
    ): RouteVerificationResult {
        val dawnCall = communityDao.getDawnCall(dawnCallId)
            ?: return RouteVerificationResult(0.0, 0, 0, false)
        val referencePoints = getReferenceRideWithPoints(dawnCall)?.points.orEmpty()
        val recordedPoints = rideDao.getRideWithPoints(recordedRideId)?.points.orEmpty()
        return RouteComparator.verifyTrackAgainstReference(
            referencePoints = referencePoints,
            recordedPoints = recordedPoints,
        )
    }

    suspend fun submitVerifiedReview(
        dawnCallId: Long,
        recordedRideId: Long,
        rating: Int,
        comment: String,
        roadCondition: RoadConditionTag,
        riderId: String = RiderDefaults.LOCAL_RIDER_ID,
        nowMillis: Long = System.currentTimeMillis(),
    ): SubmitReviewResult {
        if (rating !in 1..5) {
            return SubmitReviewResult.InvalidInput("Rating harus di antara 1 sampai 5 bintang.")
        }
        val trimmedComment = comment.trim()
        if (trimmedComment.isEmpty()) {
            return SubmitReviewResult.InvalidInput("Komentar kondisi rute wajib diisi.")
        }

        val dawnCall = communityDao.getDawnCall(dawnCallId)
            ?: return SubmitReviewResult.InvalidInput("Jadwal Dawn Call tidak ditemukan.")

        val verification = evaluateRideMatchForDawnCall(dawnCallId, recordedRideId)
        if (!verification.isVerifiedFinisher) {
            return SubmitReviewResult.NotVerified(verification.matchPercent)
        }

        riderRepository.ensureLocalRiderExists(riderId)
        val rider = riderRepository.getRiderOrDefault(riderId)
        val reviewId = communityDao.insertReview(
            RouteReviewEntity(
                dawnCallId = dawnCall.id,
                sourceRideId = dawnCall.sourceRideId,
                openMapId = dawnCall.openMapId,
                routeTitle = dawnCall.routeTitle,
                reviewerRiderId = riderId,
                reviewerName = rider.displayName,
                recordedRideId = recordedRideId,
                matchPercent = verification.matchPercent,
                isVerifiedFinisher = true,
                rating = rating,
                comment = trimmedComment,
                roadCondition = roadCondition,
                createdAtMillis = nowMillis,
                syncStatus = CommunitySyncStatus.PENDING,
            ),
        )
        enqueueSyncIfPossible()
        return SubmitReviewResult.Success(reviewId, verification.matchPercent)
    }

    suspend fun syncPendingChanges() {
        communityDao.markAllPendingSynced()
    }

    private suspend fun generateUniqueInviteCode(crewName: String): String {
        val prefix = crewName
            .uppercase(Locale.US)
            .filter { it.isLetterOrDigit() }
            .take(4)
            .ifBlank { "CREW" }
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        repeat(10) {
            val suffix = (1..4).map { chars[Random.nextInt(chars.length)] }.joinToString("")
            val candidate = "$prefix-$suffix"
            if (communityDao.getCrewByInviteCode(candidate) == null) {
                return candidate
            }
        }
        return "$prefix-${System.currentTimeMillis() % 10000}"
    }

    private fun enqueueSyncIfPossible() {
        val ctx = appContext ?: return
        CommunitySyncWorker.enqueue(ctx)
    }
}
