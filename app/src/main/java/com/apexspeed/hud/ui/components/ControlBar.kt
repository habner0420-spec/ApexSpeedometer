package com.apexspeed.hud.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apexspeed.hud.dashcam.SpeedoScaleOption
import com.apexspeed.hud.model.GaugeStyle
import com.apexspeed.hud.model.OperatingMode
import com.apexspeed.hud.model.TelemetryUiState
import com.apexspeed.hud.ui.theme.ApexColors
import com.apexspeed.hud.ui.theme.RajdhaniFamily
import com.apexspeed.hud.ui.theme.ShareTechMonoFamily

/**
 * Minimalist translucent auto-hide control dock containing:
 * - GPS / SIM toggle
 * - Speed limit cycler & alert mute
 * - HUD mirror toggle
 * - Engine AudioTrack synthesizer toggle + profile selector
 * - Speedometer scale selector (100% / 85% / 70%)
 * - Horizontal quick selector for all 10 gauge styles
 */
@Composable
fun AutoHideControlBar(
    visible: Boolean,
    state: TelemetryUiState,
    speedoScale: SpeedoScaleOption,
    onInteraction: () -> Unit,
    onSelectMode: (OperatingMode) -> Unit,
    onCycleSpeedLimit: () -> Unit,
    onToggleAlertSound: () -> Unit,
    onToggleHudMirror: () -> Unit,
    onToggleEngineSound: () -> Unit,
    onCycleEngineProfile: () -> Unit,
    onSelectSpeedoScale: (SpeedoScaleOption) -> Unit,
    onSelectGauge: (GaugeStyle) -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(ApexColors.PanelGlass)
                .border(1.dp, ApexColors.PanelBorder, RoundedCornerShape(18.dp))
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Primary Quick Controls Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // GPS / SIM Toggle
                ControlChip(
                    icon = if (state.operatingMode == OperatingMode.GPS) Icons.Rounded.GpsFixed else Icons.Rounded.SportsEsports,
                    label = state.operatingMode.label,
                    active = true,
                    accentColor = if (state.operatingMode == OperatingMode.GPS) ApexColors.NeonGreen else ApexColors.ElectricYellow,
                    onClick = {
                        onInteraction()
                        onSelectMode(
                            if (state.operatingMode == OperatingMode.GPS) OperatingMode.SIMULATOR else OperatingMode.GPS
                        )
                    }
                )

                // Speed Limit
                ControlChip(
                    icon = Icons.Rounded.Speed,
                    label = if (state.speedLimit.kmh == 0) "LIM: OFF" else "LIM: ${state.speedLimit.kmh}",
                    active = state.speedLimit.kmh > 0,
                    accentColor = ApexColors.RacingRedHot,
                    onClick = {
                        onInteraction()
                        onCycleSpeedLimit()
                    }
                )

                // Speed Alert Beep
                ControlChip(
                    icon = if (state.soundAlertEnabled) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                    label = if (state.soundAlertEnabled) "ALERTA" else "MUDO",
                    active = state.soundAlertEnabled,
                    accentColor = ApexColors.ClassicAmber,
                    onClick = {
                        onInteraction()
                        onToggleAlertSound()
                    }
                )

                // HUD Mirror
                ControlChip(
                    icon = Icons.Rounded.Flip,
                    label = "HUD",
                    active = state.isHudMirrored,
                    accentColor = ApexColors.IceBlue,
                    onClick = {
                        onInteraction()
                        onToggleHudMirror()
                    }
                )

                // Engine Audio Synth
                ControlChip(
                    icon = if (state.engineSoundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                    label = if (state.engineSoundEnabled) "SOM ON" else "SOM OFF",
                    active = state.engineSoundEnabled,
                    accentColor = ApexColors.NeonCyan,
                    onClick = {
                        onInteraction()
                        onToggleEngineSound()
                    }
                )

                // Engine Sound Profile
                ControlChip(
                    icon = Icons.Rounded.AutoAwesome,
                    label = state.engineSoundProfile.shortLabel,
                    active = state.engineSoundEnabled,
                    accentColor = ApexColors.GoldGt3,
                    onClick = {
                        onInteraction()
                        onCycleEngineProfile()
                    }
                )

                // Speedometer Scale Quick Selector (100% / 85% / 70%)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFF121720))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(50))
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    SpeedoScaleOption.entries.forEach { opt ->
                        val selected = opt == speedoScale
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (selected) ApexColors.IceBlue.copy(alpha = 0.28f) else Color.Transparent)
                                .clickable {
                                    onInteraction()
                                    onSelectSpeedoScale(opt)
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = opt.label,
                                style = TextStyle(
                                    fontFamily = ShareTechMonoFamily,
                                    fontSize = 10.sp,
                                    color = if (selected) Color.White else ApexColors.MutedText
                                )
                            )
                        }
                    }
                }
            }

            // 10-Gauge Quick Selector Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GaugeStyle.entries.forEachIndexed { idx, style ->
                    val selected = state.selectedGauge == style
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (selected) ApexColors.IceBlue.copy(alpha = 0.22f)
                                else Color(0x44FFFFFF).copy(alpha = 0.05f)
                            )
                            .border(
                                width = 1.dp,
                                color = if (selected) ApexColors.IceBlue else Color.White.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable {
                                onInteraction()
                                onSelectGauge(style)
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "${idx + 1}. ${style.shortName}",
                            style = TextStyle(
                                fontFamily = ShareTechMonoFamily,
                                fontSize = 11.sp,
                                color = if (selected) Color.White else ApexColors.MutedText
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ControlChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (active) accentColor.copy(alpha = 0.18f) else Color(0xFF121720))
            .border(
                width = 1.dp,
                color = if (active) accentColor.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.14f),
                shape = RoundedCornerShape(50)
            )
            .clickable { onClick() }
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) accentColor else ApexColors.MutedText,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = label,
            style = TextStyle(
                fontFamily = ShareTechMonoFamily,
                fontSize = 11.sp,
                letterSpacing = 0.8.sp,
                color = if (active) Color.White else ApexColors.MutedText
            )
        )
    }
}

/**
 * Floating simulator action buttons: Hold to Accelerate + Auto Demo toggle.
 * Positioned ergonomically at the bottom-left and bottom-right corners when SIM mode is active.
 */
@Composable
fun SimulatorActionControls(
    isThrottlePressed: Boolean,
    isAutoDemoActive: Boolean,
    onThrottleChanged: (Boolean) -> Unit,
    onToggleAutoDemo: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Auto Demo pill
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(
                    if (isAutoDemoActive) ApexColors.NeonGreen.copy(alpha = 0.24f)
                    else Color(0x99080C12)
                )
                .border(
                    width = 1.2.dp,
                    color = if (isAutoDemoActive) ApexColors.NeonGreen else Color.White.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(14.dp)
                )
                .clickable { onToggleAutoDemo() }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (isAutoDemoActive) "DEMO: ON" else "AUTO DEMO",
                    style = TextStyle(
                        fontFamily = RajdhaniFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        letterSpacing = 1.sp,
                        color = if (isAutoDemoActive) ApexColors.NeonGreen else Color.White
                    )
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = if (isAutoDemoActive) "TOQUE P/ PARAR" else "TESTAR PAINÉIS",
                    style = TextStyle(
                        fontFamily = ShareTechMonoFamily,
                        fontSize = 8.sp,
                        color = ApexColors.MutedText
                    )
                )
            }
        }

        // Hold to Accelerate pedal button
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(
                    brush = if (isThrottlePressed) {
                        Brush.horizontalGradient(listOf(ApexColors.CopaOrange, ApexColors.RacingRed))
                    } else {
                        Brush.horizontalGradient(listOf(Color(0xBB161C26), Color(0xBB0E1218)))
                    }
                )
                .border(
                    width = 1.5.dp,
                    color = if (isThrottlePressed) ApexColors.ElectricYellow else ApexColors.RacingRedHot.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(14.dp)
                )
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        onThrottleChanged(true)
                        waitForUpOrCancellation()
                        onThrottleChanged(false)
                    }
                }
                .padding(horizontal = 18.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (isThrottlePressed) "ACELERANDO!" else "ACELERAR",
                    style = TextStyle(
                        fontFamily = RajdhaniFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        letterSpacing = 1.4.sp,
                        color = Color.White
                    )
                )
                Text(
                    text = "SEGURE",
                    style = TextStyle(
                        fontFamily = ShareTechMonoFamily,
                        fontSize = 8.5.sp,
                        color = if (isThrottlePressed) Color.White else ApexColors.MutedText
                    )
                )
            }
        }
    }
}
