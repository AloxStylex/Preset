package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.SendasApplication
import com.example.data.local.MapLayerId
import com.example.data.local.OfflineRegionEntity
import com.example.data.local.TrailWithDetails
import com.example.data.local.UserPreferences
import com.example.data.repository.PlaceSearchResult
import com.example.data.repository.RegionDownloadProgress
import com.example.domain.BacktrackGuidance
import com.example.domain.GeoMath
import com.example.location.LocationSnapshot
import com.example.location.TrailRecordingService
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

sealed interface MapCommand {
    data class CenterOn(val lat: Double, val lon: Double, val zoom: Double? = null) : MapCommand
    data class FitBounds(
        val north: Double,
        val south: Double,
        val east: Double,
        val west: Double,
    ) : MapCommand
    data object ZoomIn : MapCommand
    data object ZoomOut : MapCommand
    data object ResetNorth : MapCommand
}

data class MapViewportBounds(
    val centerLat: Double = 40.4168,
    val centerLon: Double = -3.7038,
    val zoom: Double = 14.5,
    val north: Double = 40.44,
    val south: Double = 40.39,
    val east: Double = -3.67,
    val west: Double = -3.73,
)

class SendasViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as SendasApplication
    private val container = app.container
    private val trailRepo = container.trailRepository
    private val regionRepo = container.regionRepository
    private val prefs = container.preferences
    private val locationTracker = container.locationTracker
    private val compassSensor = container.compassSensor

    val preferences: StateFlow<UserPreferences> = prefs.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val isOnline: StateFlow<Boolean> = container.connectivityObserver.isOnline
    val currentLocation: StateFlow<LocationSnapshot?> = locationTracker.currentLocation
    val azimuthDegrees: StateFlow<Float> = compassSensor.azimuthDegrees
    val hasCompass: StateFlow<Boolean> = compassSensor.isAvailable

    val allTrails: StateFlow<List<TrailWithDetails>> = trailRepo.allTrails
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeTrail: StateFlow<TrailWithDetails?> = trailRepo.activeTrail
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val allRegions: StateFlow<List<OfflineRegionEntity>> = regionRepo.allRegions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeDownload: StateFlow<RegionDownloadProgress?> = regionRepo.activeDownload
    val cacheSizeBytes: StateFlow<Long> = regionRepo.cacheSizeBytes

    private val _returnTrailId = MutableStateFlow<Long?>(null)
    val returnTrailId: StateFlow<Long?> = _returnTrailId.asStateFlow()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val returnTrailDetails: StateFlow<TrailWithDetails?> = _returnTrailId
        .flatMapLatest { id ->
            if (id == null) flowOf(null) else trailRepo.observeTrail(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val backtrackGuidance: StateFlow<BacktrackGuidance?> = combine(
        currentLocation,
        returnTrailDetails,
    ) { loc, trailDetails ->
        val points = trailDetails?.points?.sortedBy { it.sequenceIndex }.orEmpty()
        if (points.isEmpty()) {
            null
        } else {
            val lat = loc?.latitude ?: points.last().latitude
            val lon = loc?.longitude ?: points.last().longitude
            GeoMath.computeBacktrackGuidance(lat, lon, points)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _isFollowingUser = MutableStateFlow(true)
    val isFollowingUser: StateFlow<Boolean> = _isFollowingUser.asStateFlow()

    private val _viewportBounds = MutableStateFlow(MapViewportBounds())
    val viewportBounds: StateFlow<MapViewportBounds> = _viewportBounds.asStateFlow()

    private val _recordingElapsedMillis = MutableStateFlow(0L)
    val recordingElapsedMillis: StateFlow<Long> = _recordingElapsedMillis.asStateFlow()

    private val _hasLocationPermission = MutableStateFlow(locationTracker.hasLocationPermission())
    val hasLocationPermission: StateFlow<Boolean> = _hasLocationPermission.asStateFlow()

    private val _mapCommands = MutableSharedFlow<MapCommand>(extraBufferCapacity = 16)
    val mapCommands: SharedFlow<MapCommand> = _mapCommands.asSharedFlow()

    private val _placeSearchResults = MutableStateFlow<List<PlaceSearchResult>>(emptyList())
    val placeSearchResults: StateFlow<List<PlaceSearchResult>> = _placeSearchResults.asStateFlow()

    private val _isSearchingPlaces = MutableStateFlow(false)
    val isSearchingPlaces: StateFlow<Boolean> = _isSearchingPlaces.asStateFlow()

    private val _statusBannerMessage = MutableStateFlow<String?>(null)
    val statusBannerMessage: StateFlow<String?> = _statusBannerMessage.asStateFlow()

    init {
        viewModelScope.launch {
            while (isActive) {
                val active = activeTrail.value
                _recordingElapsedMillis.value = if (active != null) {
                    System.currentTimeMillis() - active.trail.startedAt
                } else {
                    0L
                }
                delay(1000L)
            }
        }
    }

    fun onPermissionResult(granted: Boolean) {
        _hasLocationPermission.value = granted || locationTracker.hasLocationPermission()
        if (_hasLocationPermission.value) {
            locationTracker.startUpdates()
            compassSensor.start()
        }
    }

    fun onForegroundStart() {
        _hasLocationPermission.value = locationTracker.hasLocationPermission()
        if (_hasLocationPermission.value) {
            locationTracker.startUpdates()
        }
        compassSensor.start()
        regionRepo.refreshCacheSize()
    }

    fun onForegroundStop() {
        if (activeTrail.value == null && _returnTrailId.value == null) {
            locationTracker.stopUpdates()
        }
        compassSensor.stop()
    }

    fun updateViewport(bounds: MapViewportBounds) {
        _viewportBounds.value = bounds
    }

    fun persistCurrentViewport() {
        val vp = _viewportBounds.value
        viewModelScope.launch {
            prefs.saveMapViewport(vp.centerLat, vp.centerLon, vp.zoom)
        }
    }

    fun toggleForceOffline() {
        viewModelScope.launch {
            val next = !preferences.value.forceOfflineMode
            prefs.setForceOfflineMode(next)
            _statusBannerMessage.value = if (next) {
                "Modo offline activado: solo se usan mapas guardados"
            } else {
                "Modo automático activado"
            }
        }
    }

    fun toggleMapLayer() {
        viewModelScope.launch {
            val current = preferences.value.tileSourceId
            val next = if (current == MapLayerId.MAPNIK) MapLayerId.OPENTOPO else MapLayerId.MAPNIK
            prefs.setTileSource(next)
        }
    }

    fun setFollowingUser(follow: Boolean) {
        _isFollowingUser.value = follow
    }

    fun centerOnUserLocation() {
        _isFollowingUser.value = true
        val loc = currentLocation.value
        if (loc != null) {
            _mapCommands.tryEmit(MapCommand.CenterOn(loc.latitude, loc.longitude, 16.5))
        } else {
            _statusBannerMessage.value = "Buscando señal GPS..."
        }
    }

    fun zoomIn() {
        _mapCommands.tryEmit(MapCommand.ZoomIn)
    }

    fun zoomOut() {
        _mapCommands.tryEmit(MapCommand.ZoomOut)
    }

    fun resetNorth() {
        _mapCommands.tryEmit(MapCommand.ResetNorth)
    }

    fun clearStatusMessage() {
        _statusBannerMessage.value = null
    }

    fun startTrailRecording() {
        if (!locationTracker.hasLocationPermission()) {
            _statusBannerMessage.value = "Activa el permiso de ubicación para marcar tu camino"
            return
        }
        _returnTrailId.value = null
        _isFollowingUser.value = true
        viewModelScope.launch {
            val loc = currentLocation.value
            val trailId = trailRepo.startNewTrail(
                initialLat = loc?.latitude,
                initialLon = loc?.longitude,
                accuracyMeters = loc?.accuracyMeters ?: 0f,
            )
            TrailRecordingService.start(app, trailId, isReturning = false)
            if (loc != null) {
                _mapCommands.tryEmit(MapCommand.CenterOn(loc.latitude, loc.longitude, 17.0))
            }
        }
    }

    fun addWaypointToActiveTrail(title: String, category: String) {
        val active = activeTrail.value ?: return
        val loc = currentLocation.value
        val lat = loc?.latitude ?: _viewportBounds.value.centerLat
        val lon = loc?.longitude ?: _viewportBounds.value.centerLon
        viewModelScope.launch {
            trailRepo.addWaypoint(active.trail.id, title, category, lat, lon)
            _statusBannerMessage.value = "Hito guardado: $title"
        }
    }

    fun finishActiveTrail() {
        val active = activeTrail.value ?: return
        viewModelScope.launch {
            trailRepo.finishTrail(active.trail.id)
            TrailRecordingService.stop(app)
            _statusBannerMessage.value = "Camino guardado en Mis Rutas"
        }
    }

    fun switchActiveTrailToReturnMode() {
        val active = activeTrail.value ?: return
        viewModelScope.launch {
            trailRepo.finishTrail(active.trail.id)
            _returnTrailId.value = active.trail.id
            _isFollowingUser.value = true
            TrailRecordingService.start(app, active.trail.id, isReturning = true)
            _statusBannerMessage.value = "Modo regreso activo: sigue la línea cian hasta el inicio"
        }
    }

    fun startReturnModeForTrail(trail: TrailWithDetails) {
        viewModelScope.launch {
            if (activeTrail.value != null) {
                activeTrail.value?.let { trailRepo.finishTrail(it.trail.id) }
            }
            _returnTrailId.value = trail.trail.id
            if (locationTracker.hasLocationPermission()) {
                TrailRecordingService.start(app, trail.trail.id, isReturning = true)
            }
            val pts = trail.points
            if (pts.size >= 2) {
                val north = pts.maxOf { it.latitude }
                val south = pts.minOf { it.latitude }
                val east = pts.maxOf { it.longitude }
                val west = pts.minOf { it.longitude }
                _isFollowingUser.value = false
                _mapCommands.tryEmit(MapCommand.FitBounds(north, south, east, west))
            } else if (pts.isNotEmpty()) {
                _mapCommands.tryEmit(MapCommand.CenterOn(pts.first().latitude, pts.first().longitude, 16.5))
            }
        }
    }

    fun stopReturnMode() {
        _returnTrailId.value = null
        TrailRecordingService.stop(app)
    }

    fun renameTrail(trailId: Long, newName: String) {
        viewModelScope.launch {
            trailRepo.renameTrail(trailId, newName)
        }
    }

    fun deleteTrail(trailId: Long) {
        if (_returnTrailId.value == trailId) {
            stopReturnMode()
        }
        viewModelScope.launch {
            trailRepo.deleteTrail(trailId)
        }
    }

    fun downloadRegionFromBounds(
        name: String,
        bounds: MapViewportBounds,
        minZoom: Int,
        maxZoom: Int,
    ) {
        if (!isOnline.value) {
            _statusBannerMessage.value = "Necesitas conexión para descargar una nueva región"
            return
        }
        regionRepo.startRegionDownload(
            name = name,
            north = bounds.north,
            south = bounds.south,
            east = bounds.east,
            west = bounds.west,
            minZoom = minZoom,
            maxZoom = maxZoom,
            tileSourceId = preferences.value.tileSourceId,
        )
        _statusBannerMessage.value = "Descargando región \"$name\"..."
    }

    fun downloadSearchResultRegion(
        result: PlaceSearchResult,
        minZoom: Int,
        maxZoom: Int,
    ) {
        if (!isOnline.value) {
            _statusBannerMessage.value = "Necesitas conexión para descargar esta región"
            return
        }
        regionRepo.startRegionDownload(
            name = result.shortName,
            north = result.north,
            south = result.south,
            east = result.east,
            west = result.west,
            minZoom = minZoom,
            maxZoom = maxZoom,
            tileSourceId = preferences.value.tileSourceId,
        )
    }

    fun cancelActiveDownload() {
        regionRepo.cancelActiveDownload()
    }

    fun deleteRegion(regionId: Long) {
        viewModelScope.launch {
            regionRepo.deleteRegion(regionId)
        }
    }

    fun clearAllOfflineCache() {
        viewModelScope.launch {
            regionRepo.clearAllTileCache()
            _statusBannerMessage.value = "Caché de mapas liberada"
        }
    }

    fun openRegionOnMap(region: OfflineRegionEntity) {
        _isFollowingUser.value = false
        _mapCommands.tryEmit(
            MapCommand.FitBounds(region.north, region.south, region.east, region.west)
        )
    }

    fun searchPlaces(query: String) {
        viewModelScope.launch {
            _isSearchingPlaces.value = true
            _placeSearchResults.value = regionRepo.searchPlaces(query)
            _isSearchingPlaces.value = false
        }
    }

    fun clearSearchResults() {
        _placeSearchResults.value = emptyList()
    }

    fun jumpToPlace(result: PlaceSearchResult) {
        _isFollowingUser.value = false
        _mapCommands.tryEmit(MapCommand.CenterOn(result.lat, result.lon, 14.0))
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as Application
                SendasViewModel(app)
            }
        }
    }
}
