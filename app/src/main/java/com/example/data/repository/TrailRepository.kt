package com.example.data.repository

import com.example.data.local.TrackPointEntity
import com.example.data.local.TrailDao
import com.example.data.local.TrailEntity
import com.example.data.local.TrailWithDetails
import com.example.data.local.WaypointEntity
import com.example.domain.GeoMath
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TrailRepository(private val trailDao: TrailDao) {

    val allTrails: Flow<List<TrailWithDetails>> = trailDao.observeAllTrailsWithDetails()
    val activeTrail: Flow<TrailWithDetails?> = trailDao.observeActiveTrailWithDetails()

    fun observeTrail(trailId: Long): Flow<TrailWithDetails?> =
        trailDao.observeTrailWithDetails(trailId)

    suspend fun getTrailWithDetails(trailId: Long): TrailWithDetails? =
        trailDao.getTrailWithDetails(trailId)

    suspend fun startNewTrail(
        initialLat: Double?,
        initialLon: Double?,
        accuracyMeters: Float = 0f,
    ): Long {
        val now = System.currentTimeMillis()
        trailDao.deactivateAllActiveTrails(now)
        val labelTime = SimpleDateFormat("dd MMM · HH:mm", Locale.getDefault()).format(Date(now))
        val trail = TrailEntity(
            name = "Camino $labelTime",
            startedAt = now,
            isActive = true,
            startLat = initialLat ?: 0.0,
            startLon = initialLon ?: 0.0,
        )
        val trailId = trailDao.insertTrail(trail)
        if (initialLat != null && initialLon != null) {
            trailDao.insertTrackPoint(
                TrackPointEntity(
                    trailId = trailId,
                    latitude = initialLat,
                    longitude = initialLon,
                    accuracyMeters = accuracyMeters,
                    timestamp = now,
                    sequenceIndex = 0,
                )
            )
            trailDao.insertWaypoint(
                WaypointEntity(
                    trailId = trailId,
                    title = "Punto de inicio",
                    category = "START",
                    latitude = initialLat,
                    longitude = initialLon,
                    timestamp = now,
                )
            )
        }
        return trailId
    }

    suspend fun recordLocationSample(
        trailId: Long,
        latitude: Double,
        longitude: Double,
        altitude: Double,
        accuracyMeters: Float,
        bearing: Float,
    ) {
        val details = trailDao.getTrailWithDetails(trailId) ?: return
        if (!details.trail.isActive) return
        // Reject very noisy readings unless we don't have a starting point yet
        val existingPoints = details.points.sortedBy { it.sequenceIndex }
        if (existingPoints.isNotEmpty() && accuracyMeters > 50f) return

        val lastPoint = existingPoints.lastOrNull()
        val now = System.currentTimeMillis()
        if (lastPoint == null) {
            trailDao.insertTrackPoint(
                TrackPointEntity(
                    trailId = trailId,
                    latitude = latitude,
                    longitude = longitude,
                    altitude = altitude,
                    accuracyMeters = accuracyMeters,
                    bearing = bearing,
                    timestamp = now,
                    sequenceIndex = 0,
                )
            )
            trailDao.updateTrail(
                details.trail.copy(
                    startLat = latitude,
                    startLon = longitude,
                    durationMillis = now - details.trail.startedAt,
                )
            )
            return
        }

        val segmentDist = GeoMath.haversineMeters(
            lastPoint.latitude,
            lastPoint.longitude,
            latitude,
            longitude,
        )
        // Only record breadcrumb if user moved >= 4.5 meters to avoid GPS drift clusters
        if (segmentDist < 4.5) {
            trailDao.updateTrail(
                details.trail.copy(durationMillis = now - details.trail.startedAt)
            )
            return
        }

        val nextIdx = lastPoint.sequenceIndex + 1
        trailDao.insertTrackPoint(
            TrackPointEntity(
                trailId = trailId,
                latitude = latitude,
                longitude = longitude,
                altitude = altitude,
                accuracyMeters = accuracyMeters,
                bearing = bearing,
                timestamp = now,
                sequenceIndex = nextIdx,
            )
        )
        trailDao.updateTrail(
            details.trail.copy(
                distanceMeters = details.trail.distanceMeters + segmentDist,
                durationMillis = now - details.trail.startedAt,
            )
        )
    }

    suspend fun addWaypoint(
        trailId: Long,
        title: String,
        category: String,
        latitude: Double,
        longitude: Double,
    ) {
        trailDao.insertWaypoint(
            WaypointEntity(
                trailId = trailId,
                title = title.ifBlank { "Referencia" },
                category = category,
                latitude = latitude,
                longitude = longitude,
            )
        )
    }

    suspend fun finishTrail(trailId: Long) {
        val details = trailDao.getTrailWithDetails(trailId) ?: return
        val now = System.currentTimeMillis()
        trailDao.updateTrail(
            details.trail.copy(
                isActive = false,
                endedAt = now,
                durationMillis = now - details.trail.startedAt,
            )
        )
    }

    suspend fun renameTrail(trailId: Long, newName: String) {
        if (newName.isNotBlank()) {
            trailDao.renameTrail(trailId, newName.trim())
        }
    }

    suspend fun deleteTrail(trailId: Long) {
        trailDao.deleteTrailById(trailId)
    }
}
