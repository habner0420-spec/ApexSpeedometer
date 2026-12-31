package com.apexspeed.hud.map

import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.util.MapTileIndex
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.tan

object MapTileSources {

    const val DEFAULT_MIN_ZOOM = 11
    const val DEFAULT_MAX_ZOOM = 15
    const val DETAIL_MAX_ZOOM = 16
    const val MAX_OFFLINE_TILES = 4000

    /**
     * CartoDB Dark Matter — default dark OLED automotive map style.
     */
    val cartoDarkMatter: OnlineTileSourceBase = object : OnlineTileSourceBase(
        "CartoDB_DarkMatter",
        0,
        19,
        256,
        ".png",
        arrayOf(
            "https://a.basemaps.cartocdn.com/dark_all/",
            "https://b.basemaps.cartocdn.com/dark_all/",
            "https://c.basemaps.cartocdn.com/dark_all/",
            "https://d.basemaps.cartocdn.com/dark_all/"
        )
    ) {
        override fun getTileURLString(pMapTileIndex: Long): String {
            return "${baseUrl}${MapTileIndex.getZoom(pMapTileIndex)}/${MapTileIndex.getX(pMapTileIndex)}/${MapTileIndex.getY(pMapTileIndex)}$mImageFilenameEnding"
        }
    }

    /**
     * OpenStreetMap Standard Light Streets.
     */
    val osmStreets: OnlineTileSourceBase = object : OnlineTileSourceBase(
        "OSM_Streets",
        0,
        19,
        256,
        ".png",
        arrayOf("https://tile.openstreetmap.org/")
    ) {
        override fun getTileURLString(pMapTileIndex: Long): String {
            return "${baseUrl}${MapTileIndex.getZoom(pMapTileIndex)}/${MapTileIndex.getX(pMapTileIndex)}/${MapTileIndex.getY(pMapTileIndex)}$mImageFilenameEnding"
        }
    }

    /**
     * Esri World Imagery Satellite tiles (note Esri uses {z}/{y}/{x} order).
     */
    val esriSatellite: OnlineTileSourceBase = object : OnlineTileSourceBase(
        "Esri_WorldImagery",
        0,
        18,
        256,
        "",
        arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/")
    ) {
        override fun getTileURLString(pMapTileIndex: Long): String {
            return "${baseUrl}${MapTileIndex.getZoom(pMapTileIndex)}/${MapTileIndex.getY(pMapTileIndex)}/${MapTileIndex.getX(pMapTileIndex)}"
        }
    }

    fun forStyle(style: MapTileStyle): OnlineTileSourceBase = when (style) {
        MapTileStyle.DARK -> cartoDarkMatter
        MapTileStyle.STREETS -> osmStreets
        MapTileStyle.SATELLITE -> esriSatellite
    }

    /**
     * Computes a geographic bounding box for a given radius in km around (centerLat, centerLon).
     */
    fun boundingBoxFromRadius(
        centerLat: Double,
        centerLon: Double,
        radiusKm: Double
    ): RegionBoundingBox {
        val latDelta = radiusKm / 111.32
        val cosLat = cos(Math.toRadians(centerLat)).coerceAtLeast(0.15)
        val lonDelta = radiusKm / (111.32 * cosLat)
        return RegionBoundingBox(
            north = (centerLat + latDelta).coerceIn(-85.0, 85.0),
            south = (centerLat - latDelta).coerceIn(-85.0, 85.0),
            east = (centerLon + lonDelta).coerceIn(-180.0, 180.0),
            west = (centerLon - lonDelta).coerceIn(-180.0, 180.0)
        )
    }

    /**
     * Exact XYZ tile count estimate for a bounding box across [minZoom..maxZoom].
     */
    fun estimateTileCount(
        bounds: RegionBoundingBox,
        minZoom: Int,
        maxZoom: Int
    ): Int {
        var total = 0L
        val clampedNorth = bounds.north.coerceIn(-85.05, 85.05)
        val clampedSouth = bounds.south.coerceIn(-85.05, 85.05)
        val clampedWest = bounds.west.coerceIn(-180.0, 180.0)
        val clampedEast = bounds.east.coerceIn(-180.0, 180.0)

        for (z in minZoom..maxZoom) {
            val n = 1 shl z
            val x1 = lonToTileX(clampedWest, n)
            val x2 = lonToTileX(clampedEast, n)
            val y1 = latToTileY(clampedNorth, n)
            val y2 = latToTileY(clampedSouth, n)

            val xSpan = (max(x1, x2) - min(x1, x2) + 1).toLong()
            val ySpan = (max(y1, y2) - min(y1, y2) + 1).toLong()
            total += xSpan * ySpan
            if (total > 1_000_000L) return 1_000_000
        }
        return total.toInt()
    }

    fun estimateSizeMb(tileCount: Int, style: MapTileStyle): Float {
        val avgKbPerTile = when (style) {
            MapTileStyle.DARK -> 18f
            MapTileStyle.STREETS -> 24f
            MapTileStyle.SATELLITE -> 32f
        }
        return (tileCount * avgKbPerTile) / 1024f
    }

    private fun lonToTileX(lon: Double, n: Int): Int {
        return floor((lon + 180.0) / 360.0 * n).toInt().coerceIn(0, n - 1)
    }

    private fun latToTileY(lat: Double, n: Int): Int {
        val latRad = Math.toRadians(lat)
        val merc = ln(tan(latRad) + 1.0 / cos(latRad))
        return floor((1.0 - merc / PI) / 2.0 * n).toInt().coerceIn(0, n - 1)
    }
}
