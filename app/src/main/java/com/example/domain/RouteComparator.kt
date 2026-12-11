package com.example.domain

import com.example.data.local.entity.TrackPointEntity
import java.util.Locale
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class GeoCoordinate(
    val latitude: Double,
    val longitude: Double,
)

data class RouteVerificationResult(
    val matchPercent: Double,
    val matchedReferencePoints: Int,
    val totalReferencePoints: Int,
    val isVerifiedFinisher: Boolean,
)

/**
 * Spatial route comparison for Unexplored Route Mapping (FR-02)
 * and GPS-Verified Route Review (>= 70% threshold).
 */
object RouteComparator {
    const val DEFAULT_SAME_ROAD_TOLERANCE_METERS = 25.0
    const val DEFAULT_VERIFICATION_TOLERANCE_METERS = 50.0
    const val VERIFIED_FINISHER_THRESHOLD_PERCENT = 70.0
    private const val EARTH_RADIUS_METERS = 6_371_000.0
    // Roughly ~55m in latitude degrees for fast bounding-box prefiltering
    private const val DEGREE_PREFILTER_MARGIN = 0.0005
    // Roughly ~110m margin for GPS route verification tolerance
    private const val VERIFICATION_DEGREE_PREFILTER_MARGIN = 0.001

    fun verifyTrackAgainstReference(
        referencePoints: List<TrackPointEntity>,
        recordedPoints: List<TrackPointEntity>,
        toleranceMeters: Double = DEFAULT_VERIFICATION_TOLERANCE_METERS,
        thresholdPercent: Double = VERIFIED_FINISHER_THRESHOLD_PERCENT,
    ): RouteVerificationResult {
        if (referencePoints.isEmpty() || recordedPoints.isEmpty()) {
            return RouteVerificationResult(
                matchPercent = 0.0,
                matchedReferencePoints = 0,
                totalReferencePoints = referencePoints.size,
                isVerifiedFinisher = false,
            )
        }

        var matchedCount = 0
        for (refPoint in referencePoints) {
            val matched = recordedPoints.any { recPoint ->
                if (abs(recPoint.latitude - refPoint.latitude) > VERIFICATION_DEGREE_PREFILTER_MARGIN) {
                    return@any false
                }
                if (abs(recPoint.longitude - refPoint.longitude) > VERIFICATION_DEGREE_PREFILTER_MARGIN) {
                    return@any false
                }
                haversineMeters(
                    lat1 = refPoint.latitude,
                    lon1 = refPoint.longitude,
                    lat2 = recPoint.latitude,
                    lon2 = recPoint.longitude,
                ) <= toleranceMeters
            }
            if (matched) {
                matchedCount++
            }
        }

        val percent = (matchedCount.toDouble() / referencePoints.size.toDouble()) * 100.0
        return RouteVerificationResult(
            matchPercent = percent,
            matchedReferencePoints = matchedCount,
            totalReferencePoints = referencePoints.size,
            isVerifiedFinisher = percent >= thresholdPercent,
        )
    }

    fun isUnexploredCoordinate(
        candidate: GeoCoordinate,
        historicalPoints: List<TrackPointEntity>,
        toleranceMeters: Double = DEFAULT_SAME_ROAD_TOLERANCE_METERS,
    ): Boolean {
        if (historicalPoints.isEmpty()) return true

        for (point in historicalPoints) {
            if (abs(point.latitude - candidate.latitude) > DEGREE_PREFILTER_MARGIN) continue
            if (abs(point.longitude - candidate.longitude) > DEGREE_PREFILTER_MARGIN) continue

            val distance = haversineMeters(
                lat1 = candidate.latitude,
                lon1 = candidate.longitude,
                lat2 = point.latitude,
                lon2 = point.longitude,
            )
            if (distance <= toleranceMeters) {
                return false
            }
        }
        return true
    }

    fun calculateTotalDistanceMeters(points: List<TrackPointEntity>): Double {
        if (points.size < 2) return 0.0
        val sorted = points.sortedBy { it.sequenceIndex }
        var totalMeters = 0.0
        for (i in 1 until sorted.size) {
            val prev = sorted[i - 1]
            val curr = sorted[i]
            totalMeters += haversineMeters(
                lat1 = prev.latitude,
                lon1 = prev.longitude,
                lat2 = curr.latitude,
                lon2 = curr.longitude,
            )
        }
        return totalMeters
    }

    fun formatDistanceKm(meters: Double): String {
        val km = (meters / 1000.0).coerceAtLeast(0.0)
        return String.format(Locale.US, "%.2f km", km)
    }

    fun computeDurationMillis(startedAtMillis: Long, endedAtMillis: Long?): Long =
        ((endedAtMillis ?: startedAtMillis) - startedAtMillis).coerceAtLeast(1_000L)

    fun computeAvgSpeedKmh(distanceMeters: Double, durationMillis: Long): Double {
        if (durationMillis <= 0L || distanceMeters <= 0.0) return 0.0
        val km = distanceMeters / 1000.0
        val hours = durationMillis.toDouble() / 3_600_000.0
        return if (hours > 0.0) km / hours else 0.0
    }

    fun formatOpenMapCode(openMapId: Long): String =
        "DR-OM-${openMapId.toString().padStart(3, '0')}"

    fun haversineMeters(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double,
    ): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)

        val a = sin(dLat / 2.0).pow(2) +
            cos(rLat1) * cos(rLat2) * sin(dLon / 2.0).pow(2)
        val c = 2.0 * asin(sqrt(a.coerceIn(0.0, 1.0)))
        return EARTH_RADIUS_METERS * c
    }
}
