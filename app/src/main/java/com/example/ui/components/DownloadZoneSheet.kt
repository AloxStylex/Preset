package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.GeoMath
import com.example.ui.MapViewportBounds

private data class ZoomPreset(
    val label: String,
    val detail: String,
    val minZoom: Int,
    val maxZoom: Int,
)

private val ZOOM_PRESETS = listOf(
    ZoomPreset("Básico", "z11–14 · Ligero", 11, 14),
    ZoomPreset("Estándar", "z11–16 · Calles", 11, 16),
    ZoomPreset("Detallado", "z12–17 · Senderos", 12, 17),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadZoneSheet(
    viewportBounds: MapViewportBounds,
    isOnline: Boolean,
    onDismiss: () -> Unit,
    onConfirmDownload: (name: String, minZoom: Int, maxZoom: Int) -> Unit,
) {
    var regionName by remember { mutableStateOf("Zona explorada") }
    var selectedPresetIdx by remember { mutableIntStateOf(1) }
    val preset = ZOOM_PRESETS[selectedPresetIdx]

    val tileCount = remember(viewportBounds, selectedPresetIdx) {
        GeoMath.countTilesInBounds(
            north = viewportBounds.north,
            south = viewportBounds.south,
            east = viewportBounds.east,
            west = viewportBounds.west,
            minZoom = preset.minZoom,
            maxZoom = preset.maxZoom,
        )
    }
    val estimatedBytes = tileCount * 18_500L
    val tooLarge = tileCount > 2200

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = "Descargar región para uso offline",
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Se guardará el área visible actual en tu dispositivo para navegar sin internet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = regionName,
                onValueChange = { regionName = it },
                label = { Text("Nombre de la región") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("region_name_input"),
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Nivel de detalle",
                style = MaterialTheme.typography.labelLarge,
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                ZOOM_PRESETS.forEachIndexed { index, item ->
                    FilterChip(
                        selected = selectedPresetIdx == index,
                        onClick = { selectedPresetIdx = index },
                        label = { Text(item.label) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("zoom_preset_$index"),
                    )
                }
            }
            Text(
                text = preset.detail,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(14.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (tooLarge) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (tooLarge) {
                                "Área demasiado grande ($tileCount mosaicos)"
                            } else {
                                "$tileCount mosaicos · ~${GeoMath.formatBytes(estimatedBytes)}"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = if (tooLarge) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                        Text(
                            text = if (tooLarge) {
                                "Acerca más el mapa (zoom) o elige nivel Básico."
                            } else {
                                "Disponible sin conexión tras descargar."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (tooLarge) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    if (tooLarge) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            if (!isOnline) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Sin conexión a internet en este momento. Conéctate brevemente para descargar esta zona.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Button(
                onClick = {
                    onConfirmDownload(regionName.ifBlank { "Zona offline" }, preset.minZoom, preset.maxZoom)
                },
                enabled = isOnline && !tooLarge,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("confirm_download_region_button"),
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Descargar región ahora")
            }
        }
    }
}
