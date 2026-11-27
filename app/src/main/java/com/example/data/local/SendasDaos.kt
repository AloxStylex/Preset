package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TrailDao {
    @Transaction
    @Query("SELECT * FROM trails ORDER BY startedAt DESC")
    fun observeAllTrailsWithDetails(): Flow<List<TrailWithDetails>>

    @Transaction
    @Query("SELECT * FROM trails WHERE isActive = 1 ORDER BY startedAt DESC LIMIT 1")
    fun observeActiveTrailWithDetails(): Flow<TrailWithDetails?>

    @Transaction
    @Query("SELECT * FROM trails WHERE id = :trailId")
    fun observeTrailWithDetails(trailId: Long): Flow<TrailWithDetails?>

    @Transaction
    @Query("SELECT * FROM trails WHERE id = :trailId")
    suspend fun getTrailWithDetails(trailId: Long): TrailWithDetails?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrail(trail: TrailEntity): Long

    @Update
    suspend fun updateTrail(trail: TrailEntity)

    @Query("UPDATE trails SET isActive = 0, endedAt = :endedAt WHERE isActive = 1")
    suspend fun deactivateAllActiveTrails(endedAt: Long = System.currentTimeMillis())

    @Query("UPDATE trails SET name = :name WHERE id = :trailId")
    suspend fun renameTrail(trailId: Long, name: String)

    @Query("DELETE FROM trails WHERE id = :trailId")
    suspend fun deleteTrailById(trailId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrackPoint(point: TrackPointEntity): Long

    @Query("SELECT * FROM track_points WHERE trailId = :trailId ORDER BY sequenceIndex ASC")
    suspend fun getTrackPointsForTrail(trailId: Long): List<TrackPointEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWaypoint(waypoint: WaypointEntity): Long
}

@Dao
interface OfflineRegionDao {
    @Query("SELECT * FROM offline_regions ORDER BY createdAt DESC")
    fun observeAllRegions(): Flow<List<OfflineRegionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRegion(region: OfflineRegionEntity): Long

    @Update
    suspend fun updateRegion(region: OfflineRegionEntity)

    @Query("SELECT * FROM offline_regions WHERE id = :regionId")
    suspend fun getRegionById(regionId: Long): OfflineRegionEntity?

    @Query("DELETE FROM offline_regions WHERE id = :regionId")
    suspend fun deleteRegionById(regionId: Long)
}
