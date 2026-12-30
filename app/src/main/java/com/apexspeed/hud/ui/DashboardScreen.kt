package com.apexspeed.hud.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    onResetTrip: () -> Unit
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

    LaunchedEffect(controlsVisible, interactionTick) {
        if (controlsVisible) {
            delay(5000L)
            controlsVisible = false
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
        // HorizontalPager across all 10 high-performance speedometers
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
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
                        shape = androidx.compose.ui.graphics.RectangleShape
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

        // Top discreet status badges (GPS Signal + 0-100 Drag Timer)
        TopTelemetryBadges(
            state = state,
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
            modifier = Modifier.align(Alignment.TopCenter)
        )

        // Brief floating gauge name badge when switching clusters
        AnimatedVisibility(
            visible = showGaugeToast,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(380)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 50.dp)
        ) {
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xB8080D16))
                    .border(1.dp, ApexColors.IceBlue.copy(alpha = 0.4f), RoundedCornerShape(50))
                    .padding(horizontal = 16.dp, vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "${toastStyle.ordinal + 1}/10  •  ${toastStyle.displayName.uppercase()}",
                    style = TextStyle(
                        fontFamily = OrbitronFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        letterSpacing = 1.2.sp,
                        color = Color.White
                    )
                )
                Text(
                    text = toastStyle.category,
                    style = TextStyle(
                        fontFamily = ShareTechMonoFamily,
                        fontSize = 8.5.sp,
                        letterSpacing = 2.sp,
                        color = ApexColors.IceBlue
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
                onSelectGauge = { style ->
                    onSelectGauge(style)
                    coroutineScope.launch {
                        pagerState.animateScrollToPage(style.ordinal)
                    }
                }
            )
        }
    }
}
