package com.example

import com.example.data.local.entity.TrackPointEntity
import com.example.domain.GeoCoordinate
import com.example.domain.RouteComparator
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteComparatorTest {

    @Test
    fun coordinateFarFromHistoryIsMarkedUnexplored() {
        val history = listOf(
            TrackPointEntity(
                rideId = 1L,
                sequenceIndex = 0,
                latitude = -6.917500,
                longitude = 107.619100,
                isNewRoad = true,
                recordedAtMillis = 1000L,
            ),
        )
        // Roughly ~111m north
        val candidate = GeoCoordinate(latitude = -6.916500, longitude = 107.619100)
        assertTrue(RouteComparator.isUnexploredCoordinate(candidate, history))
    }

    @Test
    fun coordinateWithinToleranceIsMarkedExplored() {
        val history = listOf(
            TrackPointEntity(
                rideId = 1L,
                sequenceIndex = 0,
                latitude = -6.917500,
                longitude = 107.619100,
                isNewRoad = true,
                recordedAtMillis = 1000L,
            ),
        )
        // Roughly ~11m north (within 25m working tolerance)
        val candidate = GeoCoordinate(latitude = -6.917400, longitude = 107.619100)
        assertFalse(RouteComparator.isUnexploredCoordinate(candidate, history))
    }
}
