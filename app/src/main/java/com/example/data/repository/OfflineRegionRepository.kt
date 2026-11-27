package com.example.data.repository

import android.content.Context
import com.example.data.local.MapLayerId
import com.example.data.local.OfflineRegionDao
import com.example.data.local.OfflineRegionEntity
import com.example.data.local.RegionStatus
import com.example.domain.GeoMath
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.modules.SqlTileWriter
import org.osmdroid.tileprovider.tilesource.ITileSource
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.MapTileIndex
import java.io.ByteArrayInputStream
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

data class RegionDownloadProgress(
    val regionId: Long,
    val regionName: String,
    val downloadedTiles: Int,
    val totalTiles: Int,
    val downloadedBytes: Long,
)

data class PlaceSearchResult(
    val displayName: String,
    val shortName: String,
    val lat: Double,
    val lon: Double,
    val north: Double,
    val south: Double,
    val east: Double,
    val west: Double,
)

object SendasTileSources {
    val openTopoMap: OnlineTileSourceBase = object : OnlineTileSourceBase(
        "OpenTopoMap",
        0,
        17,
        256,
        ".png",
        arrayOf(
            "https://a.tile.opentopomap.org/",
            "https://b.tile.opentopomap.org/",
            "https://c.tile.opentopomap.org/",
        ),
    ) {
        override fun getTileURLString(pMapTileIndex: Long): String {
            val z = MapTileIndex.getZoom(pMapTileIndex)
            val x = MapTileIndex.getX(pMapTileIndex)
            val y = MapTileIndex.getY(pMapTileIndex)
            return "$baseUrl$z/$x/$y$mImageFilenameEnding"
        }
    }

    fun resolve(tileSourceId: String): ITileSource {
        return when (tileSourceId) {
            MapLayerId.OPENTOPO -> openTopoMap
            else -> TileSourceFactory.MAPNIK
        }
    }
}

class OfflineRegionRepository(
    private val context: Context,
    private val regionDao: OfflineRegionDao,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    val allRegions: Flow<List<OfflineRegionEntity>> = regionDao.observeAllRegions()

    private val _activeDownload = MutableStateFlow<RegionDownloadProgress?>(null)
    val activeDownload: StateFlow<RegionDownloadProgress?> = _activeDownload.asStateFlow()

    private val _cacheSizeBytes = MutableStateFlow(computeTileCacheSizeBytes())
    val cacheSizeBytes: StateFlow<Long> = _cacheSizeBytes.asStateFlow()

    private var downloadJob: Job? = null

    fun refreshCacheSize() {
        _cacheSizeBytes.value = computeTileCacheSizeBytes()
    }

    fun computeTileCacheSizeBytes(): Long {
        val tileDir: File? = Configuration.getInstance().osmdroidTileCache
        if (tileDir == null || !tileDir.exists()) return 0L
        return tileDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    fun startRegionDownload(
        name: String,
        north: Double,
        south: Double,
        east: Double,
        west: Double,
        minZoom: Int,
        maxZoom: Int,
        tileSourceId: String,
    ) {
        downloadJob?.cancel()
        downloadJob = scope.launch {
            val tiles = GeoMath.enumerateTilesInBounds(
                north = north,
                south = south,
                east = east,
                west = west,
                minZoom = minZoom,
                maxZoom = maxZoom,
                maxLimit = 2200,
            )
            if (tiles.isEmpty()) return@launch

            val initialRegion = OfflineRegionEntity(
                name = name.trim().ifEmpty { "Zona offline" },
                north = north,
                south = south,
                east = east,
                west = west,
                minZoom = minZoom,
                maxZoom = maxZoom,
                tileSourceId = tileSourceId,
                totalTiles = tiles.size,
                downloadedTiles = 0,
                sizeBytes = 0L,
                status = RegionStatus.DOWNLOADING,
            )
            val regionId = regionDao.insertRegion(initialRegion)

            val tileSource = SendasTileSources.resolve(tileSourceId) as OnlineTileSourceBase
            val tileWriter = SqlTileWriter()
            val completedCount = AtomicInteger(0)
            val failedCount = AtomicInteger(0)
            val totalBytes = AtomicLong(0L)
            val semaphore = Semaphore(4)
            val expiration = System.currentTimeMillis() + 365L * 24L * 60L * 60L * 1000L

            _activeDownload.value = RegionDownloadProgress(
                regionId = regionId,
                regionName = initialRegion.name,
                downloadedTiles = 0,
                totalTiles = tiles.size,
                downloadedBytes = 0L,
            )

            try {
                coroutineScope {
                    tiles.map { coord ->
                        async {
                            if (!isActive) return@async
                            semaphore.withPermit {
                                if (!isActive) return@withPermit
                                val index = MapTileIndex.getTileIndex(coord.z, coord.x, coord.y)
                                val alreadyExists = runCatching {
                                    tileWriter.exists(tileSource, index)
                                }.getOrDefault(false)

                                if (alreadyExists) {
                                    val done = completedCount.incrementAndGet()
                                    if (done % 10 == 0 || done == tiles.size) {
                                        _activeDownload.value = RegionDownloadProgress(
                                            regionId = regionId,
                                            regionName = initialRegion.name,
                                            downloadedTiles = done,
                                            totalTiles = tiles.size,
                                            downloadedBytes = totalBytes.get(),
                                        )
                                    }
                                    return@withPermit
                                }

                                val url = tileSource.getTileURLString(index)
                                val request = Request.Builder()
                                    .url(url)
                                    .header("User-Agent", "${context.packageName}/1.0 SendasOfflineMap")
                                    .build()

                                val bytes: ByteArray? = runCatching {
                                    httpClient.newCall(request).execute().use { resp ->
                                        if (resp.isSuccessful) resp.body?.bytes() else null
                                    }
                                }.getOrNull()

                                if (bytes != null && bytes.isNotEmpty()) {
                                    runCatching {
                                        tileWriter.saveFile(
                                            tileSource,
                                            index,
                                            ByteArrayInputStream(bytes),
                                            expiration,
                                        )
                                    }
                                    totalBytes.addAndGet(bytes.size.toLong())
                                    val done = completedCount.incrementAndGet()
                                    if (done % 6 == 0 || done == tiles.size) {
                                        _activeDownload.value = RegionDownloadProgress(
                                            regionId = regionId,
                                            regionName = initialRegion.name,
                                            downloadedTiles = done,
                                            totalTiles = tiles.size,
                                            downloadedBytes = totalBytes.get(),
                                        )
                                        regionDao.updateRegion(
                                            initialRegion.copy(
                                                id = regionId,
                                                downloadedTiles = done,
                                                sizeBytes = totalBytes.get(),
                                            )
                                        )
                                    }
                                } else {
                                    failedCount.incrementAndGet()
                                }
                            }
                        }
                    }.awaitAll()
                }

                val finalDone = completedCount.get()
                val finalStatus = when {
                    finalDone == 0 -> RegionStatus.FAILED
                    failedCount.get() > tiles.size / 4 -> RegionStatus.PARTIAL
                    else -> RegionStatus.READY
                }
                regionDao.updateRegion(
                    initialRegion.copy(
                        id = regionId,
                        downloadedTiles = finalDone,
                        sizeBytes = totalBytes.get(),
                        status = finalStatus,
                    )
                )
            } catch (_: CancellationException) {
                regionDao.updateRegion(
                    initialRegion.copy(
                        id = regionId,
                        downloadedTiles = completedCount.get(),
                        sizeBytes = totalBytes.get(),
                        status = RegionStatus.PARTIAL,
                    )
                )
            } finally {
                runCatching { tileWriter.onDetach() }
                _activeDownload.value = null
                refreshCacheSize()
            }
        }
    }

    fun cancelActiveDownload() {
        downloadJob?.cancel()
        downloadJob = null
    }

    suspend fun deleteRegion(regionId: Long) {
        if (_activeDownload.value?.regionId == regionId) {
            cancelActiveDownload()
        }
        regionDao.deleteRegionById(regionId)
        refreshCacheSize()
    }

    suspend fun clearAllTileCache() = withContext(Dispatchers.IO) {
        cancelActiveDownload()
        val tileDir = Configuration.getInstance().osmdroidTileCache
        if (tileDir != null && tileDir.exists()) {
            tileDir.deleteRecursively()
            tileDir.mkdirs()
        }
        refreshCacheSize()
    }

    suspend fun searchPlaces(query: String): List<PlaceSearchResult> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()

        // Always support direct coordinate parsing even completely offline: "40.4168, -3.7038"
        parseCoordinateQuery(trimmed)?.let { return@withContext listOf(it) }

        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        val url = "https://nominatim.openstreetmap.org/search?format=json&limit=6&q=$encoded"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "${context.packageName}/1.0 SendasOfflineMap")
            .build()

        runCatching {
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext emptyList()
                val body = response.body?.string() ?: return@withContext emptyList()
                val arr = JSONArray(body)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val lat = obj.optDouble("lat", Double.NaN)
                        val lon = obj.optDouble("lon", Double.NaN)
                        if (lat.isNaN() || lon.isNaN()) continue
                        val display = obj.optString("display_name", "")
                        val shortName = display.substringBefore(",").ifBlank { display }
                        val bbox = obj.optJSONArray("boundingbox")
                        val south = bbox?.optDouble(0, lat - 0.03) ?: (lat - 0.03)
                        val north = bbox?.optDouble(1, lat + 0.03) ?: (lat + 0.03)
                        val west = bbox?.optDouble(2, lon - 0.03) ?: (lon - 0.03)
                        val east = bbox?.optDouble(3, lon + 0.03) ?: (lon + 0.03)
                        add(
                            PlaceSearchResult(
                                displayName = display,
                                shortName = shortName,
                                lat = lat,
                                lon = lon,
                                north = north,
                                south = south,
                                east = east,
                                west = west,
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun parseCoordinateQuery(input: String): PlaceSearchResult? {
        val parts = input.split(",", " ").map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.size != 2) return null
        val lat = parts[0].toDoubleOrNull() ?: return null
        val lon = parts[1].toDoubleOrNull() ?: return null
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
        return PlaceSearchResult(
            displayName = "Coordenadas ($lat, $lon)",
            shortName = "Coordenadas",
            lat = lat,
            lon = lon,
            north = (lat + 0.025).coerceAtMost(85.0),
            south = (lat - 0.025).coerceAtLeast(-85.0),
            east = (lon + 0.025).coerceAtMost(180.0),
            west = (lon - 0.025).coerceAtLeast(-180.0),
        )
    }
}
