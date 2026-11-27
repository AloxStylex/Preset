package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.UTurnLeft
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.TrackPointEntity
import com.example.data.local.TrailWithDetails
import com.example.domain.GeoMath
import com.example.ui.SendasViewModel
import com.example.ui.theme.TelemetryNumberStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TrailsScreen(
    viewModel: SendasViewModel,
    onReturnAlongTrail: (TrailWithDetails) -> Unit,
    modifier: Modifier = Modifier,
) {
    val trails by viewModel.allTrails.collectAsStateWithLifecycle()
    var selectedTrail by remember { mutableStateOf<TrailWithDetails?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 16.dp),
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Mis Rutas Guardadas",
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(
            text = "Elige cualquier camino grabado para seguirlo de regreso hasta su punto de inicio.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(14.dp))

        if (trails.isEmpty()) {
            EmptyTrailsState(modifier = Modifier.weight(1f))
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(trails, key = { it.trail.id }) { item ->
                    TrailHistoryCard(
                        trailDetails = item,
                        onClick = { selectedTrail = item },
                        onReturnClick = { onReturnAlongTrail(item) },
                    )
                }
            }
        }
    }

    selectedTrail?.let { trail ->
        TrailDetailBottomSheet(
            trailDetails = trail,
            onDismiss = { selectedTrail = null },
            onReturnAlong = {
                selectedTrail = null
                onReturnAlongTrail(trail)
            },
            onRename = { newName ->
                viewModel.renameTrail(trail.trail.id, newName)
                selectedTrail = null
            },
            onDelete = {
                viewModel.deleteTrail(trail.trail.id)
                selectedTrail = null
            },
        )
    }
}

@Composable
private fun EmptyTrailsState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_empty_trails),
            contentDescription = "Sin rutas grabadas",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(220.dp, 165.dp)
                .clip(RoundedCornerShape(24.dp)),
        )
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = "Aún no has marcado un camino",
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Cuando salgas a caminar, pulsa \"Marcar camino\" en el mapa para trazar tu ruta y poder volver seguro sin internet.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun TrailHistoryCard(
    trailDetails: TrailWithDetails,
    onClick: () -> Unit,
    onReturnClick: () -> Unit,
) {
    val dateLabel = remember(trailDetails.trail.startedAt) {
        SimpleDateFormat("dd MMM yyyy · HH:mm", Locale.getDefault())
            .format(Date(trailDetails.trail.startedAt))
    }

    ElevatedCard(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 3.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("trail_card_${trailDetails.trail.id}"),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.size(72.dp),
                ) {
                    TrailMiniPreviewCanvas(
                        points = trailDetails.points.sortedBy { it.sequenceIndex },
                        lineColor = MaterialTheme.colorScheme.secondary,
                        startColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(10.dp),
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = trailDetails.trail.name,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        if (trailDetails.trail.isActive) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                            ) {
                                Text(
                                    text = "Activa",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = GeoMath.formatDistance(trailDetails.trail.distanceMeters),
                            style = TelemetryNumberStyle.copy(
                                fontSize = MaterialTheme.typography.bodyLarge.fontSize,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = GeoMath.formatDuration(trailDetails.trail.durationMillis),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "${trailDetails.points.size} pts",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (trailDetails.points.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onReturnClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.tertiary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("follow_return_trail_${trailDetails.trail.id}"),
                ) {
                    Icon(Icons.Rounded.UTurnLeft, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Volver por esta ruta")
                }
            }
        }
    }
}

@Composable
private fun TrailMiniPreviewCanvas(
    points: List<TrackPointEntity>,
    lineColor: Color,
    startColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        if (points.isEmpty()) return@Canvas
        if (points.size == 1) {
            drawCircle(color = startColor, radius = 6.dp.toPx(), center = center)
            return@Canvas
        }
        val minLat = points.minOf { it.latitude }
        val maxLat = points.maxOf { it.latitude }
        val minLon = points.minOf { it.longitude }
        val maxLon = points.maxOf { it.longitude }
        val latSpan = (maxLat - minLat).coerceAtLeast(1e-5)
        val lonSpan = (maxLon - minLon).coerceAtLeast(1e-5)

        fun toOffset(pt: TrackPointEntity): Offset {
            val x = ((pt.longitude - minLon) / lonSpan).toFloat() * size.width
            val y = (1f - ((pt.latitude - minLat) / latSpan).toFloat()) * size.height
            return Offset(x, y)
        }

        val path = Path()
        val firstOffset = toOffset(points.first())
        path.moveTo(firstOffset.x, firstOffset.y)
        for (i in 1 until points.size) {
            val o = toOffset(points[i])
            path.lineTo(o.x, o.y)
        }
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawCircle(color = startColor, radius = 5.dp.toPx(), center = firstOffset)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrailDetailBottomSheet(
    trailDetails: TrailWithDetails,
    onDismiss: () -> Unit,
    onReturnAlong: () -> Unit,
    onRename: (String) -> Unit,
    onDelete: () -> Unit,
) {
    var showRenameDialog by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Route,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = trailDetails.trail.name,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { showRenameDialog = true }) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Renombrar ruta")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Distancia: ${GeoMath.formatDistance(trailDetails.trail.distanceMeters)}")
                Text("Duración: ${GeoMath.formatDuration(trailDetails.trail.durationMillis)}")
                Text("${trailDetails.points.size} puntos")
            }

            if (trailDetails.waypoints.isNotEmpty()) {
                Text(
                    text = "Hitos marcados (${trailDetails.waypoints.size})",
                    style = MaterialTheme.typography.titleMedium,
                )
                trailDetails.waypoints.forEach { wp ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (wp.category == "START") Icons.Rounded.Flag else Icons.Rounded.Place,
                            contentDescription = null,
                            tint = if (wp.category == "START") {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.secondary
                            },
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = wp.title,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedButton(
                    onClick = onDelete,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier.height(48.dp),
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Eliminar")
                }

                Button(
                    onClick = onReturnAlong,
                    enabled = trailDetails.points.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.tertiary,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    Icon(Icons.Rounded.UTurnLeft, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Guiar regreso")
                }
            }
        }
    }

    if (showRenameDialog) {
        var newName by remember { mutableStateOf(trailDetails.trail.name) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Renombrar camino") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    singleLine = true,
                    label = { Text("Nombre") },
                )
            },
            confirmButton = {
                Button(onClick = {
                    showRenameDialog = false
                    onRename(newName)
                }) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text("Cancelar")
                }
            },
        )
    }
}
