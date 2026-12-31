package com.apexspeed.hud.map

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Local per-region JSON storage for offline POIs under context.filesDir/offline_pois/<regionId>.json.
 * 100% offline read/write with atomic file replacement and clean deletion on region removal.
 */
object OfflinePoiStorage {

    private const val DIR_NAME = "offline_pois"

    private fun getPoiDir(context: Context): File =
        File(context.applicationContext.filesDir, DIR_NAME).apply { mkdirs() }

    private fun getRegionFile(context: Context, regionId: String): File {
        val safeId = regionId.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(getPoiDir(context), "$safeId.json")
    }

    suspend fun saveRegionPois(
        context: Context,
        regionId: String,
        pois: List<OfflinePoi>
    ) = withContext(Dispatchers.IO) {
        val array = JSONArray()
        for (poi in pois) {
            val obj = JSONObject().apply {
                put("id", poi.id)
                put("nome", poi.nome)
                put("categoria", poi.categoria.id)
                put("lat", poi.lat)
                put("lon", poi.lon)
            }
            array.put(obj)
        }

        val target = getRegionFile(context, regionId)
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeText(array.toString(), Charsets.UTF_8)
        if (target.exists()) {
            target.delete()
        }
        if (!tmp.renameTo(target)) {
            target.writeText(array.toString(), Charsets.UTF_8)
            tmp.delete()
        }
    }

    suspend fun loadRegionPois(
        context: Context,
        regionId: String
    ): List<OfflinePoi> = withContext(Dispatchers.IO) {
        val file = getRegionFile(context, regionId)
        if (!file.exists()) return@withContext emptyList()
        parseRegionFile(file, regionId)
    }

    suspend fun loadAllSavedPois(
        context: Context,
        regionIds: List<String>
    ): List<OfflinePoi> = withContext(Dispatchers.IO) {
        if (regionIds.isEmpty()) return@withContext emptyList()
        val seenIds = HashSet<String>()
        val combined = ArrayList<OfflinePoi>()

        for (regionId in regionIds) {
            val file = getRegionFile(context, regionId)
            if (!file.exists()) continue
            val regionPois = parseRegionFile(file, regionId)
            for (poi in regionPois) {
                if (seenIds.add(poi.id)) {
                    combined += poi
                }
            }
        }
        combined
    }

    suspend fun deleteRegionPois(context: Context, regionId: String) = withContext(Dispatchers.IO) {
        try {
            val file = getRegionFile(context, regionId)
            if (file.exists()) {
                file.delete()
            }
        } catch (_: Exception) {
        }
    }

    private fun parseRegionFile(file: File, regionId: String): List<OfflinePoi> {
        return try {
            val raw = file.readText(Charsets.UTF_8)
            if (raw.isBlank()) return emptyList()
            val array = JSONArray(raw)
            val result = ArrayList<OfflinePoi>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                val category = PoiCategory.fromId(obj.optString("categoria")) ?: continue
                val lat = obj.optDouble("lat", Double.NaN)
                val lon = obj.optDouble("lon", Double.NaN)
                if (lat.isNaN() || lon.isNaN() || lat !in -90.0..90.0 || lon !in -180.0..180.0) {
                    continue
                }
                val nome = obj.optString("nome").trim().ifBlank { category.defaultName }
                result += OfflinePoi(
                    id = id,
                    nome = nome,
                    categoria = category,
                    lat = lat,
                    lon = lon,
                    regionId = regionId
                )
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }
}
