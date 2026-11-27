package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "sendas_prefs")

object MapLayerId {
    const val MAPNIK = "MAPNIK"
    const val OPENTOPO = "OPENTOPO"
}

data class UserPreferences(
    val forceOfflineMode: Boolean = false,
    val tileSourceId: String = MapLayerId.MAPNIK,
    val lastCenterLat: Double = 40.4168,
    val lastCenterLon: Double = -3.7038,
    val lastZoom: Double = 14.5,
)

class AppPreferences(private val context: Context) {

    private object Keys {
        val FORCE_OFFLINE = booleanPreferencesKey("force_offline")
        val TILE_SOURCE = stringPreferencesKey("tile_source")
        val LAST_LAT = doublePreferencesKey("last_lat")
        val LAST_LON = doublePreferencesKey("last_lon")
        val LAST_ZOOM = doublePreferencesKey("last_zoom")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            forceOfflineMode = prefs[Keys.FORCE_OFFLINE] ?: false,
            tileSourceId = prefs[Keys.TILE_SOURCE] ?: MapLayerId.MAPNIK,
            lastCenterLat = prefs[Keys.LAST_LAT] ?: 40.4168,
            lastCenterLon = prefs[Keys.LAST_LON] ?: -3.7038,
            lastZoom = prefs[Keys.LAST_ZOOM] ?: 14.5,
        )
    }

    suspend fun setForceOfflineMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.FORCE_OFFLINE] = enabled }
    }

    suspend fun setTileSource(tileSourceId: String) {
        context.dataStore.edit { it[Keys.TILE_SOURCE] = tileSourceId }
    }

    suspend fun saveMapViewport(lat: Double, lon: Double, zoom: Double) {
        context.dataStore.edit {
            it[Keys.LAST_LAT] = lat
            it[Keys.LAST_LON] = lon
            it[Keys.LAST_ZOOM] = zoom
        }
    }
}
