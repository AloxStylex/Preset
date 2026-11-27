package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        TrailEntity::class,
        TrackPointEntity::class,
        WaypointEntity::class,
        OfflineRegionEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class SendasDatabase : RoomDatabase() {
    abstract fun trailDao(): TrailDao
    abstract fun offlineRegionDao(): OfflineRegionDao

    companion object {
        @Volatile
        private var instance: SendasDatabase? = null

        fun getInstance(context: Context): SendasDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SendasDatabase::class.java,
                    "sendas_offline.db",
                ).build().also { instance = it }
            }
        }
    }
}
