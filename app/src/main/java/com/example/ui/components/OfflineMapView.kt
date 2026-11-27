package com.example.ui.components

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.data.local.OfflineRegionEntity
import com.example.data.local.TrailWithDetails
import com.example.data.local.WaypointEntity
import com.example.data.repository.SendasTileSources
import com.example.domain.BacktrackGuidance
import com.example.location.LocationSnapshot
import com.example.ui.MapCommand
import com.example.ui.MapViewportBounds
import kotlinx.coroutines.flow.SharedFlow
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Overlay
import org.osmdroid.views.overlay.Polygon
import org.osmdroid.views.overlay.Polyline
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun OfflineMapView(
    modifier: Modifier = Modifier,
    initialCenterLat: Double,
    initialCenterLon: Double,
    initialZoom: Double,
    tileSourceId: String,
    useOfflineOnly: Boolean,
    currentLocation: LocationSnapshot?,
    azimuthDegrees: Float,
    isFollowingUser: Boolean,
    activeTrail: TrailWithDetails?,
    returnTrail: TrailWithDetails?,
    backtrackGuidance: BacktrackGuidance?,
    downloadedRegions: List<OfflineRegionEntity>,
    mapCommands: SharedFlow<MapCommand>,
    onUserPan: () -> Unit,
    onViewportChanged: (MapViewportBounds) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val onUserPanState by rememberUpdatedState(onUserPan)
    val onViewportChangedState by rememberUpdatedState(onViewportChanged)

    val mapView = remember {
        MapView(context).apply {
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            minZoomLevel = 3.0
            maxZoomLevel = 19.0
            isHorizontalMapRepetitionEnabled = true
            isVerticalMapRepetitionEnabled = false
            controller.setZoom(initialZoom)
            controller.setCenter(GeoPoint(initialCenterLat, initialCenterLon))

            addMapListener(object : MapListener {
                override fun onScroll(event: ScrollEvent?): Boolean {
                    emitViewport(this@apply, onViewportChangedState)
                    return false
                }

                override fun onZoom(event: ZoomEvent?): Boolean {
                    emitViewport(this@apply, onViewportChangedState)
                    return false
                }
            })

            setOnTouchListener { _, event ->
                if (event.action == MotionEvent.ACTION_MOVE) {
                    onUserPanState()
                }
                false
            }
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDetach()
        }
    }

    // Handle tile source & offline data connection state
    LaunchedEffect(tileSourceId, useOfflineOnly) {
        val source = SendasTileSources.resolve(tileSourceId)
        if (mapView.tileProvider.tileSource.name() != source.name()) {
            mapView.setTileSource(source)
        }
        mapView.setUseDataConnection(!useOfflineOnly)
        mapView.invalidate()
    }

    // Execute imperative map commands
    LaunchedEffect(mapCommands) {
        mapCommands.collect { cmd ->
            when (cmd) {
                is MapCommand.CenterOn -> {
                    val target = GeoPoint(cmd.lat, cmd.lon)
                    if (cmd.zoom != null) {
                        mapView.controller.setZoom(cmd.zoom)
                    }
                    mapView.controller.animateTo(target)
                }
                is MapCommand.FitBounds -> {
                    val box = BoundingBox(cmd.north, cmd.east, cmd.south, cmd.west)
                    mapView.post {
                        runCatching { mapView.zoomToBoundingBox(box, true, 96) }
                    }
                }
                MapCommand.ZoomIn -> mapView.controller.zoomIn()
                MapCommand.ZoomOut -> mapView.controller.zoomOut()
                MapCommand.ResetNorth -> {
                    mapView.mapOrientation = 0f
                    mapView.invalidate()
                }
            }
        }
    }

    // Auto-follow user location if enabled
    LaunchedEffect(currentLocation, isFollowingUser) {
        if (isFollowingUser && currentLocation != null) {
            mapView.controller.animateTo(
                GeoPoint(currentLocation.latitude, currentLocation.longitude)
            )
        }
    }

    AndroidView(
        factory = { mapView },
        modifier = modifier,
        update = { view ->
            renderMapOverlays(
                context = context,
                mapView = view,
                currentLocation = currentLocation,
                azimuthDegrees = azimuthDegrees,
                activeTrail = activeTrail,
                returnTrail = returnTrail,
                backtrackGuidance = backtrackGuidance,
                downloadedRegions = downloadedRegions,
            )
            emitViewport(view, onViewportChangedState)
        },
    )
}

private fun emitViewport(mapView: MapView, onViewportChanged: (MapViewportBounds) -> Unit) {
    val box = mapView.boundingBox
    val center = mapView.mapCenter
    if (box.latNorth != box.latSouth) {
        onViewportChanged(
            MapViewportBounds(
                centerLat = center.latitude,
                centerLon = center.longitude,
                zoom = mapView.zoomLevelDouble,
                north = box.latNorth,
                south = box.latSouth,
                east = box.lonEast,
                west = box.lonWest,
            )
        )
    }
}

private fun renderMapOverlays(
    context: Context,
    mapView: MapView,
    currentLocation: LocationSnapshot?,
    azimuthDegrees: Float,
    activeTrail: TrailWithDetails?,
    returnTrail: TrailWithDetails?,
    backtrackGuidance: BacktrackGuidance?,
    downloadedRegions: List<OfflineRegionEntity>,
) {
    mapView.overlays.clear()

    // 1. Subtle offline coordinate grid overlay (visible wherever tiles are uncached)
    mapView.overlays.add(OfflineGridBackgroundOverlay())

    // 2. Downloaded offline regions subtle dashed outline
    downloadedRegions.forEach { region ->
        val polygon = Polygon(mapView).apply {
            points = listOf(
                GeoPoint(region.north, region.west),
                GeoPoint(region.north, region.east),
                GeoPoint(region.south, region.east),
                GeoPoint(region.south, region.west),
            )
            fillPaint.color = android.graphics.Color.argb(14, 20, 108, 67)
            outlinePaint.color = android.graphics.Color.argb(140, 20, 108, 67)
            outlinePaint.strokeWidth = 3f
            outlinePaint.pathEffect = DashPathEffect(floatArrayOf(18f, 12f), 0f)
            infoWindow = null
        }
        mapView.overlays.add(polygon)
    }

    // 3. Active trail recording polyline (Warm Amber)
    if (activeTrail != null && activeTrail.points.isNotEmpty()) {
        val sorted = activeTrail.points.sortedBy { it.sequenceIndex }
        val geoPoints = sorted.map { GeoPoint(it.latitude, it.longitude) }

        if (geoPoints.size >= 2) {
            val halo = Polyline(mapView).apply {
                setPoints(geoPoints)
                outlinePaint.color = android.graphics.Color.WHITE
                outlinePaint.strokeWidth = 16f
                outlinePaint.strokeCap = Paint.Cap.ROUND
                outlinePaint.strokeJoin = Paint.Join.ROUND
                infoWindow = null
            }
            val line = Polyline(mapView).apply {
                setPoints(geoPoints)
                outlinePaint.color = android.graphics.Color.rgb(230, 81, 0)
                outlinePaint.strokeWidth = 10f
                outlinePaint.strokeCap = Paint.Cap.ROUND
                outlinePaint.strokeJoin = Paint.Join.ROUND
                infoWindow = null
            }
            mapView.overlays.add(halo)
            mapView.overlays.add(line)
        }

        addStartBeaconMarker(context, mapView, geoPoints.first(), "Punto de inicio")
        addWaypointsMarkers(context, mapView, activeTrail.waypoints)
    }

    // 4. Return-to-Start mode overlays (Retraced + Remaining Return Path + Off-track connector)
    if (returnTrail != null && returnTrail.points.isNotEmpty()) {
        val sorted = returnTrail.points.sortedBy { it.sequenceIndex }
        if (backtrackGuidance != null) {
            // Retraced segment behind user
            if (backtrackGuidance.retracedPoints.size >= 2) {
                val retracedLine = Polyline(mapView).apply {
                    setPoints(backtrackGuidance.retracedPoints.map { GeoPoint(it.latitude, it.longitude) })
                    outlinePaint.color = android.graphics.Color.argb(160, 120, 144, 156)
                    outlinePaint.strokeWidth = 8f
                    outlinePaint.pathEffect = DashPathEffect(floatArrayOf(14f, 12f), 0f)
                    infoWindow = null
                }
                mapView.overlays.add(retracedLine)
            }

            // Remaining return path to start (Vivid Cyan with white outline)
            val remainingGeo = backtrackGuidance.remainingPoints.map { GeoPoint(it.latitude, it.longitude) }
            if (remainingGeo.size >= 2) {
                val halo = Polyline(mapView).apply {
                    setPoints(remainingGeo)
                    outlinePaint.color = android.graphics.Color.WHITE
                    outlinePaint.strokeWidth = 18f
                    outlinePaint.strokeCap = Paint.Cap.ROUND
                    outlinePaint.strokeJoin = Paint.Join.ROUND
                    infoWindow = null
                }
                val returnLine = Polyline(mapView).apply {
                    setPoints(remainingGeo)
                    outlinePaint.color = android.graphics.Color.rgb(0, 150, 199)
                    outlinePaint.strokeWidth = 11f
                    outlinePaint.strokeCap = Paint.Cap.ROUND
                    outlinePaint.strokeJoin = Paint.Join.ROUND
                    infoWindow = null
                }
                mapView.overlays.add(halo)
                mapView.overlays.add(returnLine)
            }

            // Off-track dashed connector from user location to nearest trail node
            if (currentLocation != null && backtrackGuidance.isOffTrack) {
                val nearestPt = sorted[backtrackGuidance.nearestPointIndex]
                val connector = Polyline(mapView).apply {
                    setPoints(
                        listOf(
                            GeoPoint(currentLocation.latitude, currentLocation.longitude),
                            GeoPoint(nearestPt.latitude, nearestPt.longitude),
                        )
                    )
                    outlinePaint.color = android.graphics.Color.rgb(211, 47, 47)
                    outlinePaint.strokeWidth = 7f
                    outlinePaint.pathEffect = DashPathEffect(floatArrayOf(16f, 12f), 0f)
                    infoWindow = null
                }
                mapView.overlays.add(connector)
            }
        } else {
            val allGeo = sorted.map { GeoPoint(it.latitude, it.longitude) }
            if (allGeo.size >= 2) {
                val line = Polyline(mapView).apply {
                    setPoints(allGeo)
                    outlinePaint.color = android.graphics.Color.rgb(0, 150, 199)
                    outlinePaint.strokeWidth = 11f
                    infoWindow = null
                }
                mapView.overlays.add(line)
            }
        }

        val startPt = sorted.first()
        addStartBeaconMarker(context, mapView, GeoPoint(startPt.latitude, startPt.longitude), "Punto de inicio (Meta)")
        addWaypointsMarkers(context, mapView, returnTrail.waypoints)
    }

    // 5. Current user location puck with compass heading arrow
    if (currentLocation != null) {
        val userMarker = Marker(mapView).apply {
            position = GeoPoint(currentLocation.latitude, currentLocation.longitude)
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            rotation = -azimuthDegrees
            title = "Tu ubicación"
            icon = createUserPuckDrawable(context)
            infoWindow = null
        }
        mapView.overlays.add(userMarker)
    }

    mapView.invalidate()
}

private fun addStartBeaconMarker(
    context: Context,
    mapView: MapView,
    point: GeoPoint,
    label: String,
) {
    val startMarker = Marker(mapView).apply {
        position = point
        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
        title = label
        icon = createStartBeaconDrawable(context)
    }
    mapView.overlays.add(startMarker)
}

private fun addWaypointsMarkers(
    context: Context,
    mapView: MapView,
    waypoints: List<WaypointEntity>,
) {
    waypoints.filter { it.category != "START" }.forEach { wp ->
        val marker = Marker(mapView).apply {
            position = GeoPoint(wp.latitude, wp.longitude)
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            title = wp.title
            snippet = wp.category
            icon = ContextCompat.getDrawable(context, android.R.drawable.ic_menu_myplaces)?.mutate()?.apply {
                setTint(android.graphics.Color.rgb(217, 107, 39))
            }
        }
        mapView.overlays.add(marker)
    }
}

private fun createStartBeaconDrawable(context: Context): LayerDrawable {
    val density = context.resources.displayMetrics.density
    val outerSize = (28 * density).toInt()
    val innerSize = (16 * density).toInt()

    val outer = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(android.graphics.Color.WHITE)
        setSize(outerSize, outerSize)
        setStroke((3 * density).toInt(), android.graphics.Color.rgb(20, 108, 67))
    }
    val inner = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(android.graphics.Color.rgb(20, 108, 67))
        setSize(innerSize, innerSize)
    }
    return LayerDrawable(arrayOf(outer, inner)).apply {
        val inset = (outerSize - innerSize) / 2
        setLayerInset(1, inset, inset, inset, inset)
    }
}

private fun createUserPuckDrawable(context: Context): android.graphics.drawable.Drawable {
    val density = context.resources.displayMetrics.density
    val size = (42 * density).toInt()
    val bitmap = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val cx = size / 2f
    val cy = size / 2f

    // Outer accuracy halo
    val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(60, 0, 150, 199)
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy, size * 0.45f, haloPaint)

    // Direction cone pointing UP (0 deg = North, rotated by marker.rotation)
    val arrowPath = Path().apply {
        moveTo(cx, cy - size * 0.42f)
        lineTo(cx - size * 0.22f, cy + size * 0.14f)
        lineTo(cx, cy + size * 0.04f)
        lineTo(cx + size * 0.22f, cy + size * 0.14f)
        close()
    }
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 3f * density
        strokeJoin = Paint.Join.ROUND
    }
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.rgb(0, 119, 182)
        style = Paint.Style.FILL
    }
    canvas.drawPath(arrowPath, strokePaint)
    canvas.drawPath(arrowPath, fillPaint)

    return android.graphics.drawable.BitmapDrawable(context.resources, bitmap)
}

/**
 * Draws a subtle topographic reference grid behind map tiles so areas without
 * downloaded tiles still show crisp spatial motion feedback when panning offline.
 */
private class OfflineGridBackgroundOverlay : Overlay() {
    private val gridPaint = Paint().apply {
        color = android.graphics.Color.argb(26, 20, 108, 67)
        strokeWidth = 1.5f
    }

    override fun draw(c: Canvas, osmv: MapView, shadow: Boolean) {
        if (shadow) return
        val proj = osmv.projection
        val box = proj.boundingBox
        val stepDeg = when {
            osmv.zoomLevelDouble >= 16 -> 0.002
            osmv.zoomLevelDouble >= 14 -> 0.01
            osmv.zoomLevelDouble >= 11 -> 0.05
            else -> 0.25
        }
        val startLon = kotlin.math.floor(box.lonWest / stepDeg) * stepDeg
        val startLat = kotlin.math.floor(box.latSouth / stepDeg) * stepDeg
        val pt = android.graphics.Point()

        var lon = startLon
        var guard = 0
        while (lon <= box.lonEast && guard < 40) {
            proj.toPixels(GeoPoint(box.latNorth, lon), pt)
            c.drawLine(pt.x.toFloat(), 0f, pt.x.toFloat(), osmv.height.toFloat(), gridPaint)
            lon += stepDeg
            guard++
        }

        var lat = startLat
        guard = 0
        while (lat <= box.latNorth && guard < 40) {
            proj.toPixels(GeoPoint(lat, box.lonWest), pt)
            c.drawLine(0f, pt.y.toFloat(), osmv.width.toFloat(), pt.y.toFloat(), gridPaint)
            lat += stepDeg
            guard++
        }
    }
}
