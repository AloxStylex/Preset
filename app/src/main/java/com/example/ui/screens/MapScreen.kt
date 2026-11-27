package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LocationSearching
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.UTurnLeft
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.MapLayerId
import com.example.domain.GeoMath
import com.example.ui.SendasViewModel
import com.example.ui.components.DownloadZoneSheet
import com.example.ui.components.OfflineMapView
import com.example.ui.components.ReturnCompassHud
import com.example.ui.theme.TelemetryNumberStyle

@Composable
fun MapScreen(
    viewModel: SendasViewModel,
    onRequestLocationPermission: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val currentLocation by viewModel.currentLocation.collectAsStateWithLifecycle()
    val azimuthDegrees by viewModel.azimuthDegrees.collectAsStateWithLifecycle()
    val hasCompass by viewModel.hasCompass.collectAsStateWithLifecycle()
    val isFollowingUser by viewModel.isFollowingUser.collectAsStateWithLifecycle()
    val activeTrail by viewModel.activeTrail.collectAsStateWithLifecycle()
    val returnTrail by viewModel.returnTrailDetails.collectAsStateWithLifecycle()
    val backtrackGuidance by viewModel.backtrackGuidance.collectAsStateWithLifecycle()
    val regions by viewModel.allRegions.collectAsStateWithLifecycle()
    val activeDownload by viewModel.activeDownload.collectAsStateWithLifecycle()
    val viewportBounds by viewModel.viewportBounds.collectAsStateWithLifecycle()
    val elapsedMillis by viewModel.recordingElapsedMillis.collectAsStateWithLifecycle()
    val hasPermission by viewModel.hasLocationPermission.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBannerMessage.collectAsStateWithLifecycle()

    var showDownloadSheet by remember { mutableStateOf(false) }
    var showWaypointDialog by remember { mutableStateOf(false) }

    val effectiveOffline = prefs.forceOfflineMode || !isOnline

    Box(modifier = modifier.fillMaxSize()) {
        OfflineMapView(
            modifier = Modifier.fillMaxSize(),
            initialCenterLat = prefs.lastCenterLat,
            initialCenterLon = prefs.lastCenterLon,
            initialZoom = prefs.lastZoom,
            tileSourceId = prefs.tileSourceId,
            useOfflineOnly = effectiveOffline,
            currentLocation = currentLocation,
            azimuthDegrees = azimuthDegrees,
            isFollowingUser = isFollowingUser,
            activeTrail = activeTrail,
            returnTrail = returnTrail,
            backtrackGuidance = backtrackGuidance,
            downloadedRegions = regions,
            mapCommands = viewModel.mapCommands,
            onUserPan = { viewModel.setFollowingUser(false) },
            onViewportChanged = { viewModel.updateViewport(it) },
        )

        // Top HUD Overlay
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Offline / Online mode toggle pill
                Surface(
                    onClick = { viewModel.toggleForceOffline() },
                    shape = RoundedCornerShape(50),
                    color = if (effectiveOffline) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                    },
                    tonalElevation = 4.dp,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("offline_mode_toggle"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (effectiveOffline) {
                                Icons.Rounded.CloudOff
                            } else {
                                Icons.Rounded.CloudQueue
                            },
                            contentDescription = "Estado de conexión",
                            tint = if (effectiveOffline) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when {
                                prefs.forceOfflineMode -> "Modo offline"
                                !isOnline -> "Sin red · Offline"
                                else -> "En línea"
                            },
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }

                // Tile layer toggle pill (Mapnik vs OpenTopoMap)
                Surface(
                    onClick = { viewModel.toggleMapLayer() },
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    tonalElevation = 4.dp,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("map_layer_toggle"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Layers,
                            contentDescription = "Cambiar capa del mapa",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (prefs.tileSourceId == MapLayerId.OPENTOPO) "Topo" else "Mapa",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }

            // GPS Permission / Accuracy Pill
            if (!hasPermission) {
                Surface(
                    onClick = onRequestLocationPermission,
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("grant_location_banner"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationSearching,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Toca para activar el GPS y poder grabar tu camino",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }

            // Active region download progress pill
            AnimatedVisibility(visible = activeDownload != null) {
                activeDownload?.let { dl ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                        shadowElevation = 4.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "Descargando ${dl.regionName}",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                                Text(
                                    text = "${dl.downloadedTiles}/${dl.totalTiles}",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = {
                                    if (dl.totalTiles > 0) {
                                        dl.downloadedTiles.toFloat() / dl.totalTiles.toFloat()
                                    } else {
                                        0f
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            // Transient status message banner
            AnimatedVisibility(visible = statusBanner != null) {
                statusBanner?.let { msg ->
                    Surface(
                        onClick = { viewModel.clearStatusMessage() },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.inverseSurface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.inverseOnSurface,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }

        // Right-side Map Controls
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            FilledTonalIconButton(
                onClick = { viewModel.resetNorth() },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("reset_north_button"),
            ) {
                Icon(Icons.Rounded.Explore, contentDescription = "Orientar al norte")
            }

            FilledTonalIconButton(
                onClick = { viewModel.zoomIn() },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("zoom_in_button"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Acercar mapa")
            }

            FilledTonalIconButton(
                onClick = { viewModel.zoomOut() },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("zoom_out_button"),
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = "Alejar mapa")
            }

            FilledTonalIconButton(
                onClick = {
                    if (!hasPermission) {
                        onRequestLocationPermission()
                    } else {
                        viewModel.centerOnUserLocation()
                    }
                },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("center_gps_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MyLocation,
                    contentDescription = "Centrar en mi ubicación",
                    tint = if (isFollowingUser) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }

            FilledTonalIconButton(
                onClick = { showDownloadSheet = true },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("open_download_zone_fab"),
            ) {
                Icon(Icons.Rounded.Download, contentDescription = "Descargar esta zona offline")
            }
        }

        // Bottom Dock: Return Mode HUD OR Active Trail Card OR Start Idle Controls
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Box(modifier = Modifier.widthIn(max = 560.dp)) {
                when {
                    returnTrail != null && backtrackGuidance != null -> {
                        ReturnCompassHud(
                            trailName = returnTrail!!.trail.name,
                            guidance = backtrackGuidance!!,
                            deviceAzimuthDegrees = azimuthDegrees,
                            hasCompass = hasCompass,
                            onStopReturnMode = { viewModel.stopReturnMode() },
                        )
                    }

                    activeTrail != null -> {
                        val trail = activeTrail!!
                        ElevatedCard(
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.elevatedCardColors(
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                            ),
                            elevation = CardDefaults.elevatedCardElevation(defaultElevation = 8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.secondary),
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "MARCANDO CAMINO",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.secondary,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    Text(
                                        text = currentLocation?.let {
                                            "GPS ±${it.accuracyMeters.toInt()} m"
                                        } ?: "Esperando GPS...",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    TelemetryStat(
                                        label = "Distancia",
                                        value = GeoMath.formatDistance(trail.trail.distanceMeters),
                                    )
                                    TelemetryStat(
                                        label = "Tiempo",
                                        value = GeoMath.formatDuration(elapsedMillis),
                                    )
                                    TelemetryStat(
                                        label = "Puntos",
                                        value = "${trail.points.size}",
                                    )
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    OutlinedButton(
                                        onClick = { showWaypointDialog = true },
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("add_waypoint_button"),
                                    ) {
                                        Icon(Icons.Rounded.AddLocationAlt, contentDescription = null)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Hito")
                                    }

                                    Button(
                                        onClick = { viewModel.switchActiveTrailToReturnMode() },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.tertiary,
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("return_to_start_button"),
                                    ) {
                                        Icon(Icons.Rounded.UTurnLeft, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Volver al inicio")
                                    }

                                    FilledTonalIconButton(
                                        onClick = { viewModel.finishActiveTrail() },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("finish_trail_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Stop,
                                            contentDescription = "Finalizar y guardar camino",
                                        )
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Button(
                                onClick = {
                                    if (!hasPermission) {
                                        onRequestLocationPermission()
                                    } else {
                                        viewModel.startTrailRecording()
                                    }
                                },
                                shape = RoundedCornerShape(20.dp),
                                elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                                    .testTag("start_trail_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FiberManualRecord,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondaryContainer,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Marcar camino",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }

                            FilledTonalButton(
                                onClick = { showDownloadSheet = true },
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier
                                    .height(54.dp)
                                    .testTag("download_zone_pill_button"),
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Descargar zona")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDownloadSheet) {
        DownloadZoneSheet(
            viewportBounds = viewportBounds,
            isOnline = isOnline,
            onDismiss = { showDownloadSheet = false },
            onConfirmDownload = { name, minZ, maxZ ->
                viewModel.downloadRegionFromBounds(name, viewportBounds, minZ, maxZ)
                showDownloadSheet = false
            },
        )
    }

    if (showWaypointDialog) {
        AddWaypointDialog(
            onDismiss = { showWaypointDialog = false },
            onConfirm = { title, category ->
                viewModel.addWaypointToActiveTrail(title, category)
                showWaypointDialog = false
            },
        )
    }
}

@Composable
private fun TelemetryStat(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = TelemetryNumberStyle,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddWaypointDialog(
    onDismiss: () -> Unit,
    onConfirm: (title: String, category: String) -> Unit,
) {
    val quickTags = listOf("Auto", "Cruce", "Entrada", "Agua", "Campamento")
    var selectedTag by remember { mutableStateOf("Cruce") }
    var customTitle by remember { mutableStateOf("Cruce") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Marcar punto de referencia") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Guarda una marca visual sobre tu camino para ubicarte al regresar.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    quickTags.forEach { tag ->
                        FilterChip(
                            selected = selectedTag == tag,
                            onClick = {
                                selectedTag = tag
                                customTitle = tag
                            },
                            label = { Text(tag) },
                        )
                    }
                }
                OutlinedTextField(
                    value = customTitle,
                    onValueChange = { customTitle = it },
                    label = { Text("Nombre del punto") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("waypoint_title_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(customTitle.ifBlank { selectedTag }, selectedTag) },
                modifier = Modifier.testTag("confirm_waypoint_button"),
            ) {
                Text("Guardar hito")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        },
    )
}
