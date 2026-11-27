package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.OfflineRegionEntity
import com.example.data.local.RegionStatus
import com.example.data.repository.PlaceSearchResult
import com.example.domain.GeoMath
import com.example.ui.SendasViewModel

@Composable
fun RegionsScreen(
    viewModel: SendasViewModel,
    onOpenMapForRegion: (OfflineRegionEntity) -> Unit,
    onOpenMapForPlace: (PlaceSearchResult) -> Unit,
    modifier: Modifier = Modifier,
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val regions by viewModel.allRegions.collectAsStateWithLifecycle()
    val activeDownload by viewModel.activeDownload.collectAsStateWithLifecycle()
    val cacheSizeBytes by viewModel.cacheSizeBytes.collectAsStateWithLifecycle()
    val searchResults by viewModel.placeSearchResults.collectAsStateWithLifecycle()
    val isSearching by viewModel.isSearchingPlaces.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var showClearCacheDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 16.dp),
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Regiones Offline",
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(
            text = "Descarga ciudades, parques o zonas rurales para usar el mapa sin conexión.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Storage & Offline Mode Card
        ElevatedCard(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.elevatedCardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Storage,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Almacenamiento en mapa",
                                style = MaterialTheme.typography.labelLarge,
                            )
                            Text(
                                text = "${GeoMath.formatBytes(cacheSizeBytes)} guardados en este equipo",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (cacheSizeBytes > 0L) {
                        TextButton(onClick = { showClearCacheDialog = true }) {
                            Text("Limpiar")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Forzar modo 100% offline",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                    Switch(
                        checked = prefs.forceOfflineMode,
                        onCheckedChange = { viewModel.toggleForceOffline() },
                        modifier = Modifier.testTag("regions_offline_switch"),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Search place or coordinates
        OutlinedTextField(
            value = searchQuery,
            onValueChange = {
                searchQuery = it
                if (it.isBlank()) viewModel.clearSearchResults()
            },
            label = { Text("Buscar ciudad, parque o lat, lon") },
            singleLine = true,
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (isSearching) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else if (searchQuery.isNotBlank()) {
                    IconButton(onClick = { viewModel.searchPlaces(searchQuery) }) {
                        Icon(Icons.Rounded.Search, contentDescription = "Buscar lugar")
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { viewModel.searchPlaces(searchQuery) }),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("place_search_input"),
        )

        // Search Results
        AnimatedVisibility(visible = searchResults.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                searchResults.take(4).forEach { result ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = result.shortName,
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = result.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            IconButton(onClick = { onOpenMapForPlace(result) }) {
                                Icon(Icons.Rounded.Map, contentDescription = "Ver lugar en el mapa")
                            }
                            IconButton(
                                onClick = {
                                    viewModel.downloadSearchResultRegion(result, minZoom = 11, maxZoom = 15)
                                    viewModel.clearSearchResults()
                                },
                                enabled = isOnline,
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = "Descargar región")
                            }
                        }
                    }
                }
            }
        }

        // Active Download Progress Card
        AnimatedVisibility(visible = activeDownload != null) {
            activeDownload?.let { dl ->
                ElevatedCard(
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Descargando: ${dl.regionName}",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            IconButton(onClick = { viewModel.cancelActiveDownload() }) {
                                Icon(Icons.Rounded.Cancel, contentDescription = "Cancelar descarga")
                            }
                        }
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
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${dl.downloadedTiles} de ${dl.totalTiles} mosaicos · ${GeoMath.formatBytes(dl.downloadedBytes)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (regions.isEmpty()) {
            EmptyRegionsState(modifier = Modifier.weight(1f))
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(regions, key = { it.id }) { region ->
                    RegionItemCard(
                        region = region,
                        onOpenOnMap = { onOpenMapForRegion(region) },
                        onDelete = { viewModel.deleteRegion(region.id) },
                    )
                }
            }
        }
    }

    if (showClearCacheDialog) {
        AlertDialog(
            onDismissRequest = { showClearCacheDialog = false },
            title = { Text("Limpiar caché de mapas") },
            text = {
                Text("Se borrarán los mosaicos descargados en este dispositivo para liberar ${GeoMath.formatBytes(cacheSizeBytes)}. Tus rutas grabadas no se eliminan.")
            },
            confirmButton = {
                Button(onClick = {
                    showClearCacheDialog = false
                    viewModel.clearAllOfflineCache()
                }) {
                    Text("Liberar espacio")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearCacheDialog = false }) {
                    Text("Cancelar")
                }
            },
        )
    }
}

@Composable
private fun EmptyRegionsState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_empty_regions),
            contentDescription = "Sin regiones descargadas",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(220.dp, 165.dp)
                .clip(RoundedCornerShape(24.dp)),
        )
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = "Sin regiones descargadas",
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Busca un lugar arriba o usa el botón \"Descargar zona\" en el mapa para guardar mapas y navegar sin conexión.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun RegionItemCard(
    region: OfflineRegionEntity,
    onOpenOnMap: () -> Unit,
    onDelete: () -> Unit,
) {
    ElevatedCard(
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("region_card_${region.id}"),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = region.name,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "Zoom ${region.minZoom}–${region.maxZoom} · ${region.downloadedTiles}/${region.totalTiles} mosaicos · ${GeoMath.formatBytes(region.sizeBytes)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val isReady = region.status == RegionStatus.READY
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isReady) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isReady) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = when (region.status) {
                                RegionStatus.READY -> "Lista"
                                RegionStatus.DOWNLOADING -> "Bajando"
                                RegionStatus.PARTIAL -> "Parcial"
                                else -> "Error"
                            },
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilledTonalButton(
                    onClick = onOpenOnMap,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("open_region_${region.id}"),
                ) {
                    Icon(Icons.Rounded.Map, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ver en mapa")
                }

                OutlinedButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("delete_region_${region.id}"),
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Eliminar región")
                }
            }
        }
    }
}
