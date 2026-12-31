package com.apexspeed.hud.map

import org.osmdroid.util.BoundingBox

enum class MapDisplayMode(val label: String, val shortLabel: String) {
    NONE("Sem Mapa", "MAPA"),
    SPLIT_SCREEN("Velocímetro + Mapa", "MAP ½"),
    FULLSCREEN_WITH_HUD("Mapa Tela Cheia", "MAPA");

    fun next(): MapDisplayMode {
        val values = entries
        return values[(ordinal + 1) % values.size]
    }

    fun isMapVisible(): Boolean = this != NONE
}

enum class MapTileStyle(val label: String, val shortLabel: String) {
    DARK("Escuro", "ESC"),
    STREETS("Ruas", "RUAS"),
    SATELLITE("Satélite", "SAT");

    fun next(): MapTileStyle {
        val values = entries
        return values[(ordinal + 1) % values.size]
    }
}

enum class RegionAreaSelectionMode(val label: String, val radiusKm: Double?) {
    VISIBLE_AREA("Área visível", null),
    RADIUS_10KM("10 km", 10.0),
    RADIUS_20KM("20 km", 20.0),
    RADIUS_35KM("35 km", 35.0)
}

data class RegionBoundingBox(
    val north: Double,
    val south: Double,
    val east: Double,
    val west: Double
) {
    val centerLat: Double get() = (north + south) / 2.0
    val centerLon: Double get() = (east + west) / 2.0

    fun toOsmBoundingBox(): BoundingBox = BoundingBox(north, east, south, west)
}

/**
 * Metadata for a downloaded offline map region including offline POI count & sync status.
 */
data class OfflineRegionRecord(
    val id: String,
    val nome: String,
    val boundingBox: RegionBoundingBox,
    val minZoom: Int,
    val maxZoom: Int,
    val tileCount: Int,
    val tamanhoEstimadoMb: Float,
    val dataCriacao: Long,
    val tileStyleName: String = MapTileStyle.DARK.name,
    val poiCount: Int = 0,
    val poiFetchFailed: Boolean = false
)

data class OfflineDownloadProgress(
    val isDownloading: Boolean = false,
    val regionName: String = "",
    val completedTiles: Int = 0,
    val totalTiles: Int = 0,
    val failedTiles: Int = 0,
    val statusMessage: String? = null,
    val isCompleted: Boolean = false,
    val isError: Boolean = false
) {
    val progressFraction: Float
        get() = if (totalTiles > 0) (completedTiles.toFloat() / totalTiles.toFloat()).coerceIn(0f, 1f) else 0f

    val progressPercent: Int
        get() = (progressFraction * 100f).toInt().coerceIn(0, 100)
}

data class MapUiState(
    val displayMode: MapDisplayMode = MapDisplayMode.NONE,
    val tileStyle: MapTileStyle = MapTileStyle.DARK,
    val followCar: Boolean = true,
    val forceOfflineMode: Boolean = false,
    val isDeviceOnline: Boolean = true,
    val showOfflineManager: Boolean = false,
    val savedRegions: List<OfflineRegionRecord> = emptyList(),
    val downloadProgress: OfflineDownloadProgress = OfflineDownloadProgress(),
    val currentVisibleBounds: RegionBoundingBox? = null,
    val currentCenterLat: Double = -23.5505,
    val currentCenterLon: Double = -46.6333,
    val pendingFocusBounds: RegionBoundingBox? = null,
    val pendingFocusPoint: Pair<Double, Double>? = null,
    val pendingRecenterTick: Int = 0,
    // Offline POIs & Quick Search state
    val loadedPois: List<OfflinePoi> = emptyList(),
    val poiFilterMode: PoiFilterMode = PoiFilterMode.ALL,
    val showOfflineSearch: Boolean = false,
    val selectedPoi: OfflinePoi? = null,
    val highlightedPoi: OfflinePoi? = null,
    val refreshingPoisRegionId: String? = null,
    val poiStatusBanner: String? = null
)
