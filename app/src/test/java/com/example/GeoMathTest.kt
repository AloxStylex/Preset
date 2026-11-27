package com.example

import com.example.data.local.TrackPointEntity
import com.example.domain.GeoMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoMathTest {

    @Test
    fun haversineMeters_calculatesAccurateShortDistance() {
        // ~111.19 meters per 0.001 degree of latitude
        val dist = GeoMath.haversineMeters(40.000, -3.000, 40.001, -3.000)
        assertEquals(111.2, dist, 2.0)
    }

    @Test
    fun bearingDegrees_northEastSouthWest() {
        assertEquals(0.0, GeoMath.bearingDegrees(40.0, -3.0, 40.01, -3.0), 1.0)
        assertEquals(90.0, GeoMath.bearingDegrees(40.0, -3.0, 40.0, -2.99), 1.0)
        assertEquals(180.0, GeoMath.bearingDegrees(40.01, -3.0, 40.0, -3.0), 1.0)
        assertEquals(270.0, GeoMath.bearingDegrees(40.0, -2.99, 40.0, -3.0), 1.0)
    }

    @Test
    fun computeBacktrackGuidance_guidesBackTowardStartPoint() {
        val points = listOf(
            TrackPointEntity(id = 1, trailId = 1, latitude = 40.0000, longitude = -3.0000, sequenceIndex = 0),
            TrackPointEntity(id = 2, trailId = 1, latitude = 40.0010, longitude = -3.0000, sequenceIndex = 1),
            TrackPointEntity(id = 3, trailId = 1, latitude = 40.0020, longitude = -3.0000, sequenceIndex = 2),
        )
        // User is near point 2 walking back South toward point 1 & 0
        val guidance = GeoMath.computeBacktrackGuidance(40.0019, -3.0000, points)
        assertNotNull(guidance)
        guidance!!
        assertFalse(guidance.isOffTrack)
        assertFalse(guidance.hasArrivedAtStart)
        assertEquals(1, guidance.nextTargetPoint.sequenceIndex)
        assertEquals(180.0, guidance.bearingToNextPointDegrees, 3.0)
        assertTrue(guidance.remainingPathMeters > 180.0)
    }

    @Test
    fun computeBacktrackGuidance_detectsOffTrackAndArrival() {
        val points = listOf(
            TrackPointEntity(id = 1, trailId = 1, latitude = 40.0000, longitude = -3.0000, sequenceIndex = 0),
            TrackPointEntity(id = 2, trailId = 1, latitude = 40.0010, longitude = -3.0000, sequenceIndex = 1),
        )
        val offTrack = GeoMath.computeBacktrackGuidance(40.0010, -2.9985, points)!!
        assertTrue(offTrack.isOffTrack)
        assertTrue(offTrack.offTrackMeters > 35.0)

        val arrived = GeoMath.computeBacktrackGuidance(40.00005, -3.0000, points)!!
        assertTrue(arrived.hasArrivedAtStart)
    }

    @Test
    fun countTilesInBounds_returnsPositiveCount() {
        val count = GeoMath.countTilesInBounds(
            north = 40.43,
            south = 40.40,
            east = -3.68,
            west = -3.72,
            minZoom = 11,
            maxZoom = 14,
        )
        assertTrue(count in 5..500)
    }
}
