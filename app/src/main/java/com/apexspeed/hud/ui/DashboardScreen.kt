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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import com.apexspeed.hud.dashcam.DashcamLayoutMode
import com.apexspeed.hud.dashcam.DashcamResolution
import com.apexspeed.hud.dashcam.DashcamSettingsSheet
import com.apexspeed.hud.dashcam.DashcamSplitMode
import com.apexspeed.hud.dashcam.DashcamUiState
import com.apexspeed.hud.dashcam.DraggableFloatingWindow
import com.apexspeed.hud.dashcam.FloatingMiniSpeedometer
import com.apexspeed.hud.dashcam.LiveCameraPreview
import com.apexspeed.hud.dashcam.SpeedoScaleOption
import com.apexspeed.hud.model.GaugeStyle
import com.apexspeed.hud.model.OperatingMode
import com.apexspeed.hud.model.TelemetryUiState
import com.apexspeed.hud.ui.components.AutoHideControlBar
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
    onRequestLocationPermission: () -> Unit,
    onSelectMode: (OperatingMode) -> Unit,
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

    // Auto-hide controls after 5 seconds without touch
    var controlsVisible by remember { mutableStateOf(true) }
    var interactionTick by remember { mutableIntStateOf(0) }

    // Brief gauge name banner on swipe/switch
    var showGaugeToast by remember { mutableStateOf(false) }
    var toastStyle by remember { mutableStateOf(state.selectedGauge) }

    // Brief toast for layout switching
    var showLayoutToast by remember { mutableStateOf(false) }
    var prevLayout by remember { mutableStateOf(dashcamState.layoutMode) }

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
        toastStyle = style
        showGaugeToast = true
        delay(1700L)
        showGaugeToast = false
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

    // Reusable 10-gauge HorizontalPager (untouched gauges!)
    val speedometerPager: @Composable (Modifier) -> Unit = { pagerModifier ->
        HorizontalPager(
            state = pagerState,
            modifier = pagerModifier
                .fillMaxSize()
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
        // 4 Flexible Layout Modes (Zero-cut: Preview attaches/detaches surfaceProvider only)
        when (dashcamState.layoutMode) {
            DashcamLayoutMode.SPEEDOMETER_ONLY -> {
                speedometerPager(Modifier.fillMaxSize())
            }

            DashcamLayoutMode.SPEEDOMETER_WITH_MINI_CAM -> {
                speedometerPager(Modifier.fillMaxSize())

                DraggableFloatingWindow(
                    floatingSize = dashcamState.floatingSize,
                    onCycleSize = {
                        interactionTick++
                        onCycleFloatingSize()
                    },
                    onSwapPip = {
                        interactionTick++
                        onSwapPipMode()
                    }
                ) {
                    LiveCameraPreview(
                        isRecording = dashcamState.isRecording,
                        elapsedText = dashcamState.formattedElapsed,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            DashcamLayoutMode.SPLIT_SCREEN -> {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val isLandscape = maxWidth > maxHeight
                    if (isLandscape) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            ) {
                                speedometerPager(Modifier.fillMaxSize())
                            }
                            Box(
                                modifier = Modifier
                                    .width(2.dp)
                                    .fillMaxHeight()
                                    .background(Color.White.copy(alpha = 0.22f))
                            )
                            LiveCameraPreview(
                                isRecording = dashcamState.isRecording,
                                elapsedText = dashcamState.formattedElapsed,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                    } else {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) {
                                speedometerPager(Modifier.fillMaxSize())
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(2.dp)
                                    .background(Color.White.copy(alpha = 0.22f))
                            )
                            LiveCameraPreview(
                                isRecording = dashcamState.isRecording,
                                elapsedText = dashcamState.formattedElapsed,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            )
                        }
                    }
                }
            }

            DashcamLayoutMode.CAMERA_WITH_MINI_SPEEDO -> {
                // Fullscreen Dashcam + Draggable Translucent Dark-Glass Mini Speedometer
                LiveCameraPreview(
                    isRecording = dashcamState.isRecording,
                    elapsedText = dashcamState.formattedElapsed,
                    modifier = Modifier.fillMaxSize()
                )

                DraggableFloatingWindow(
                    floatingSize = dashcamState.floatingSize,
                    onCycleSize = {
                        interactionTick++
                        onCycleFloatingSize()
                    },
                    onSwapPip = {
                        interactionTick++
                        onSwapPipMode()
                    }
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

        // Top discreet status badges (GPS Signal + REC/LAYOUT/Settings + 0-100 Drag Timer)
        TopTelemetryBadges(
            state = state,
            dashcamState = dashcamState,
            onRequestGpsOrToggle = {
                interactionTick++
                if (!state.hasLocationPermission) {
                    onRequestLocationPermission()
                } else {
                    onSelectMode(
                        if (state.operatingMode == OperatingMode.GPS) OperatingMode.SIMULATOR
                        else OperatingMode.GPS
                    )
                }
            },
            onToggleRecord = {
                interactionTick++
                onToggleRecord()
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

        // Brief floating gauge/layout/error banner
        AnimatedVisibility(
            visible = showGaugeToast || showLayoutToast || dashcamState.errorMessage != null,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(380)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 48.dp)
        ) {
            val isErr = dashcamState.errorMessage != null
            val titleText = when {
                isErr -> dashcamState.errorMessage!!.uppercase()
                showLayoutToast -> "LAYOUT: ${dashcamState.layoutMode.label.uppercase()}"
                else -> "${toastStyle.ordinal + 1}/10  •  ${toastStyle.displayName.uppercase()}"
            }
            val subText = when {
                isErr -> "DASHCAM"
                showLayoutToast -> if (dashcamState.isRecording) "GRAVAÇÃO MANTIDA ●" else "PRÉVIA AO VIVO"
                else -> toastStyle.category
            }
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (isErr) Color(0xCC2A090D) else Color(0xB8080D16))
                    .border(
                        1.dp,
                        if (isErr) ApexColors.RacingRedHot else ApexColors.IceBlue.copy(alpha = 0.4f),
                        RoundedCornerShape(50)
                    )
                    .padding(horizontal = 16.dp, vertical = 5.dp),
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
                        letterSpacing = 1.8.sp,
                        color = if (isErr) ApexColors.RacingRedHot else ApexColors.IceBlue
                    )
                )
            }
        }

        // Bottom overlay stack: Telemetry Strip + Simulator controls + Auto-Hide Control Dock
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Compact Simulator buttons visible whenever in Simulator mode
            if (state.operatingMode == OperatingMode.SIMULATOR) {
                SimulatorActionControls(
                    isThrottlePressed = state.isThrottlePressed,
                    isAutoDemoActive = state.isAutoDemoActive,
                    onThrottleChanged = onThrottleChanged,
                    onToggleAutoDemo = {
                        interactionTick++
                        onToggleAutoDemo()
                    },
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }

            // Persistent compact trip computer strip
            BottomTelemetryStrip(
                state = state,
                onResetTrip = {
                    interactionTick++
                    onResetTrip()
                },
                modifier = Modifier.padding(bottom = if (controlsVisible) 2.dp else 10.dp)
            )

            // Auto-hiding translucent control dock (5s idle)
            AutoHideControlBar(
                visible = controlsVisible,
                state = state,
                speedoScale = dashcamState.speedoScale,
                onInteraction = { interactionTick++ },
                onSelectMode = { mode ->
                    if (mode == OperatingMode.GPS && !state.hasLocationPermission) {
                        onRequestLocationPermission()
                    }
                    onSelectMode(mode)
                },
                onCycleSpeedLimit = onCycleSpeedLimit,
                onToggleAlertSound = onToggleAlertSound,
                onToggleHudMirror = onToggleHudMirror,
                onToggleEngineSound = onToggleEngineSound,
                onCycleEngineProfile = onCycleEngineProfile,
                onSelectSpeedoScale = onSelectSpeedoScale,
                onSelectGauge = { style ->
                    onSelectGauge(style)
                    coroutineScope.launch {
                        pagerState.animateScrollToPage(style.ordinal)
                    }
                }
            )
        }

        // Dark OLED Dashcam settings sheet
        if (dashcamState.showSettingsSheet) {
            DashcamSettingsSheet(
                dashcamState = dashcamState,
                onDismiss = onDismissDashcamSettings,
                onSelectResolution = onSelectDashcamResolution,
                onToggleAudio = onToggleDashcamAudio,
                onSelectSplitMode = onSelectDashcamSplitMode
            )
        }
    }
}
