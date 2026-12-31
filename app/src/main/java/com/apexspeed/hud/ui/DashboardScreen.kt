package com.apexspeed.hud.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.apexspeed.hud.dashcam.DashcamLayoutMode
import com.apexspeed.hud.dashcam.DashcamResolution
import com.apexspeed.hud.dashcam.DashcamSettingsSheet
import com.apexspeed.hud.dashcam.DashcamSplitMode
import com.apexspeed.hud.dashcam.DashcamUiState
import com.apexspeed.hud.dashcam.DraggableFloatingWindow
import com.apexspeed.hud.dashcam.FloatingMiniSpeedometer
import com.apexspeed.hud.dashcam.PersistentCameraHost
import com.apexspeed.hud.dashcam.SpeedoScaleOption
import com.apexspeed.hud.map.AutomotiveMapView
import com.apexspeed.hud.map.CompactMapSpeedHudCard
import com.apexspeed.hud.map.MapDisplayMode
import com.apexspeed.hud.map.MapUiState
import com.apexspeed.hud.map.OfflineMapsDialog
import com.apexspeed.hud.map.OfflinePoi
import com.apexspeed.hud.map.OfflinePoiSearchDialog
import com.apexspeed.hud.map.OfflineRegionRecord
import com.apexspeed.hud.map.PoiFilterMode
import com.apexspeed.hud.map.RegionBoundingBox
import com.apexspeed.hud.media.MediaPlayerUiState
import com.apexspeed.hud.model.GaugeStyle
import com.apexspeed.hud.model.OperatingMode
import com.apexspeed.hud.model.TelemetryUiState
import com.apexspeed.hud.ui.components.AutoHideControlBar
import com.apexspeed.hud.ui.components.AutomotiveMediaPlayerCard
import com.apexspeed.hud.ui.components.BottomTelemetryStrip
import com.apexspeed.hud.ui.components.SimulatorActionControls
import com.apexspeed.hud.ui.components.TopTelemetryBadges
import com.apexspeed.hud.ui.gauges.AudiRsCockpitGauge
import com.apexspeed.hud.ui.gauges.CopaTurboAnalogGauge
import com.apexspeed.hud.ui.gauges.CyberpunkQuadraAnalogGauge
import com.apexspeed.hud.ui.gauges.JdmSupraGauge
import com.apexspeed.hud.ui.gauges.MuscleV8ChromeAnalogGauge
import com.apexspeed.hud.ui.gauges.NfsNeonAnalogGauge
import com.apexspeed.hud.ui.gauges.OnixGmDigitalGauge
import com.apexspeed.hud.ui.gauges.PorscheGt3Gauge
import com.apexspeed.hud.ui.gauges.SupercarF1Gauge
import com.apexspeed.hud.ui.gauges.TeslaHudGauge
import com.apexspeed.hud.ui.theme.ApexColors
import com.apexspeed.hud.ui.theme.OrbitronFamily
import com.apexspeed.hud.ui.theme.ShareTechMonoFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun DashboardScreen(
    state: TelemetryUiState,
    dashcamState: DashcamUiState,
    mediaState: MediaPlayerUiState,
    mapState: MapUiState,
    onRequestLocationPermission: () -> Unit,
    onToggleSimulationMode: (Boolean) -> Unit,
    onThrottleChanged: (Boolean) -> Unit,
    onToggleAutoDemo: () -> Unit,
    onSelectGauge: (GaugeStyle) -> Unit,
    onToggleOnixColor: () -> Unit,
    onToggleHudMirror: () -> Unit,
    onCycleSpeedLimit: () -> Unit,
    onToggleAlertSound: () -> Unit,
    onToggleEngineSound: () -> Unit,
    onCycleEngineProfile: () -> Unit,
    onResetTrip: () -> Unit,
    onToggleShowMediaPlayer: () -> Unit,
    onMediaPrevious: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onOpenMusicPlayer: () -> Unit,
    onSelectDefaultMusicPlayer: (String?) -> Unit,
    onCycleMapMode: () -> Unit,
    onToggleFollowCar: () -> Unit,
    onDisableFollowCar: () -> Unit,
    onCycleMapStyle: () -> Unit,
    onOpenOfflineMaps: () -> Unit,
    onDismissOfflineMaps: () -> Unit,
    onStartRegionDownload: (String, RegionBoundingBox, Boolean) -> Unit,
    onCancelRegionDownload: () -> Unit,
    onFocusOfflineRegion: (OfflineRegionRecord) -> Unit,
    onRefreshOfflineRegionPois: (OfflineRegionRecord) -> Unit,
    onDeleteOfflineRegion: (String) -> Unit,
    onToggleForceOffline: (Boolean) -> Unit,
    onOpenOfflineSearch: () -> Unit,
    onDismissOfflineSearch: () -> Unit,
    onSelectPoiFilter: (PoiFilterMode) -> Unit,
    onSelectPoi: (OfflinePoi?) -> Unit,
    onHighlightPoi: (OfflinePoi) -> Unit,
    onClearHighlightedPoi: () -> Unit,
    onMapViewportChanged: (RegionBoundingBox, Double, Double) -> Unit,
    onConsumePendingFocus: () -> Unit,
    onConsumePendingFocusPoint: () -> Unit,
    onToggleRecord: () -> Unit,
    onCycleLayout: () -> Unit,
    onSwapPipMode: () -> Unit,
    onCycleFloatingSize: () -> Unit,
    onSelectSpeedoScale: (SpeedoScaleOption) -> Unit,
    onOpenDashcamSettings: () -> Unit,
    onDismissDashcamSettings: () -> Unit,
    onSelectDashcamResolution: (DashcamResolution) -> Unit,
    onToggleDashcamAudio: () -> Unit,
    onSelectDashcamSplitMode: (DashcamSplitMode) -> Unit,
    onClearDashcamError: () -> Unit
) {
    val styles = remember { GaugeStyle.entries }
    val pagerState = rememberPagerState(
        initialPage = state.selectedGauge.ordinal,
        pageCount = { styles.size }
    )
    val coroutineScope = rememberCoroutineScope()

    // Auto-hide OEM control panel after 5 seconds without touch
    var controlsVisible by remember { mutableStateOf(false) }
    var interactionTick by remember { mutableIntStateOf(0) }

    // Brief gauge name banner on swipe/switch
    var showGaugeToast by remember { mutableStateOf(false) }
    var toastStyle by remember { mutableStateOf(state.selectedGauge) }
    var initializedGaugeToast by remember { mutableStateOf(false) }

    // Brief toast for layout switching (Dashcam or Map)
    var showLayoutToast by remember { mutableStateOf(false) }
    var prevLayout by remember { mutableStateOf(dashcamState.layoutMode) }
    var showMapModeToast by remember { mutableStateOf(false) }
    var prevMapMode by remember { mutableStateOf(mapState.displayMode) }

    LaunchedEffect(controlsVisible, interactionTick) {
        if (controlsVisible) {
            delay(5000L)
            controlsVisible = false
        }
    }

    LaunchedEffect(dashcamState.layoutMode) {
        if (dashcamState.layoutMode != prevLayout) {
            prevLayout = dashcamState.layoutMode
            showLayoutToast = true
            delay(1500L)
            showLayoutToast = false
        }
    }

    LaunchedEffect(mapState.displayMode) {
        if (mapState.displayMode != prevMapMode) {
            prevMapMode = mapState.displayMode
            showMapModeToast = true
            delay(1500L)
            showMapModeToast = false
        }
    }

    LaunchedEffect(dashcamState.errorMessage) {
        if (dashcamState.errorMessage != null) {
            delay(3200L)
            onClearDashcamError()
        }
    }

    // Sync pager when DataStore restores saved gauge
    LaunchedEffect(state.selectedGauge) {
        if (pagerState.currentPage != state.selectedGauge.ordinal) {
            pagerState.animateScrollToPage(state.selectedGauge.ordinal)
        }
    }

    // Persist selection and briefly show panel name when user swipes
    LaunchedEffect(pagerState.currentPage) {
        val style = styles[pagerState.currentPage]
        if (style != state.selectedGauge) {
            onSelectGauge(style)
        }
        if (initializedGaugeToast) {
            toastStyle = style
            showGaugeToast = true
            delay(1600L)
            showGaugeToast = false
        } else {
            initializedGaugeToast = true
        }
    }

    // Soft pulsing red border glow when over speed limit
    val infiniteTransition = rememberInfiniteTransition(label = "overspeed")
    val overSpeedPulse by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(420, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    val animatedSpeedoScale by animateFloatAsState(
        targetValue = dashcamState.speedoScale.scale,
        animationSpec = tween(220),
        label = "speedoScale"
    )

    // Reusable 10-gauge HorizontalPager (all 10 gauges preserved intact)
    val speedometerPager: @Composable (Modifier) -> Unit = { pagerModifier ->
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = mapState.displayMode != MapDisplayMode.FULLSCREEN_WITH_HUD,
            modifier = pagerModifier
                .graphicsLayer {
                    scaleX = animatedSpeedoScale
                    scaleY = animatedSpeedoScale
                }
        ) { page ->
            when (styles[page]) {
                GaugeStyle.ONIX_GM -> OnixGmDigitalGauge(
                    state = state,
                    onToggleColorScheme = {
                        interactionTick++
                        onToggleOnixColor()
                    }
                )
                GaugeStyle.AUDI_RS -> AudiRsCockpitGauge(state = state)
                GaugeStyle.PORSCHE_GT3 -> PorscheGt3Gauge(state = state)
                GaugeStyle.SUPERCAR_F1 -> SupercarF1Gauge(state = state)
                GaugeStyle.TESLA_HUD -> TeslaHudGauge(
                    state = state,
                    onCycleSpeedLimit = {
                        interactionTick++
                        onCycleSpeedLimit()
                    }
                )
                GaugeStyle.JDM_SUPRA -> JdmSupraGauge(state = state)
                GaugeStyle.NFS_NEON -> NfsNeonAnalogGauge(state = state)
                GaugeStyle.COPA_TURBO -> CopaTurboAnalogGauge(state = state)
                GaugeStyle.CYBERPUNK_QUADRA -> CyberpunkQuadraAnalogGauge(state = state)
                GaugeStyle.MUSCLE_V8 -> MuscleV8ChromeAnalogGauge(state = state)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ApexColors.OledBlack)
            .graphicsLayer {
                // Full HUD mirror mode for windshield reflection at night
                scaleX = if (state.isHudMirrored) -1f else 1f
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        controlsVisible = !controlsVisible
                        interactionTick++
                    }
                )
            }
    ) {
        // Primary Content Layer: Gauges + Persistent Camera Host + Real GPS Map
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isLandscape = maxWidth > maxHeight
            val mapBottomInset = when {
                state.showMediaPlayer && !isLandscape -> 205.dp
                state.showMediaPlayer && isLandscape -> 104.dp
                else -> 64.dp
            }

            when (mapState.displayMode) {
                MapDisplayMode.NONE -> {
                    // Existing Speedometer + Dashcam layouts (100% preserved)
                    when (dashcamState.layoutMode) {
                        DashcamLayoutMode.SPEEDOMETER_ONLY,
                        DashcamLayoutMode.SPEEDOMETER_WITH_MINI_CAM -> {
                            speedometerPager(
                                Modifier
                                    .fillMaxSize()
                                    .zIndex(0f)
                            )
                        }

                        DashcamLayoutMode.SPLIT_SCREEN -> {
                            if (isLandscape) {
                                val halfW = maxWidth / 2f
                                speedometerPager(
                                    Modifier
                                        .width(halfW)
                                        .fillMaxHeight()
                                        .zIndex(0f)
                                )
                                Box(
                                    modifier = Modifier
                                        .offset(x = halfW)
                                        .width(1.5.dp)
                                        .fillMaxHeight()
                                        .background(Color(0xFF283347))
                                        .zIndex(2f)
                                )
                            } else {
                                val halfH = maxHeight / 2f
                                speedometerPager(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(halfH)
                                        .zIndex(0f)
                                )
                                Box(
                                    modifier = Modifier
                                        .offset(y = halfH)
                                        .fillMaxWidth()
                                        .height(1.5.dp)
                                        .background(Color(0xFF283347))
                                        .zIndex(2f)
                                )
                            }
                        }

                        DashcamLayoutMode.CAMERA_WITH_MINI_SPEEDO -> {
                            // Fullscreen camera occupies zIndex(0f); mini speedometer floats above at zIndex(2f)
                        }
                    }

                    // Single persistent PreviewView across PiP <-> 50/50 <-> CAM
                    if (dashcamState.layoutMode.usesCameraPreview()) {
                        PersistentCameraHost(
                            layoutMode = dashcamState.layoutMode,
                            floatingSize = dashcamState.floatingSize,
                            containerWidth = maxWidth,
                            containerHeight = maxHeight,
                            isLandscape = isLandscape,
                            onCycleSize = {
                                interactionTick++
                                onCycleFloatingSize()
                            },
                            onSwapPip = {
                                interactionTick++
                                onSwapPipMode()
                            }
                        )
                    }

                    // Floating Mini Speedometer overlay in Fullscreen Camera mode (CAM)
                    if (dashcamState.layoutMode == DashcamLayoutMode.CAMERA_WITH_MINI_SPEEDO) {
                        DraggableFloatingWindow(
                            floatingSize = dashcamState.floatingSize,
                            onCycleSize = {
                                interactionTick++
                                onCycleFloatingSize()
                            },
                            onSwapPip = {
                                interactionTick++
                                onSwapPipMode()
                            },
                            modifier = Modifier.zIndex(2f)
                        ) {
                            FloatingMiniSpeedometer(
                                state = state,
                                floatingSize = dashcamState.floatingSize,
                                onPrevGauge = {
                                    interactionTick++
                                    val prevIdx = (state.selectedGauge.ordinal - 1 + styles.size) % styles.size
                                    val prev = styles[prevIdx]
                                    onSelectGauge(prev)
                                    coroutineScope.launch { pagerState.scrollToPage(prevIdx) }
                                },
                                onNextGauge = {
                                    interactionTick++
                                    val nextIdx = (state.selectedGauge.ordinal + 1) % styles.size
                                    val next = styles[nextIdx]
                                    onSelectGauge(next)
                                    coroutineScope.launch { pagerState.scrollToPage(nextIdx) }
                                }
                            )
                        }
                    }
                }

                MapDisplayMode.SPLIT_SCREEN -> {
                    // Half Speedometer + Half Real GPS Map (Map sits outside HorizontalPager -> zero swipe conflict!)
                    if (isLandscape) {
                        val halfW = maxWidth / 2f
                        speedometerPager(
                            Modifier
                                .width(halfW)
                                .fillMaxHeight()
                                .zIndex(0f)
                        )
                        Box(
                            modifier = Modifier
                                .offset(x = halfW)
                                .width(1.5.dp)
                                .fillMaxHeight()
                                .background(Color(0xFF283347))
                                .zIndex(2f)
                        )
                        AutomotiveMapView(
                            telemetryState = state,
                            mapState = mapState,
                            topControlsInset = 60.dp,
                            filterChipsTopInset = 62.dp,
                            bottomControlsInset = mapBottomInset,
                            onToggleFollowCar = onToggleFollowCar,
                            onDisableFollowCar = onDisableFollowCar,
                            onCycleTileStyle = onCycleMapStyle,
                            onOpenOfflineManager = onOpenOfflineMaps,
                            onOpenOfflineSearch = onOpenOfflineSearch,
                            onSelectPoiFilter = onSelectPoiFilter,
                            onSelectPoi = onSelectPoi,
                            onHighlightPoi = onHighlightPoi,
                            onClearHighlightedPoi = onClearHighlightedPoi,
                            onViewportChanged = onMapViewportChanged,
                            onConsumePendingFocus = onConsumePendingFocus,
                            onConsumePendingFocusPoint = onConsumePendingFocusPoint,
                            modifier = Modifier
                                .offset(x = halfW)
                                .width(halfW)
                                .fillMaxHeight()
                                .zIndex(1f)
                        )
                    } else {
                        val halfH = maxHeight / 2f
                        speedometerPager(
                            Modifier
                                .fillMaxWidth()
                                .height(halfH)
                                .zIndex(0f)
                        )
                        Box(
                            modifier = Modifier
                                .offset(y = halfH)
                                .fillMaxWidth()
                                .height(1.5.dp)
                                .background(Color(0xFF283347))
                                .zIndex(2f)
                        )
                        AutomotiveMapView(
                            telemetryState = state,
                            mapState = mapState,
                            topControlsInset = 8.dp,
                            filterChipsTopInset = 8.dp,
                            bottomControlsInset = mapBottomInset,
                            onToggleFollowCar = onToggleFollowCar,
                            onDisableFollowCar = onDisableFollowCar,
                            onCycleTileStyle = onCycleMapStyle,
                            onOpenOfflineManager = onOpenOfflineMaps,
                            onOpenOfflineSearch = onOpenOfflineSearch,
                            onSelectPoiFilter = onSelectPoiFilter,
                            onSelectPoi = onSelectPoi,
                            onHighlightPoi = onHighlightPoi,
                            onClearHighlightedPoi = onClearHighlightedPoi,
                            onViewportChanged = onMapViewportChanged,
                            onConsumePendingFocus = onConsumePendingFocus,
                            onConsumePendingFocusPoint = onConsumePendingFocusPoint,
                            modifier = Modifier
                                .offset(y = halfH)
                                .fillMaxWidth()
                                .height(halfH)
                                .zIndex(1f)
                        )
                    }

                    // Keep floating PiP camera alive if user had PiP enabled while splitting with map
                    if (dashcamState.layoutMode == DashcamLayoutMode.SPEEDOMETER_WITH_MINI_CAM) {
                        PersistentCameraHost(
                            layoutMode = dashcamState.layoutMode,
                            floatingSize = dashcamState.floatingSize,
                            containerWidth = maxWidth,
                            containerHeight = maxHeight,
                            isLandscape = isLandscape,
                            onCycleSize = {
                                interactionTick++
                                onCycleFloatingSize()
                            },
                            onSwapPip = {
                                interactionTick++
                                onSwapPipMode()
                            }
                        )
                    }
                }

                MapDisplayMode.FULLSCREEN_WITH_HUD -> {
                    // Fullscreen Real GPS Map (Compact KM/H HUD rendered cleanly in Safe-Area layer)
                    AutomotiveMapView(
                        telemetryState = state,
                        mapState = mapState,
                        topControlsInset = 64.dp,
                        filterChipsTopInset = 128.dp,
                        bottomControlsInset = mapBottomInset,
                        onToggleFollowCar = onToggleFollowCar,
                        onDisableFollowCar = onDisableFollowCar,
                        onCycleTileStyle = onCycleMapStyle,
                        onOpenOfflineManager = onOpenOfflineMaps,
                        onOpenOfflineSearch = onOpenOfflineSearch,
                        onSelectPoiFilter = onSelectPoiFilter,
                        onSelectPoi = onSelectPoi,
                        onHighlightPoi = onHighlightPoi,
                        onClearHighlightedPoi = onClearHighlightedPoi,
                        onViewportChanged = onMapViewportChanged,
                        onConsumePendingFocus = onConsumePendingFocus,
                        onConsumePendingFocusPoint = onConsumePendingFocusPoint,
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(0f)
                    )
                }
            }
        }

        // Overspeed pulsing crimson screen edge warning
        if (state.isOverSpeed) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(
                        width = 8.dp,
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.Transparent,
                                ApexColors.RacingRed.copy(alpha = overSpeedPulse)
                            )
                        ),
                        shape = RectangleShape
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(
                        width = 3.dp,
                        color = ApexColors.RacingRedHot.copy(alpha = overSpeedPulse)
                    )
            )
        }

        // Safe-Area HUD Overlay Layer (protects all bars from notches, clock, status & nav bars)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .displayCutoutPadding()
        ) {
            val safeWidth = maxWidth

            // Top OEM Telemetry Bar (GPS + single ● REC + MAPA + LAYOUT + Settings + 0-100)
            TopTelemetryBadges(
                state = state,
                dashcamState = dashcamState,
                mapState = mapState,
                onGpsBadgeClick = {
                    interactionTick++
                    when {
                        !state.hasLocationPermission -> onRequestLocationPermission()
                        state.operatingMode == OperatingMode.SIMULATOR -> onToggleSimulationMode(false)
                        else -> controlsVisible = !controlsVisible
                    }
                },
                onToggleRecord = {
                    interactionTick++
                    onToggleRecord()
                },
                onCycleMapMode = {
                    interactionTick++
                    onCycleMapMode()
                },
                onCycleLayout = {
                    interactionTick++
                    onCycleLayout()
                },
                onOpenDashcamSettings = {
                    interactionTick++
                    onOpenDashcamSettings()
                },
                modifier = Modifier.align(Alignment.TopCenter)
            )

            // Compact Speed HUD Card in Fullscreen Map mode (upper-left corner below top bar)
            if (mapState.displayMode == MapDisplayMode.FULLSCREEN_WITH_HUD) {
                CompactMapSpeedHudCard(
                    state = state,
                    onClick = {
                        controlsVisible = !controlsVisible
                        interactionTick++
                    },
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(top = 56.dp, start = 14.dp)
                )
            }

            // Brief floating gauge/layout/map/error banner
            AnimatedVisibility(
                visible = showGaugeToast || showLayoutToast || showMapModeToast || dashcamState.errorMessage != null,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(340)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 52.dp)
            ) {
                val isErr = dashcamState.errorMessage != null
                val titleText = when {
                    isErr -> dashcamState.errorMessage!!.uppercase()
                    showMapModeToast -> "MAPA: ${mapState.displayMode.label.uppercase()}"
                    showLayoutToast -> "LAYOUT: ${dashcamState.layoutMode.label.uppercase()}"
                    else -> "${toastStyle.ordinal + 1}/10  •  ${toastStyle.displayName.uppercase()}"
                }
                val subText = when {
                    isErr -> "DASHCAM"
                    showMapModeToast -> if (dashcamState.isRecording) "GRAVAÇÃO MANTIDA ●" else mapState.tileStyle.label.uppercase()
                    showLayoutToast -> if (dashcamState.isRecording) "GRAVAÇÃO MANTIDA ●" else "PRÉVIA AO VIVO"
                    else -> toastStyle.category
                }
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isErr) Color(0xE6280B10) else Color(0xE6080B12))
                        .border(
                            1.dp,
                            if (isErr) ApexColors.RacingRedHot.copy(alpha = 0.7f) else Color(0xFF1E2636),
                            RoundedCornerShape(10.dp)
                        )
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = titleText,
                        style = TextStyle(
                            fontFamily = OrbitronFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp,
                            letterSpacing = 1.sp,
                            color = Color.White
                        )
                    )
                    Text(
                        text = subText,
                        style = TextStyle(
                            fontFamily = ShareTechMonoFamily,
                            fontSize = 8.sp,
                            letterSpacing = 1.6.sp,
                            color = if (isErr) ApexColors.RacingRedHot else ApexColors.IceBlue
                        )
                    )
                }
            }

            // Bottom Overlay Stack with >= 14.dp horizontal safe margin
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Simulator test buttons ONLY when manually enabled inside menu/settings
                if (state.operatingMode == OperatingMode.SIMULATOR) {
                    SimulatorActionControls(
                        isThrottlePressed = state.isThrottlePressed,
                        isAutoDemoActive = state.isAutoDemoActive,
                        onThrottleChanged = onThrottleChanged,
                        onToggleAutoDemo = {
                            interactionTick++
                            onToggleAutoDemo()
                        },
                        onExitSimMode = {
                            interactionTick++
                            onToggleSimulationMode(false)
                        }
                    )
                }

                // Wide Landscape: side-by-side compact Media Player + Trip Strip to keep gauges huge
                if (state.showMediaPlayer && safeWidth >= 760.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AutomotiveMediaPlayerCard(
                            mediaState = mediaState,
                            onPrevious = onMediaPrevious,
                            onPlayPause = onMediaPlayPause,
                            onNext = onMediaNext,
                            onOpenPlayer = onOpenMusicPlayer,
                            modifier = Modifier.weight(1f)
                        )
                        BottomTelemetryStrip(
                            state = state,
                            onResetTrip = {
                                interactionTick++
                                onResetTrip()
                            },
                            modifier = Modifier.width(292.dp)
                        )
                    }
                } else {
                    // Portrait / Compact Landscape: Large Automotive Media Player right above Trip Strip
                    if (state.showMediaPlayer) {
                        AutomotiveMediaPlayerCard(
                            mediaState = mediaState,
                            onPrevious = onMediaPrevious,
                            onPlayPause = onMediaPlayPause,
                            onNext = onMediaNext,
                            onOpenPlayer = onOpenMusicPlayer
                        )
                    }

                    BottomTelemetryStrip(
                        state = state,
                        onResetTrip = {
                            interactionTick++
                            onResetTrip()
                        }
                    )
                }

                // OEM Auto-Hide Control Panel (hides automatically after 5s)
                AutoHideControlBar(
                    visible = controlsVisible,
                    state = state,
                    speedoScale = dashcamState.speedoScale,
                    mapState = mapState,
                    onInteraction = { interactionTick++ },
                    onCycleMapMode = onCycleMapMode,
                    onOpenOfflineMaps = onOpenOfflineMaps,
                    onToggleSimulationMode = onToggleSimulationMode,
                    onToggleShowMediaPlayer = onToggleShowMediaPlayer,
                    onCycleSpeedLimit = onCycleSpeedLimit,
                    onToggleAlertSound = onToggleAlertSound,
                    onToggleHudMirror = onToggleHudMirror,
                    onToggleEngineSound = onToggleEngineSound,
                    onCycleEngineProfile = onCycleEngineProfile,
                    onSelectSpeedoScale = onSelectSpeedoScale,
                    onOpenSettings = onOpenDashcamSettings,
                    onSelectGauge = { style ->
                        onSelectGauge(style)
                        coroutineScope.launch {
                            pagerState.animateScrollToPage(style.ordinal)
                        }
                    }
                )
            }
        }

        // OEM Dark Glass Settings Modal (Dashcam + Music Player / AURA + Simulation Mode)
        if (dashcamState.showSettingsSheet) {
            DashcamSettingsSheet(
                dashcamState = dashcamState,
                telemetryState = state,
                mediaState = mediaState,
                onDismiss = onDismissDashcamSettings,
                onSelectResolution = onSelectDashcamResolution,
                onToggleAudio = onToggleDashcamAudio,
                onSelectSplitMode = onSelectDashcamSplitMode,
                onToggleShowMediaPlayer = onToggleShowMediaPlayer,
                onSelectDefaultMusicPlayer = onSelectDefaultMusicPlayer,
                onToggleSimulationMode = onToggleSimulationMode
            )
        }

        // Offline Maps Region Manager Modal
        if (mapState.showOfflineManager) {
            OfflineMapsDialog(
                mapState = mapState,
                telemetryState = state,
                onDismiss = onDismissOfflineMaps,
                onStartDownload = onStartRegionDownload,
                onCancelDownload = onCancelRegionDownload,
                onFocusRegion = onFocusOfflineRegion,
                onRefreshRegionPois = onRefreshOfflineRegionPois,
                onDeleteRegion = onDeleteOfflineRegion,
                onToggleForceOffline = onToggleForceOffline
            )
        }

        // 100% Offline POI Quick Search Modal
        if (mapState.showOfflineSearch) {
            OfflinePoiSearchDialog(
                mapState = mapState,
                telemetryState = state,
                onDismiss = onDismissOfflineSearch,
                onSelectResult = { poi -> onHighlightPoi(poi) },
                onOpenOfflineMaps = onOpenOfflineMaps
            )
        }
    }
}
