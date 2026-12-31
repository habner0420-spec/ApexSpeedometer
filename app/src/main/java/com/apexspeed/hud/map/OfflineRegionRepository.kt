package com.apexspeed.hud.map

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.mapDataStore: DataStore<Preferences> by preferencesDataStore(name = "apex_map_prefs")

data class PersistedMapSettings(
    val regions: List<OfflineRegionRecord> = emptyList(),
    val forceOfflineMode: Boolean = false,
    val tileStyle: MapTileStyle = MapTileStyle.DARK
)

class OfflineRegionRepository(private val context: Context) {

    private object Keys {
        val REGIONS_JSON = stringPreferencesKey("offline_regions_json")
        val FORCE_OFFLINE = booleanPreferencesKey("force_offline_mode")
        val TILE_STYLE = stringPreferencesKey("map_tile_style")
    }

    val settingsFlow: Flow<PersistedMapSettings> = context.mapDataStore.data.map { prefs ->
        val regions = decodeRegions(prefs[Keys.REGIONS_JSON].orEmpty())
        val forceOffline = prefs[Keys.FORCE_OFFLINE] ?: false
        val styleName = prefs[Keys.TILE_STYLE]
        val style = MapTileStyle.entries.firstOrNull { it.name == styleName } ?: MapTileStyle.DARK
        PersistedMapSettings(
            regions = regions,
            forceOfflineMode = forceOffline,
            tileStyle = style
        )
    }

    suspend fun saveRegions(regions: List<OfflineRegionRecord>) {
        context.mapDataStore.edit { it[Keys.REGIONS_JSON] = encodeRegions(regions) }
    }

    suspend fun saveForceOfflineMode(forceOffline: Boolean) {
        context.mapDataStore.edit { it[Keys.FORCE_OFFLINE] = forceOffline }
    }

    suspend fun saveTileStyle(style: MapTileStyle) {
        context.mapDataStore.edit { it[Keys.TILE_STYLE] = style.name }
    }

    private fun encodeRegions(regions: List<OfflineRegionRecord>): String {
        val array = JSONArray()
        for (region in regions) {
            val bbJson = JSONObject().apply {
                put("north", region.boundingBox.north)
                put("south", region.boundingBox.south)
                put("east", region.boundingBox.east)
                put("west", region.boundingBox.west)
            }
            val obj = JSONObject().apply {
                put("id", region.id)
                put("nome", region.nome)
                put("boundingBox", bbJson)
                put("minZoom", region.minZoom)
                put("maxZoom", region.maxZoom)
                put("tileCount", region.tileCount)
                put("tamanhoEstimadoMb", region.tamanhoEstimadoMb.toDouble())
                put("dataCriacao", region.dataCriacao)
                put("tileStyleName", region.tileStyleName)
                put("poiCount", region.poiCount)
                put("poiFetchFailed", region.poiFetchFailed)
            }
            array.put(obj)
        }
        return array.toString()
    }

    private fun decodeRegions(rawJson: String): List<OfflineRegionRecord> {
        if (rawJson.isBlank()) return emptyList()
        return try {
            val array = JSONArray(rawJson)
            val result = ArrayList<OfflineRegionRecord>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val bb = obj.optJSONObject("boundingBox") ?: continue
                result += OfflineRegionRecord(
                    id = obj.optString("id"),
                    nome = obj.optString("nome", "Região"),
                    boundingBox = RegionBoundingBox(
                        north = bb.optDouble("north"),
                        south = bb.optDouble("south"),
                        east = bb.optDouble("east"),
                        west = bb.optDouble("west")
                    ),
                    minZoom = obj.optInt("minZoom", MapTileSources.DEFAULT_MIN_ZOOM),
                    maxZoom = obj.optInt("maxZoom", MapTileSources.DEFAULT_MAX_ZOOM),
                    tileCount = obj.optInt("tileCount", 0),
                    tamanhoEstimadoMb = obj.optDouble("tamanhoEstimadoMb", 0.0).toFloat(),
                    dataCriacao = obj.optLong("dataCriacao", 0L),
                    tileStyleName = obj.optString("tileStyleName", MapTileStyle.DARK.name),
                    poiCount = obj.optInt("poiCount", 0),
                    poiFetchFailed = obj.optBoolean("poiFetchFailed", false)
                )
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }
}
