package com.example

import android.app.Application
import com.example.data.local.AppPreferences
import com.example.data.local.SendasDatabase
import com.example.data.repository.OfflineRegionRepository
import com.example.data.repository.TrailRepository
import com.example.location.CompassSensor
import com.example.location.ConnectivityObserver
import com.example.location.LocationTracker
import org.osmdroid.config.Configuration
import java.io.File

class AppContainer(context: Application) {
    val database: SendasDatabase = SendasDatabase.getInstance(context)
    val preferences: AppPreferences = AppPreferences(context)
    val trailRepository: TrailRepository = TrailRepository(database.trailDao())
    val regionRepository: OfflineRegionRepository =
        OfflineRegionRepository(context, database.offlineRegionDao())
    val locationTracker: LocationTracker = LocationTracker(context)
    val compassSensor: CompassSensor = CompassSensor(context)
    val connectivityObserver: ConnectivityObserver = ConnectivityObserver(context)
}

class SendasApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        configureOsmdroid()
        container = AppContainer(this)
    }

    private fun configureOsmdroid() {
        val baseDir = File(filesDir, "osmdroid").apply { mkdirs() }
        val tileDir = File(baseDir, "tiles").apply { mkdirs() }
        Configuration.getInstance().apply {
            osmdroidBasePath = baseDir
            osmdroidTileCache = tileDir
            userAgentValue = "$packageName/1.0 SendasOfflineMap"
            tileFileSystemCacheMaxBytes = 1024L * 1024L * 1024L // 1 GB cache cap
            tileFileSystemCacheTrimBytes = 850L * 1024L * 1024L
        }
    }
}
