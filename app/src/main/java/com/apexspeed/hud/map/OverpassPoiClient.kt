package com.apexspeed.hud.map

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/**
 * Lightweight, free Overpass API client collecting driver-essential POIs for a bounding box
 * in a single compact request (25s timeout, center coordinates only, zero external libraries).
 */
object OverpassPoiClient {

    private const val OVERPASS_ENDPOINT = "https://overpass-api.de/api/interpreter"
    private const val TIMEOUT_MS = 25_000
    private const val MAX_ELEMENTS = 800

    suspend fun fetchPoisForRegion(
        context: Context,
        regionId: String,
        bounds: RegionBoundingBox
    ): Result<List<OfflinePoi>> = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val s = String.format(Locale.US, "%.6f", bounds.south)
            val w = String.format(Locale.US, "%.6f", bounds.west)
            val n = String.format(Locale.US, "%.6f", bounds.north)
            val e = String.format(Locale.US, "%.6f", bounds.east)
            val bbox = "$s,$w,$n,$e"

            val query = """
                [out:json][timeout:25];
                (
                  nwr["amenity"="fuel"]($bbox);
                  nwr["shop"="car_repair"]($bbox);
                  nwr["amenity"="hospital"]($bbox);
                  nwr["amenity"="clinic"]($bbox);
                  nwr["shop"="supermarket"]($bbox);
                  nwr["amenity"="pharmacy"]($bbox);
                  nwr["amenity"="police"]($bbox);
                );
                out center qt $MAX_ELEMENTS;
            """.trimIndent()

            val postBody = "data=${URLEncoder.encode(query, "UTF-8")}".toByteArray(Charsets.UTF_8)

            connection = (URL(OVERPASS_ENDPOINT).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                doOutput = true
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                setRequestProperty("User-Agent", "${context.applicationContext.packageName}/ApexSpeedOfflinePOIs")
                setRequestProperty("Accept", "application/json")
                setFixedLengthStreamingMode(postBody.size)
            }

            connection.outputStream.use { os ->
                os.write(postBody)
                os.flush()
            }

            val statusCode = connection.responseCode
            if (statusCode !in 200..299) {
                return@withContext Result.failure(
                    IllegalStateException("Overpass API HTTP $statusCode")
                )
            }

            val responseText = BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8)).use {
                it.readText()
            }

            val pois = parseOverpassJson(responseText, regionId)
            Result.success(pois)
        } catch (ex: Exception) {
            Result.failure(ex)
        } finally {
            try {
                connection?.disconnect()
            } catch (_: Exception) {
            }
        }
    }

    private fun parseOverpassJson(rawJson: String, regionId: String): List<OfflinePoi> {
        val root = JSONObject(rawJson)
        val elements = root.optJSONArray("elements") ?: return emptyList()
        val seenIds = HashSet<String>(elements.length())
        val result = ArrayList<OfflinePoi>(elements.length())

        for (i in 0 until elements.length()) {
            val el = elements.optJSONObject(i) ?: continue
            val tags = el.optJSONObject("tags") ?: continue

            val (category, specificDefaultName) = classifyTags(tags) ?: continue

            // Extract valid coordinates (node lat/lon or way/relation center.lat/lon)
            val center = el.optJSONObject("center")
            val lat = when {
                el.has("lat") -> el.optDouble("lat", Double.NaN)
                center != null -> center.optDouble("lat", Double.NaN)
                else -> Double.NaN
            }
            val lon = when {
                el.has("lon") -> el.optDouble("lon", Double.NaN)
                center != null -> center.optDouble("lon", Double.NaN)
                else -> Double.NaN
            }

            if (lat.isNaN() || lon.isNaN() ||
                lat !in -90.0..90.0 || lon !in -180.0..180.0 ||
                (lat == 0.0 && lon == 0.0)
            ) {
                continue
            }

            val type = el.optString("type", "n")
            val rawId = el.optLong("id", i.toLong())
            val poiId = "${type}_$rawId"
            if (!seenIds.add(poiId)) continue

            val resolvedName = tags.optString("name").trim()
                .ifBlank { tags.optString("brand").trim() }
                .ifBlank { tags.optString("operator").trim() }
                .ifBlank { specificDefaultName }

            result += OfflinePoi(
                id = poiId,
                nome = resolvedName,
                categoria = category,
                lat = lat,
                lon = lon,
                regionId = regionId
            )
        }

        return result
    }

    private fun classifyTags(tags: JSONObject): Pair<PoiCategory, String>? {
        val amenity = tags.optString("amenity").trim().lowercase(Locale.ROOT)
        val shop = tags.optString("shop").trim().lowercase(Locale.ROOT)

        return when {
            amenity == "fuel" -> PoiCategory.FUEL to "Posto de Combustível"
            shop == "car_repair" -> PoiCategory.REPAIR to "Oficina / Borracharia"
            amenity == "hospital" -> PoiCategory.HOSPITAL to "Hospital / UPA"
            amenity == "clinic" -> PoiCategory.HOSPITAL to "Clínica / UPA"
            shop == "supermarket" -> PoiCategory.MARKET_PHARMACY to "Supermercado"
            amenity == "pharmacy" -> PoiCategory.MARKET_PHARMACY to "Farmácia"
            amenity == "police" -> PoiCategory.POLICE to "Polícia / PRF"
            else -> null
        }
    }
}
