package com.example.domain

import com.example.data.local.TrackPointEntity
import java.util.Locale
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

data class BacktrackGuidance(
    val nearestPointIndex: Int,
    val offTrackMeters: Double,
    val isOffTrack: Boolean,
    val nextTargetPoint: TrackPointEntity,
    val startPoint: TrackPointEntity,
    val distanceToNextPointMeters: Double,
    val bearingToNextPointDegrees: Double,
    val distanceToStartDirectMeters: Double,
    val bearingToStartDegrees: Double,
    val remainingPathMeters: Double,
    val estimatedMinutesRemaining: Int,
    val hasArrivedAtStart: Boolean,
    val remainingPoints: List<TrackPointEntity>,
    val retracedPoints: List<TrackPointEntity>,
)

data class TileCoord(val z: Int, val x: Int, val y: Int)

object GeoMath {
    private const val EARTH_RADIUS_METERS = 6_371_000.0
    const val OFF_TRACK_THRESHOLD_METERS = 35.0
    const val ARRIVAL_THRESHOLD_METERS = 20.0
    private const val NODE_ADVANCE_THRESHOLD_METERS = 18.0

    fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)

        val a = sin(dLat / 2).pow(2) + cos(rLat1) * cos(rLat2) * sin(dLon / 2).pow(2)
        val c = 2 * asin(sqrt(a.coerceIn(0.0, 1.0)))
        return EARTH_RADIUS_METERS * c
    }

    fun bearingDegrees(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val dLambda = Math.toRadians(lon2 - lon1)

        val y = sin(dLambda) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLambda)
        val theta = atan2(y, x)
        return (Math.toDegrees(theta) + 360.0) % 360.0
    }

    fun cardinalDirectionEs(bearingDegrees: Double): String {
        val normalized = ((bearingDegrees % 360.0) + 360.0) % 360.0
        val dirs = listOf("Norte", "Noreste", "Este", "Sureste", "Sur", "Suroeste", "Oeste", "Noroeste")
        val index = (((normalized + 22.5) / 45.0).toInt()) % 8
        return dirs[index]
    }

    fun computeBacktrackGuidance(
        currentLat: Double,
        currentLon: Double,
        orderedPoints: List<TrackPointEntity>,
    ): BacktrackGuidance? {
        if (orderedPoints.isEmpty()) return null
        val startPoint = orderedPoints.first()

        // Find closest breadcrumb point to current user position
        var nearestIdx = 0
        var minDist = Double.MAX_VALUE
        for (i in orderedPoints.indices) {
            val pt = orderedPoints[i]
            val d = haversineMeters(currentLat, currentLon, pt.latitude, pt.longitude)
            if (d < minDist) {
                minDist = d
                nearestIdx = i
            }
        }

        // Determine target node going backward from nearestIdx toward index 0
        var targetIdx = (nearestIdx - 1).coerceAtLeast(0)
        if (targetIdx > 0) {
            val distToTarget = haversineMeters(
                currentLat,
                currentLon,
                orderedPoints[targetIdx].latitude,
                orderedPoints[targetIdx].longitude,
            )
            if (distToTarget < NODE_ADVANCE_THRESHOLD_METERS) {
                targetIdx = (targetIdx - 1).coerceAtLeast(0)
            }
        }

        val targetPoint = orderedPoints[targetIdx]

        // Remaining polyline distance along path from nearestIdx back to 0
        var remainingAlongPath = minDist
        for (i in nearestIdx downTo 1) {
            val a = orderedPoints[i]
            val b = orderedPoints[i - 1]
            remainingAlongPath += haversineMeters(a.latitude, a.longitude, b.latitude, b.longitude)
        }

        val distToNext = haversineMeters(currentLat, currentLon, targetPoint.latitude, targetPoint.longitude)
        val bearingToNext = bearingDegrees(currentLat, currentLon, targetPoint.latitude, targetPoint.longitude)

        val distToStartDirect = haversineMeters(currentLat, currentLon, startPoint.latitude, startPoint.longitude)
        val bearingToStart = bearingDegrees(currentLat, currentLon, startPoint.latitude, startPoint.longitude)

        // Walking speed ~4.5 km/h = 75 m/min
        val estMinutes = ((remainingAlongPath / 75.0).toInt()).coerceAtLeast(if (remainingAlongPath > 30) 1 else 0)

        val remainingPoints = orderedPoints.subList(0, nearestIdx + 1).reversed()
        val retracedPoints = if (nearestIdx < orderedPoints.lastIndex) {
            orderedPoints.subList(nearestIdx, orderedPoints.size)
        } else {
            emptyList()
        }

        return BacktrackGuidance(
            nearestPointIndex = nearestIdx,
            offTrackMeters = minDist,
            isOffTrack = minDist > OFF_TRACK_THRESHOLD_METERS,
            nextTargetPoint = targetPoint,
            startPoint = startPoint,
            distanceToNextPointMeters = distToNext,
            bearingToNextPointDegrees = bearingToNext,
            distanceToStartDirectMeters = distToStartDirect,
            bearingToStartDegrees = bearingToStart,
            remainingPathMeters = remainingAlongPath,
            estimatedMinutesRemaining = estMinutes,
            hasArrivedAtStart = distToStartDirect <= ARRIVAL_THRESHOLD_METERS && orderedPoints.size >= 2,
            remainingPoints = remainingPoints,
            retracedPoints = retracedPoints,
        )
    }

    fun latLonToTileXY(lat: Double, lon: Double, zoom: Int): Pair<Int, Int> {
        val clampedLat = lat.coerceIn(-85.0511, 85.0511)
        val n = 1 shl zoom
        val x = floor((lon + 180.0) / 360.0 * n).toInt().coerceIn(0, n - 1)
        val latRad = Math.toRadians(clampedLat)
        val y = floor((1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n).toInt()
            .coerceIn(0, n - 1)
        return x to y
    }

    fun countTilesInBounds(
        north: Double,
        south: Double,
        east: Double,
        west: Double,
        minZoom: Int,
        maxZoom: Int,
    ): Int {
        var total = 0
        for (z in minZoom..maxZoom) {
            val (xMin, yMin) = latLonToTileXY(north, west, z)
            val (xMax, yMax) = latLonToTileXY(south, east, z)
            val cols = (xMax - xMin + 1).coerceAtLeast(1)
            val rows = (yMax - yMin + 1).coerceAtLeast(1)
            total += cols * rows
        }
        return total
    }

    fun enumerateTilesInBounds(
        north: Double,
        south: Double,
        east: Double,
        west: Double,
        minZoom: Int,
        maxZoom: Int,
        maxLimit: Int = 2500,
    ): List<TileCoord> {
        val result = ArrayList<TileCoord>()
        for (z in minZoom..maxZoom) {
            val (xMin, yMin) = latLonToTileXY(north, west, z)
            val (xMax, yMax) = latLonToTileXY(south, east, z)
            for (x in xMin..xMax) {
                for (y in yMin..yMax) {
                    result.add(TileCoord(z, x, y))
                    if (result.size >= maxLimit) return result
                }
            }
        }
        return result
    }

    fun formatDistance(meters: Double): String {
        return if (meters < 1000.0) {
            "${meters.toInt()} m"
        } else {
            String.format(Locale.getDefault(), "%.2f km", meters / 1000.0)
        }
    }

    fun formatDuration(millis: Long): String {
        val totalSeconds = (millis / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            String.format(Locale.getDefault(), "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.getDefault(), "%.0f KB", kb)
        val mb = kb / 1024.0
        return String.format(Locale.getDefault(), "%.1f MB", mb)
    }
}
