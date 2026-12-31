package com.apexspeed.hud.map

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.osmdroid.tileprovider.MapTileProviderBasic
import org.osmdroid.tileprovider.cachemanager.CacheManager
import org.osmdroid.tileprovider.modules.SqlTileWriter
import java.util.UUID

/**
 * Central state & offline download controller for the real GPS map + Offline POIs.
 * Runs CacheManager tile downloads and Overpass POI fetches strictly on Dispatchers.IO
 * with resilient failure handling and 100% offline local JSON loading.
 */
object MapController {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(MapUiState())
    val state: StateFlow<MapUiState> = _state.asStateFlow()

    private var appContext: Context? = null
    private var repository: OfflineRegionRepository? = null
    private var downloadJob: Job? = null
    private var poiRefreshJob: Job? = null
    private var initialized = false

    fun initialize(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        OsmMapConfig.initialize(ctx)
        refreshConnectivity(ctx)

        if (initialized) return
        initialized = true

        val repo = OfflineRegionRepository(ctx)
        repository = repo
        scope.launch {
            val saved = repo.settingsFlow.first()
            val localPois = OfflinePoiStorage.loadAllSavedPois(ctx, saved.regions.map { it.id })
            _state.update {
                it.copy(
                    savedRegions = saved.regions,
                    forceOfflineMode = saved.forceOfflineMode,
                    tileStyle = saved.tileStyle,
                    loadedPois = localPois
                )
            }
        }
    }

    fun refreshConnectivity(context: Context) {
        val online = isNetworkAvailable(context.applicationContext)
        _state.update { it.copy(isDeviceOnline = online) }
    }

    fun cycleDisplayMode(): MapDisplayMode {
        val next = _state.value.displayMode.next()
        _state.update { it.copy(displayMode = next) }
        return next
    }

    fun setDisplayMode(mode: MapDisplayMode) {
        _state.update { it.copy(displayMode = mode) }
    }

    fun cycleTileStyle() {
        val next = _state.value.tileStyle.next()
        _state.update { it.copy(tileStyle = next) }
        scope.launch { repository?.saveTileStyle(next) }
    }

    fun setFollowCar(follow: Boolean) {
        _state.update {
            it.copy(
                followCar = follow,
                pendingRecenterTick = if (follow) it.pendingRecenterTick + 1 else it.pendingRecenterTick
            )
        }
    }

    fun toggleFollowCarOrRecenter() {
        _state.update {
            it.copy(
                followCar = true,
                pendingRecenterTick = it.pendingRecenterTick + 1
            )
        }
    }

    fun setOfflineManagerVisible(visible: Boolean) {
        _state.update {
            it.copy(
                showOfflineManager = visible,
                poiStatusBanner = if (!visible) null else it.poiStatusBanner,
                downloadProgress = if (!visible && !it.downloadProgress.isDownloading) {
                    OfflineDownloadProgress()
                } else {
                    it.downloadProgress
                }
            )
        }
    }

    fun setForceOfflineMode(enabled: Boolean) {
        _state.update { it.copy(forceOfflineMode = enabled) }
        scope.launch { repository?.saveForceOfflineMode(enabled) }
    }

    fun setPoiFilterMode(mode: PoiFilterMode) {
        _state.update { it.copy(poiFilterMode = mode) }
    }

    fun setOfflineSearchVisible(visible: Boolean) {
        _state.update { it.copy(showOfflineSearch = visible) }
    }

    fun selectPoi(poi: OfflinePoi?) {
        _state.update { it.copy(selectedPoi = poi) }
    }

    fun highlightPoi(poi: OfflinePoi) {
        _state.update { current ->
            current.copy(
                displayMode = if (current.displayMode == MapDisplayMode.NONE) {
                    MapDisplayMode.SPLIT_SCREEN
                } else {
                    current.displayMode
                },
                showOfflineSearch = false,
                selectedPoi = poi,
                highlightedPoi = poi,
                followCar = false,
                pendingFocusPoint = poi.lat to poi.lon
            )
        }
    }

    fun clearHighlightedPoi() {
        _state.update {
            it.copy(
                highlightedPoi = null,
                selectedPoi = null
            )
        }
    }

    fun clearPendingFocusPoint() {
        _state.update { it.copy(pendingFocusPoint = null) }
    }

    fun updateMapViewport(bounds: RegionBoundingBox, centerLat: Double, centerLon: Double) {
        _state.update {
            it.copy(
                currentVisibleBounds = bounds,
                currentCenterLat = centerLat,
                currentCenterLon = centerLon
            )
        }
    }

    fun focusSavedRegion(region: OfflineRegionRecord) {
        val regionStyle = MapTileStyle.entries.firstOrNull { it.name == region.tileStyleName }
        _state.update { current ->
            current.copy(
                displayMode = if (current.displayMode == MapDisplayMode.NONE) {
                    MapDisplayMode.SPLIT_SCREEN
                } else {
                    current.displayMode
                },
                tileStyle = regionStyle ?: current.tileStyle,
                followCar = false,
                showOfflineManager = false,
                pendingFocusBounds = region.boundingBox
            )
        }
        if (regionStyle != null) {
            scope.launch { repository?.saveTileStyle(regionStyle) }
        }
    }

    fun clearPendingFocusBounds() {
        _state.update { it.copy(pendingFocusBounds = null) }
    }

    fun deleteSavedRegion(context: Context, regionId: String) {
        val ctx = context.applicationContext
        val updated = _state.value.savedRegions.filterNot { it.id == regionId }
        _state.update { current ->
            current.copy(
                savedRegions = updated,
                selectedPoi = current.selectedPoi?.takeUnless { it.regionId == regionId },
                highlightedPoi = current.highlightedPoi?.takeUnless { it.regionId == regionId }
            )
        }
        scope.launch {
            repository?.saveRegions(updated)
            OfflinePoiStorage.deleteRegionPois(ctx, regionId)
            val remainingPois = OfflinePoiStorage.loadAllSavedPois(ctx, updated.map { it.id })
            _state.update { it.copy(loadedPois = remainingPois) }
        }
    }

    fun refreshRegionPois(context: Context, region: OfflineRegionRecord) {
        if (_state.value.refreshingPoisRegionId != null) return
        val ctx = context.applicationContext

        if (!isNetworkAvailable(ctx)) {
            _state.update {
                it.copy(poiStatusBanner = "Sem internet para baixar os locais de \"${region.nome}\".")
            }
            return
        }

        poiRefreshJob?.cancel()
        poiRefreshJob = scope.launch {
            _state.update {
                it.copy(
                    refreshingPoisRegionId = region.id,
                    poiStatusBanner = "Coletando locais offline para \"${region.nome}\"..."
                )
            }

            val fetchResult = OverpassPoiClient.fetchPoisForRegion(ctx, region.id, region.boundingBox)
            if (fetchResult.isSuccess) {
                val pois = fetchResult.getOrDefault(emptyList())
                OfflinePoiStorage.saveRegionPois(ctx, region.id, pois)

                val updatedRegions = _state.value.savedRegions.map { rec ->
                    if (rec.id == region.id) {
                        rec.copy(poiCount = pois.size, poiFetchFailed = false)
                    } else {
                        rec
                    }
                }
                repository?.saveRegions(updatedRegions)
                val allPois = OfflinePoiStorage.loadAllSavedPois(ctx, updatedRegions.map { it.id })

                _state.update {
                    it.copy(
                        savedRegions = updatedRegions,
                        loadedPois = allPois,
                        refreshingPoisRegionId = null,
                        poiStatusBanner = "${pois.size} locais salvos offline para \"${region.nome}\"."
                    )
                }
            } else {
                val updatedRegions = _state.value.savedRegions.map { rec ->
                    if (rec.id == region.id) {
                        rec.copy(poiFetchFailed = true)
                    } else {
                        rec
                    }
                }
                repository?.saveRegions(updatedRegions)
                _state.update {
                    it.copy(
                        savedRegions = updatedRegions,
                        refreshingPoisRegionId = null,
                        poiStatusBanner = "Overpass ocupada ou indisponível. Tente novamente em instantes."
                    )
                }
            }
        }
    }

    fun cancelRegionDownload() {
        downloadJob?.cancel()
        downloadJob = null
        _state.update {
            it.copy(
                downloadProgress = OfflineDownloadProgress(
                    isDownloading = false,
                    statusMessage = "Download cancelado.",
                    isCompleted = false,
                    isError = false
                )
            )
        }
    }

    fun startRegionDownload(
        context: Context,
        regionName: String,
        bounds: RegionBoundingBox,
        includeMaxDetailZoom16: Boolean
    ) {
        if (_state.value.downloadProgress.isDownloading) return

        val ctx = context.applicationContext
        OsmMapConfig.initialize(ctx)

        val cleanName = regionName.trim().ifBlank { "Região Offline" }
        val minZoom = MapTileSources.DEFAULT_MIN_ZOOM
        val maxZoom = if (includeMaxDetailZoom16) MapTileSources.DETAIL_MAX_ZOOM else MapTileSources.DEFAULT_MAX_ZOOM
        val style = _state.value.tileStyle
        val tileSource = MapTileSources.forStyle(style)
        val estimatedCount = MapTileSources.estimateTileCount(bounds, minZoom, maxZoom)

        if (estimatedCount <= 0) {
            _state.update {
                it.copy(
                    downloadProgress = OfflineDownloadProgress(
                        statusMessage = "Área inválida para download.",
                        isError = true
                    )
                )
            }
            return
        }

        if (estimatedCount > MapTileSources.MAX_OFFLINE_TILES) {
            _state.update {
                it.copy(
                    downloadProgress = OfflineDownloadProgress(
                        statusMessage = "Limite de ${MapTileSources.MAX_OFFLINE_TILES} tiles excedido ($estimatedCount). Reduza o raio ou desmarque Zoom 16.",
                        isError = true
                    )
                )
            }
            return
        }

        if (!isNetworkAvailable(ctx)) {
            _state.update {
                it.copy(
                    downloadProgress = OfflineDownloadProgress(
                        statusMessage = "Sem conexão com a internet para baixar esta região.",
                        isError = true
                    )
                )
            }
            return
        }

        downloadJob?.cancel()
        downloadJob = scope.launch(Dispatchers.IO) {
            val tileProvider = MapTileProviderBasic(ctx, tileSource)
            val tileWriter = SqlTileWriter()
            try {
                val cacheManager = CacheManager(tileProvider, tileWriter, minZoom, maxZoom)
                val osmBb = bounds.toOsmBoundingBox()

                val allTiles = ArrayList<Long>(estimatedCount)
                for (zoom in minZoom..maxZoom) {
                    ensureActive()
                    val zoomTiles = CacheManager.getTilesCoverage(osmBb, zoom)
                    for (tileIdx in zoomTiles) {
                        if (allTiles.size >= MapTileSources.MAX_OFFLINE_TILES) break
                        allTiles += tileIdx
                    }
                    if (allTiles.size >= MapTileSources.MAX_OFFLINE_TILES) break
                }

                val total = allTiles.size
                if (total == 0) {
                    _state.update {
                        it.copy(
                            downloadProgress = OfflineDownloadProgress(
                                statusMessage = "Nenhum tile encontrado para a área selecionada.",
                                isError = true
                            )
                        )
                    }
                    return@launch
                }

                _state.update {
                    it.copy(
                        downloadProgress = OfflineDownloadProgress(
                            isDownloading = true,
                            regionName = cleanName,
                            completedTiles = 0,
                            totalTiles = total,
                            statusMessage = "Baixando mapa \"$cleanName\"..."
                        )
                    )
                }

                var completed = 0
                var failed = 0
                for (tileIndex in allTiles) {
                    ensureActive()
                    val alreadyCached = try {
                        tileWriter.exists(tileSource, tileIndex)
                    } catch (_: Exception) {
                        false
                    }
                    if (!alreadyCached) {
                        val ok = try {
                            cacheManager.loadTile(tileSource, tileIndex)
                        } catch (_: Exception) {
                            false
                        }
                        if (!ok) failed++
                    }
                    completed++

                    if (completed == total || completed % 4 == 0) {
                        val snapCompleted = completed
                        val snapFailed = failed
                        _state.update {
                            it.copy(
                                downloadProgress = it.downloadProgress.copy(
                                    completedTiles = snapCompleted,
                                    failedTiles = snapFailed
                                )
                            )
                        }
                    }
                }

                // Tiles finished! Now collect offline POIs via Overpass API (resilient: never fails map save)
                val regionId = UUID.randomUUID().toString()
                _state.update {
                    it.copy(
                        downloadProgress = it.downloadProgress.copy(
                            completedTiles = total,
                            totalTiles = total,
                            statusMessage = "Coletando locais offline (postos, oficinas, hospitais)..."
                        )
                    )
                }

                val poiResult = OverpassPoiClient.fetchPoisForRegion(ctx, regionId, bounds)
                val downloadedPois = poiResult.getOrNull()
                val poiFetchFailed = downloadedPois == null
                val savedPoiCount = downloadedPois?.size ?: 0

                if (downloadedPois != null) {
                    OfflinePoiStorage.saveRegionPois(ctx, regionId, downloadedPois)
                }

                val estMb = MapTileSources.estimateSizeMb(total, style)
                val record = OfflineRegionRecord(
                    id = regionId,
                    nome = cleanName,
                    boundingBox = bounds,
                    minZoom = minZoom,
                    maxZoom = maxZoom,
                    tileCount = total,
                    tamanhoEstimadoMb = estMb,
                    dataCriacao = System.currentTimeMillis(),
                    tileStyleName = style.name,
                    poiCount = savedPoiCount,
                    poiFetchFailed = poiFetchFailed
                )

                val updatedRegions = listOf(record) + _state.value.savedRegions
                repository?.saveRegions(updatedRegions)
                val allLoadedPois = OfflinePoiStorage.loadAllSavedPois(ctx, updatedRegions.map { it.id })

                val finalMessage = when {
                    poiFetchFailed -> {
                        "Mapa \"$cleanName\" salvo ($total tiles). Locais não baixados agora — use \"Tentar baixar locais novamente\" em Regiões Salvas."
                    }
                    failed == 0 -> {
                        "\"$cleanName\" salva com sucesso ($total tiles • $savedPoiCount locais offline)!"
                    }
                    else -> {
                        "\"$cleanName\" salva (${total - failed}/$total tiles • $savedPoiCount locais)."
                    }
                }

                _state.update {
                    it.copy(
                        savedRegions = updatedRegions,
                        loadedPois = allLoadedPois,
                        downloadProgress = OfflineDownloadProgress(
                            isDownloading = false,
                            regionName = cleanName,
                            completedTiles = total,
                            totalTiles = total,
                            failedTiles = failed,
                            isCompleted = true,
                            statusMessage = finalMessage
                        )
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        downloadProgress = OfflineDownloadProgress(
                            isDownloading = false,
                            isError = true,
                            statusMessage = "Erro ao baixar região: ${e.localizedMessage ?: "tente novamente"}"
                        )
                    )
                }
            } finally {
                try {
                    tileWriter.onDetach()
                } catch (_: Exception) {
                }
                try {
                    tileProvider.detach()
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun isNetworkAvailable(context: Context): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            false
        }
    }
}
