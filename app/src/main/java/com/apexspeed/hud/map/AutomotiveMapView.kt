package com.apexspeed.hud.map

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.BitmapDrawable
import android.view.MotionEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.LocalGroceryStore
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.LocalPolice
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.apexspeed.hud.model.TelemetryUiState
import com.apexspeed.hud.ui.theme.ApexColors
import com.apexspeed.hud.ui.theme.OrbitronFamily
import com.apexspeed.hud.ui.theme.RajdhaniFamily
import com.apexspeed.hud.ui.theme.ShareTechMonoFamily
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.FolderOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import kotlin.math.abs
import kotlin.math.roundToInt

private val MapBtnBg = Color(0xE0080B12)
private val MapBtnBorder = Color(0xFF1E2636)
private const val MIN_ZOOM_FOR_NORMAL_POIS = 11.8
private const val MAX_VISIBLE_POIS_ON_MAP = 90

fun poiCategoryIcon(category: PoiCategory): ImageVector = when (category) {
    PoiCategory.FUEL -> Icons.Rounded.LocalGasStation
    PoiCategory.REPAIR -> Icons.Rounded.Build
    PoiCategory.HOSPITAL -> Icons.Rounded.LocalHospital
    PoiCategory.MARKET_PHARMACY -> Icons.Rounded.LocalGroceryStore
    PoiCategory.POLICE -> Icons.Rounded.LocalPolice
}

fun poiCategoryColor(category: PoiCategory): Color = when (category) {
    PoiCategory.FUEL -> ApexColors.ClassicAmber
    PoiCategory.REPAIR -> ApexColors.CopaOrange
    PoiCategory.HOSPITAL -> ApexColors.RacingRedHot
    PoiCategory.MARKET_PHARMACY -> ApexColors.NeonGreen
    PoiCategory.POLICE -> ApexColors.IceBlue
}

fun poiFilterIcon(mode: PoiFilterMode): ImageVector = when (mode) {
    PoiFilterMode.HIDE -> Icons.Rounded.VisibilityOff
    PoiFilterMode.ALL -> Icons.Rounded.Apps
    PoiFilterMode.FUEL -> Icons.Rounded.LocalGasStation
    PoiFilterMode.REPAIR -> Icons.Rounded.Build
    PoiFilterMode.HOSPITAL -> Icons.Rounded.LocalHospital
    PoiFilterMode.MARKET_PHARMACY -> Icons.Rounded.LocalGroceryStore
    PoiFilterMode.POLICE -> Icons.Rounded.LocalPolice
}

/**
 * Interactive OSMdroid GPS map component with:
 * - CartoDB Dark Matter default style (+ OSM Streets & Esri Satellite toggle)
 * - Vector navigation arrow tracking GPS bearing + cyan breadcrumb trail
 * - Offline POI markers with category filter chips, zoom-level clutter guard, & detail card
 * - Dashed reference line between car GPS and highlighted destination
 * - Quick Offline Search button (🔍) + Follow Car / Layer / Offline Maps buttons
 * - Proper Lifecycle onResume/onPause/onDetach and pager swipe isolation
 */
@SuppressLint("ClickableViewAccessibility")
@Composable
fun AutomotiveMapView(
    telemetryState: TelemetryUiState,
    mapState: MapUiState,
    topControlsInset: Dp,
    filterChipsTopInset: Dp,
    bottomControlsInset: Dp,
    onToggleFollowCar: () -> Unit,
    onDisableFollowCar: () -> Unit,
    onCycleTileStyle: () -> Unit,
    onOpenOfflineManager: () -> Unit,
    onOpenOfflineSearch: () -> Unit,
    onSelectPoiFilter: (PoiFilterMode) -> Unit,
    onSelectPoi: (OfflinePoi?) -> Unit,
    onHighlightPoi: (OfflinePoi) -> Unit,
    onClearHighlightedPoi: () -> Unit,
    onViewportChanged: (RegionBoundingBox, Double, Double) -> Unit,
    onConsumePendingFocus: () -> Unit,
    onConsumePendingFocusPoint: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var currentZoom by remember { mutableDoubleStateOf(15.5) }

    // Mandatory OSMdroid config initialization BEFORE creating MapView
    val mapObjects = remember(context) {
        OsmMapConfig.initialize(context)
        val view = MapView(context).apply {
            setBackgroundColor(android.graphics.Color.rgb(8, 11, 18))
            setTileSource(MapTileSources.forStyle(mapState.tileStyle))
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            minZoomLevel = 4.0
            maxZoomLevel = 19.0
            isHorizontalMapRepetitionEnabled = true
            isVerticalMapRepetitionEnabled = false
            controller.setZoom(15.5)
            val startLat = telemetryState.latitude ?: mapState.currentCenterLat
            val startLon = telemetryState.longitude ?: mapState.currentCenterLon
            controller.setCenter(GeoPoint(startLat, startLon))
        }

        val trailLine = Polyline(view).apply {
            outlinePaint.color = android.graphics.Color.argb(195, 40, 216, 255)
            outlinePaint.strokeWidth = 7f
            outlinePaint.strokeCap = Paint.Cap.ROUND
            outlinePaint.strokeJoin = Paint.Join.ROUND
            outlinePaint.isAntiAlias = true
            infoWindow = null
        }

        val referenceLine = Polyline(view).apply {
            outlinePaint.color = android.graphics.Color.argb(235, 255, 193, 69)
            outlinePaint.strokeWidth = 6f
            outlinePaint.strokeCap = Paint.Cap.ROUND
            outlinePaint.pathEffect = DashPathEffect(floatArrayOf(22f, 14f), 0f)
            outlinePaint.isAntiAlias = true
            infoWindow = null
            isVisible = false
        }

        val poiFolder = FolderOverlay()

        val carMarker = Marker(view).apply {
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            icon = createCarArrowDrawable(context)
            isFlat = true
            infoWindow = null
            setOnMarkerClickListener { _, _ -> true }
        }

        // Layer order: trail -> dashed destination reference -> POI markers -> car arrow on top
        view.overlays.add(trailLine)
        view.overlays.add(referenceLine)
        view.overlays.add(poiFolder)
        view.overlays.add(carMarker)

        val categoryDrawables = PoiCategory.entries.associateWith { cat ->
            createPoiMarkerDrawable(context, cat, highlighted = false)
        }
        val highlightedDrawables = PoiCategory.entries.associateWith { cat ->
            createPoiMarkerDrawable(context, cat, highlighted = true)
        }

        MapViewHolder(
            mapView = view,
            trailLine = trailLine,
            referenceLine = referenceLine,
            poiFolder = poiFolder,
            carMarker = carMarker,
            categoryDrawables = categoryDrawables,
            highlightedDrawables = highlightedDrawables
        )
    }

    // Properly wire Activity/Composable Lifecycle (onResume / onPause / onDetach)
    DisposableEffect(lifecycleOwner, mapObjects) {
        val mapView = mapObjects.mapView
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        mapView.onResume()

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onDetach()
        }
    }

    // Keep MapListener reporting visible bounds + zoom & touch listener isolating gestures from HorizontalPager
    DisposableEffect(mapObjects) {
        val mapView = mapObjects.mapView
        var downX = 0f
        var downY = 0f

        mapView.setOnTouchListener { v, event ->
            v.parent?.requestDisallowInterceptTouchEvent(true)
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.x
                    downY = event.y
                }
                MotionEvent.ACTION_MOVE -> {
                    if (abs(event.x - downX) > 18f || abs(event.y - downY) > 18f) {
                        onDisableFollowCar()
                    }
                }
            }
            false
        }

        val listener = object : MapListener {
            private fun publishBounds() {
                currentZoom = mapView.zoomLevelDouble
                val bb = mapView.boundingBox ?: return
                val center = mapView.mapCenter
                if (bb.latNorth != bb.latSouth && bb.lonEast != bb.lonWest) {
                    onViewportChanged(
                        RegionBoundingBox(
                            north = bb.latNorth,
                            south = bb.latSouth,
                            east = bb.lonEast,
                            west = bb.lonWest
                        ),
                        center.latitude,
                        center.longitude
                    )
                }
            }

            override fun onScroll(event: ScrollEvent?): Boolean {
                publishBounds()
                return false
            }

            override fun onZoom(event: ZoomEvent?): Boolean {
                publishBounds()
                return false
            }
        }
        mapView.addMapListener(listener)

        onDispose {
            mapView.setOnTouchListener(null)
            mapView.removeMapListener(listener)
        }
    }

    // Handle "Ir para Região" one-shot camera focus
    LaunchedEffect(mapState.pendingFocusBounds) {
        val target = mapState.pendingFocusBounds ?: return@LaunchedEffect
        val mapView = mapObjects.mapView
        mapView.post {
            try {
                mapView.zoomToBoundingBox(target.toOsmBoundingBox(), true, 48)
            } catch (_: Exception) {
                mapView.controller.animateTo(GeoPoint(target.centerLat, target.centerLon))
            }
        }
        onConsumePendingFocus()
    }

    // Handle "Destacar no Mapa" / search selection one-shot point focus
    LaunchedEffect(mapState.pendingFocusPoint) {
        val pt = mapState.pendingFocusPoint ?: return@LaunchedEffect
        val mapView = mapObjects.mapView
        mapView.post {
            val targetZoom = mapView.zoomLevelDouble.coerceAtLeast(15.2)
            mapView.controller.setZoom(targetZoom)
            mapView.controller.animateTo(GeoPoint(pt.first, pt.second))
        }
        onConsumePendingFocusPoint()
    }

    // Handle explicit recenter trigger
    LaunchedEffect(mapState.pendingRecenterTick) {
        if (mapState.pendingRecenterTick > 0) {
            val lat = telemetryState.latitude
            val lon = telemetryState.longitude
            if (lat != null && lon != null) {
                mapObjects.mapView.controller.animateTo(GeoPoint(lat, lon))
            }
        }
    }

    // Compute visible offline POIs cleanly outside draw loop (respects filter, zoom guard, viewport, and highlight)
    val visiblePois = remember(
        mapState.loadedPois,
        mapState.poiFilterMode,
        mapState.highlightedPoi,
        mapState.selectedPoi,
        mapState.currentVisibleBounds,
        mapState.currentCenterLat,
        mapState.currentCenterLon,
        currentZoom
    ) {
        val result = ArrayList<OfflinePoi>(MAX_VISIBLE_POIS_ON_MAP + 2)
        val addedIds = HashSet<String>()

        // Always keep highlighted & selected POIs visible regardless of zoom or filter
        mapState.highlightedPoi?.let {
            if (addedIds.add(it.id)) result += it
        }
        mapState.selectedPoi?.let {
            if (addedIds.add(it.id)) result += it
        }

        if (mapState.poiFilterMode != PoiFilterMode.HIDE && currentZoom >= MIN_ZOOM_FOR_NORMAL_POIS) {
            val filterCategory = mapState.poiFilterMode.category
            val bounds = mapState.currentVisibleBounds
            val centerLat = mapState.currentCenterLat
            val centerLon = mapState.currentCenterLon

            val candidates = mapState.loadedPois.filter { poi ->
                if (poi.id in addedIds) return@filter false
                if (filterCategory != null && poi.categoria != filterCategory) return@filter false
                if (bounds != null) {
                    val latMargin = (bounds.north - bounds.south).coerceAtLeast(0.01) * 0.25
                    val lonMargin = (bounds.east - bounds.west).coerceAtLeast(0.01) * 0.25
                    poi.lat in (bounds.south - latMargin)..(bounds.north + latMargin) &&
                        poi.lon in (bounds.west - lonMargin)..(bounds.east + lonMargin)
                } else {
                    true
                }
            }

            val limited = if (candidates.size > MAX_VISIBLE_POIS_ON_MAP) {
                candidates
                    .sortedBy { PoiDistanceUtils.distanceKm(centerLat, centerLon, it.lat, it.lon) }
                    .take(MAX_VISIBLE_POIS_ON_MAP)
            } else {
                candidates
            }
            result.addAll(limited)
        }
        result
    }

    Box(modifier = modifier.background(Color(0xFF080B12))) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { mapObjects.mapView },
            update = { view ->
                // 1. Offline / Online tile data connection
                val useNetwork = !mapState.forceOfflineMode && mapState.isDeviceOnline
                if (view.useDataConnection() != useNetwork) {
                    view.setUseDataConnection(useNetwork)
                }

                // 2. Tile source (CartoDB Dark Matter / OSM Streets / Esri Satellite)
                val desiredSource = MapTileSources.forStyle(mapState.tileStyle)
                if (view.tileProvider.tileSource.name() != desiredSource.name()) {
                    view.setTileSource(desiredSource)
                }

                // 3. Cyan breadcrumb trail
                val points = telemetryState.trackPoints
                if (points.size >= 2) {
                    mapObjects.trailLine.setPoints(points.map { GeoPoint(it.latitude, it.longitude) })
                    mapObjects.trailLine.isVisible = true
                } else {
                    mapObjects.trailLine.isVisible = false
                }

                // 4. Dashed reference line between car GPS and highlighted destination POI
                val lat = telemetryState.latitude
                val lon = telemetryState.longitude
                val highlighted = mapState.highlightedPoi
                if (highlighted != null && lat != null && lon != null) {
                    mapObjects.referenceLine.setPoints(
                        listOf(GeoPoint(lat, lon), GeoPoint(highlighted.lat, highlighted.lon))
                    )
                    mapObjects.referenceLine.isVisible = true
                } else {
                    mapObjects.referenceLine.isVisible = false
                }

                // 5. Sync offline POI markers ONLY when visible set or highlighted/selected changes
                val signature = buildString {
                    append(highlighted?.id.orEmpty()).append('|')
                    append(mapState.selectedPoi?.id.orEmpty()).append('|')
                    visiblePois.forEach { append(it.id).append(',') }
                }
                if (mapObjects.lastPoiSignature != signature) {
                    mapObjects.lastPoiSignature = signature
                    val existingItems = mapObjects.poiFolder.items.toList()
                    existingItems.forEach { mapObjects.poiFolder.remove(it) }

                    for (poi in visiblePois) {
                        val isTarget = poi.id == highlighted?.id || poi.id == mapState.selectedPoi?.id
                        val drawable = if (isTarget) {
                            mapObjects.highlightedDrawables[poi.categoria]
                        } else {
                            mapObjects.categoryDrawables[poi.categoria]
                        }
                        val marker = Marker(view).apply {
                            position = GeoPoint(poi.lat, poi.lon)
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                            icon = drawable
                            infoWindow = null
                            setOnMarkerClickListener { _, _ ->
                                onSelectPoi(poi)
                                true
                            }
                        }
                        mapObjects.poiFolder.add(marker)
                    }
                }

                // 6. Car navigation arrow marker + bearing rotation
                if (lat != null && lon != null) {
                    val carPoint = GeoPoint(lat, lon)
                    mapObjects.carMarker.position = carPoint
                    // OSMdroid Marker draws flat icons with canvas.rotate(-mBearing) -> pass -bearing for CW North heading
                    mapObjects.carMarker.rotation = -telemetryState.bearingDegrees
                    mapObjects.carMarker.isEnabled = true

                    if (mapState.followCar) {
                        view.controller.setCenter(carPoint)
                    }
                } else {
                    mapObjects.carMarker.isEnabled = false
                }

                view.invalidate()
            }
        )

        // Top discreet POI Filter Chips strip (Ocultar | Todos | Postos | Oficinas | Hospitais | Mercados | Polícia)
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(top = filterChipsTopInset, start = 12.dp, end = 12.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PoiFilterMode.entries.forEach { mode ->
                val selected = mapState.poiFilterMode == mode
                val accent = mode.category?.let { poiCategoryColor(it) }
                    ?: if (mode == PoiFilterMode.HIDE) ApexColors.MutedText else ApexColors.IceBlue
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) Color(0xEC131C2B) else MapBtnBg)
                        .border(
                            width = 1.dp,
                            color = if (selected) accent.copy(alpha = 0.72f) else MapBtnBorder,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .clickable { onSelectPoiFilter(mode) }
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = poiFilterIcon(mode),
                        contentDescription = mode.label,
                        tint = if (selected) accent else Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = mode.label,
                        style = TextStyle(
                            fontFamily = ShareTechMonoFamily,
                            fontSize = 9.sp,
                            letterSpacing = 0.3.sp,
                            color = if (selected) Color.White else ApexColors.MutedText
                        )
                    )
                }
            }
        }

        // Top-right status badges: Offline status and/or quick "Limpar Destaque" pill
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = topControlsInset + 6.dp, end = 12.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (mapState.forceOfflineMode || !mapState.isDeviceOnline) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(MapBtnBg)
                        .border(1.dp, ApexColors.ClassicAmber.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                        .clickable { onOpenOfflineManager() }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudOff,
                        contentDescription = null,
                        tint = ApexColors.ClassicAmber,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = if (mapState.forceOfflineMode) "OFFLINE" else "SEM REDE",
                        style = TextStyle(
                            fontFamily = ShareTechMonoFamily,
                            fontSize = 8.8.sp,
                            letterSpacing = 0.5.sp,
                            color = ApexColors.ClassicAmber
                        )
                    )
                }
            }

            if (mapState.highlightedPoi != null && mapState.selectedPoi == null) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xE8241418))
                        .border(1.dp, ApexColors.ClassicAmber.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                        .clickable { onClearHighlightedPoi() }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Limpar destaque",
                        tint = ApexColors.ClassicAmber,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "LIMPAR DESTAQUE",
                        style = TextStyle(
                            fontFamily = ShareTechMonoFamily,
                            fontSize = 8.5.sp,
                            letterSpacing = 0.5.sp,
                            color = Color.White
                        )
                    )
                }
            }
        }

        // Discreet floating OEM map control buttons (right edge: Search 🔍, Follow, Layer, Offline)
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(
                    top = filterChipsTopInset + 32.dp,
                    bottom = bottomControlsInset,
                    end = 12.dp
                ),
            verticalArrangement = Arrangement.spacedBy(7.dp),
            horizontalAlignment = Alignment.End
        ) {
            MapFloatingButton(
                icon = Icons.Rounded.Search,
                label = "BUSCAR",
                active = mapState.highlightedPoi != null,
                accentColor = ApexColors.ClassicAmber,
                onClick = onOpenOfflineSearch
            )

            MapFloatingButton(
                icon = if (mapState.followCar) Icons.Rounded.Navigation else Icons.Rounded.MyLocation,
                label = if (mapState.followCar) "SEGUIR" else "CENTRAR",
                active = mapState.followCar,
                accentColor = ApexColors.IceBlue,
                onClick = onToggleFollowCar
            )

            MapFloatingButton(
                icon = Icons.Rounded.Layers,
                label = mapState.tileStyle.shortLabel,
                active = mapState.tileStyle != MapTileStyle.DARK,
                accentColor = ApexColors.IceBlue,
                onClick = onCycleTileStyle
            )

            MapFloatingButton(
                icon = Icons.Rounded.CloudDownload,
                label = if (mapState.savedRegions.isNotEmpty()) {
                    "OFF (${mapState.savedRegions.size})"
                } else {
                    "OFFLINE"
                },
                active = mapState.forceOfflineMode || mapState.downloadProgress.isDownloading,
                accentColor = if (mapState.downloadProgress.isDownloading) ApexColors.NeonGreen else ApexColors.ClassicAmber,
                onClick = onOpenOfflineManager
            )
        }

        // Compact POI Detail Card at bottom of map when a marker or search result is selected
        val selected = mapState.selectedPoi
        if (selected != null) {
            val refLat = telemetryState.latitude ?: mapState.currentCenterLat
            val refLon = telemetryState.longitude ?: mapState.currentCenterLon
            val distKm = PoiDistanceUtils.distanceKm(refLat, refLon, selected.lat, selected.lon)
            val isAlreadyHighlighted = mapState.highlightedPoi?.id == selected.id

            PoiDetailCard(
                poi = selected,
                formattedDistance = PoiDistanceUtils.formatDistance(distKm),
                isHighlighted = isAlreadyHighlighted,
                onHighlight = { onHighlightPoi(selected) },
                onClearHighlight = onClearHighlightedPoi,
                onClose = { onSelectPoi(null) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(
                        start = 14.dp,
                        end = 76.dp,
                        bottom = bottomControlsInset + 6.dp
                    )
            )
        }
    }
}

@Composable
private fun PoiDetailCard(
    poi: OfflinePoi,
    formattedDistance: String,
    isHighlighted: Boolean,
    onHighlight: () -> Unit,
    onClearHighlight: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = poiCategoryColor(poi.categoria)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xEE090C12))
            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(accent.copy(alpha = 0.16f))
                    .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = poiCategoryIcon(poi.categoria),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = poi.nome,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(
                        fontFamily = RajdhaniFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = Color.White
                    )
                )
                Text(
                    text = "${poi.categoria.label} • $formattedDistance",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(
                        fontFamily = ShareTechMonoFamily,
                        fontSize = 9.5.sp,
                        color = accent
                    )
                )
            }

            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(Color(0xFF131926))
                    .clickable { onClose() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Fechar detalhe",
                    tint = ApexColors.MutedText,
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isHighlighted) Color(0xFF28171A) else Color(0xFF132234))
                    .border(
                        1.dp,
                        if (isHighlighted) ApexColors.ClassicAmber.copy(alpha = 0.65f) else ApexColors.IceBlue.copy(alpha = 0.65f),
                        RoundedCornerShape(8.dp)
                    )
                    .clickable {
                        if (isHighlighted) onClearHighlight() else onHighlight()
                    }
                    .padding(vertical = 7.dp, horizontal = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isHighlighted) Icons.Rounded.Close else Icons.Rounded.NearMe,
                    contentDescription = null,
                    tint = if (isHighlighted) ApexColors.ClassicAmber else ApexColors.IceBlue,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isHighlighted) "LIMPAR DESTAQUE" else "DESTACAR NO MAPA",
                    style = TextStyle(
                        fontFamily = ShareTechMonoFamily,
                        fontSize = 9.5.sp,
                        letterSpacing = 0.6.sp,
                        color = Color.White
                    )
                )
            }
        }
    }
}

@Composable
private fun MapFloatingButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(56.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MapBtnBg)
            .border(
                width = 1.dp,
                color = if (active) accentColor.copy(alpha = 0.55f) else MapBtnBorder,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable { onClick() }
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) accentColor else Color.White.copy(alpha = 0.88f),
            modifier = Modifier.size(17.dp)
        )
        Text(
            text = label,
            maxLines = 1,
            style = TextStyle(
                fontFamily = ShareTechMonoFamily,
                fontSize = 7.8.sp,
                letterSpacing = 0.4.sp,
                color = if (active) Color.White else ApexColors.MutedText
            )
        )
        Box(
            modifier = Modifier
                .width(18.dp)
                .height(2.dp)
                .background(if (active) accentColor else Color.Transparent)
        )
    }
}

/**
 * Compact translucent dark-glass speed HUD card shown in the upper corner during
 * Fullscreen Map + Compact HUD mode.
 */
@Composable
fun CompactMapSpeedHudCard(
    state: TelemetryUiState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val speedColor = if (state.isOverSpeed) ApexColors.RacingRedHot else Color.White

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xDC080B12))
            .border(
                width = 1.dp,
                color = if (state.isOverSpeed) ApexColors.RacingRedHot.copy(alpha = 0.75f) else Color(0xFF1E2636),
                shape = RoundedCornerShape(14.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = state.speedKmh.roundToInt().toString(),
                style = TextStyle(
                    fontFamily = OrbitronFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = 38.sp,
                    color = speedColor,
                    fontFeatureSettings = "tnum"
                )
            )
            Column(
                modifier = Modifier.padding(bottom = 5.dp),
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = "KM/H",
                    style = TextStyle(
                        fontFamily = ShareTechMonoFamily,
                        fontSize = 9.sp,
                        letterSpacing = 1.sp,
                        color = ApexColors.MutedText
                    )
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (state.gear == 0) "N" else "M${state.gear}",
                        style = TextStyle(
                            fontFamily = RajdhaniFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = ApexColors.IceBlue,
                            fontFeatureSettings = "tnum"
                        )
                    )
                    if (state.speedLimit.kmh > 0) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(
                                    if (state.isOverSpeed) ApexColors.RacingRed else Color(0xFF151C2A)
                                )
                                .border(1.dp, ApexColors.RacingRedHot, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = state.speedLimit.kmh.toString(),
                                style = TextStyle(
                                    fontFamily = ShareTechMonoFamily,
                                    fontSize = 7.sp,
                                    color = Color.White
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

private class MapViewHolder(
    val mapView: MapView,
    val trailLine: Polyline,
    val referenceLine: Polyline,
    val poiFolder: FolderOverlay,
    val carMarker: Marker,
    val categoryDrawables: Map<PoiCategory, BitmapDrawable>,
    val highlightedDrawables: Map<PoiCategory, BitmapDrawable>,
    var lastPoiSignature: String = ""
)

/**
 * Generates distinct, crisp dark-OLED automotive marker icons per POI category.
 */
private fun createPoiMarkerDrawable(
    context: Context,
    category: PoiCategory,
    highlighted: Boolean
): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val baseDp = if (highlighted) 32f else 24f
    val sizePx = (baseDp * density).roundToInt().coerceAtLeast(36)
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val cx = sizePx / 2f
    val cy = sizePx / 2f
    val r = sizePx * 0.42f

    val accentArgb = when (category) {
        PoiCategory.FUEL -> android.graphics.Color.rgb(255, 165, 36)
        PoiCategory.REPAIR -> android.graphics.Color.rgb(255, 118, 36)
        PoiCategory.HOSPITAL -> android.graphics.Color.rgb(255, 62, 82)
        PoiCategory.MARKET_PHARMACY -> android.graphics.Color.rgb(34, 211, 139)
        PoiCategory.POLICE -> android.graphics.Color.rgb(56, 178, 255)
    }

    if (highlighted) {
        val outerGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(120, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = (2.2f * density).coerceAtLeast(2.5f)
        }
        canvas.drawCircle(cx, cy, r * 1.12f, outerGlow)
    }

    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(235, 10, 14, 22)
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy, r, bgPaint)

    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accentArgb
        style = Paint.Style.STROKE
        strokeWidth = ((if (highlighted) 2.2f else 1.7f) * density).coerceAtLeast(2f)
    }
    canvas.drawCircle(cx, cy, r, borderPaint)

    // Clean high-contrast category glyph (P / O / + / M / ★)
    val glyph = when (category) {
        PoiCategory.FUEL -> "P"
        PoiCategory.REPAIR -> "O"
        PoiCategory.HOSPITAL -> "+"
        PoiCategory.MARKET_PHARMACY -> "M"
        PoiCategory.POLICE -> "★"
    }
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (highlighted) android.graphics.Color.WHITE else accentArgb
        textAlign = Paint.Align.CENTER
        textSize = sizePx * (if (category == PoiCategory.HOSPITAL) 0.56f else 0.44f)
        isFakeBoldText = true
    }
    val textY = cy - (textPaint.descent() + textPaint.ascent()) / 2f
    canvas.drawText(glyph, cx, textY, textPaint)

    return BitmapDrawable(context.resources, bitmap)
}

/**
 * Generates a crisp automotive navigation arrow BitmapDrawable pointing North (0°).
 */
private fun createCarArrowDrawable(context: Context): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val sizePx = (34f * density).roundToInt().coerceAtLeast(48)
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val cx = sizePx / 2f
    val cy = sizePx / 2f
    val r = sizePx * 0.42f

    val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(185, 8, 11, 18)
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy, r * 1.05f, haloPaint)

    val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(210, 40, 216, 255)
        style = Paint.Style.STROKE
        strokeWidth = (1.6f * density).coerceAtLeast(2f)
    }
    canvas.drawCircle(cx, cy, r * 1.0f, ringPaint)

    val arrowPath = Path().apply {
        moveTo(cx, cy - r * 0.72f)
        lineTo(cx + r * 0.56f, cy + r * 0.58f)
        lineTo(cx, cy + r * 0.24f)
        lineTo(cx - r * 0.56f, cy + r * 0.58f)
        close()
    }

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.rgb(40, 216, 255)
        style = Paint.Style.FILL
    }
    canvas.drawPath(arrowPath, fillPaint)

    val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = (1.2f * density).coerceAtLeast(1.5f)
        strokeJoin = Paint.Join.ROUND
    }
    canvas.drawPath(arrowPath, highlightPaint)

    return BitmapDrawable(context.resources, bitmap)
}
