package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "trails")
data class TrailEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val startedAt: Long = System.currentTimeMillis(),
    val endedAt: Long? = null,
    val distanceMeters: Double = 0.0,
    val durationMillis: Long = 0L,
    val isActive: Boolean = true,
    val startLat: Double = 0.0,
    val startLon: Double = 0.0,
)

@Entity(
    tableName = "track_points",
    foreignKeys = [
        ForeignKey(
            entity = TrailEntity::class,
            parentColumns = ["id"],
            childColumns = ["trailId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("trailId")],
)
data class TrackPointEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val trailId: Long,
    val latitude: Double,
    val longitude: Double,
    val altitude: Double = 0.0,
    val accuracyMeters: Float = 0f,
    val bearing: Float = 0f,
    val timestamp: Long = System.currentTimeMillis(),
    val sequenceIndex: Int = 0,
)

@Entity(
    tableName = "waypoints",
    foreignKeys = [
        ForeignKey(
            entity = TrailEntity::class,
            parentColumns = ["id"],
            childColumns = ["trailId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("trailId")],
)
data class WaypointEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val trailId: Long,
    val title: String,
    val category: String,
    val latitude: Double,
    val longitude: Double,
    val timestamp: Long = System.currentTimeMillis(),
)

data class TrailWithDetails(
    @Embedded val trail: TrailEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "trailId",
    )
    val points: List<TrackPointEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "trailId",
    )
    val waypoints: List<WaypointEntity>,
)

object RegionStatus {
    const val DOWNLOADING = "DOWNLOADING"
    const val READY = "READY"
    const val PARTIAL = "PARTIAL"
    const val FAILED = "FAILED"
}

@Entity(tableName = "offline_regions")
data class OfflineRegionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val north: Double,
    val south: Double,
    val east: Double,
    val west: Double,
    val minZoom: Int,
    val maxZoom: Int,
    val tileSourceId: String,
    val totalTiles: Int,
    val downloadedTiles: Int,
    val sizeBytes: Long,
    val status: String,
    val createdAt: Long = System.currentTimeMillis(),
)
