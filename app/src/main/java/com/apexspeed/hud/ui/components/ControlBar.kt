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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apexspeed.hud.dashcam.SpeedoScaleOption
import com.apexspeed.hud.map.MapUiState
import com.apexspeed.hud.model.GaugeStyle
import com.apexspeed.hud.model.OperatingMode
import com.apexspeed.hud.model.TelemetryUiState
import com.apexspeed.hud.ui.theme.ApexColors
import com.apexspeed.hud.ui.theme.RajdhaniFamily
import com.apexspeed.hud.ui.theme.ShareTechMonoFamily

private val OemPanelBg = Color(0xF2090C12)
private val OemDivider = Color(0xFF1C2333)
private val OemTileActiveBg = Color(0xFF111722)

/**
 * OEM Automotive Head-Unit style auto-hide control panel:
 * - Matte dark glass (#F2090C12) with subtle #1C2333 hairlines
 * - Clean vector icon + short label tiles with thin active indicator bar
 * - Includes Map mode toggle, Offline Maps shortcut, Music Player visibility, and Simulation/Test mode switch
 * - 10-gauge horizontal OEM tab selector
 */
@Composable
fun AutoHideControlBar(
    visible: Boolean,
    state: TelemetryUiState,
    speedoScale: SpeedoScaleOption,
    mapState: MapUiState,
    onInteraction: () -> Unit,
    onCycleMapMode: () -> Unit,
    onOpenOfflineMaps: () -> Unit,
    onToggleSimulationMode: (Boolean) -> Unit,
    onToggleShowMediaPlayer: () -> Unit,
    onCycleSpeedLimit: () -> Unit,
    onToggleAlertSound: () -> Unit,
    onToggleHudMirror: () -> Unit,
    onToggleEngineSound: () -> Unit,
    onCycleEngineProfile: () -> Unit,
    onSelectSpeedoScale: (SpeedoScaleOption) -> Unit,
    onOpenSettings: () -> Unit,
    onSelectGauge: (GaugeStyle) -> Unit,
    modifier: Modifier = Modifier
) {
    val isSimMode = state.operatingMode == OperatingMode.SIMULATOR

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(OemPanelBg)
                .border(1.dp, OemDivider, RoundedCornerShape(14.dp))
        ) {
            // Row 1: OEM Function Tiles (icon on top, crisp label underneath, thin divider between items)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OemControlTile(
                    icon = Icons.Rounded.Map,
                    label = mapState.displayMode.shortLabel,
                    active = mapState.displayMode.isMapVisible(),
                    accentColor = ApexColors.IceBlue,
                    onClick = {
                        onInteraction()
                        onCycleMapMode()
                    }
                )
                OemTileDivider()

                OemControlTile(
                    icon = Icons.Rounded.CloudDownload,
                    label = "OFFLINE",
                    active = mapState.forceOfflineMode || mapState.downloadProgress.isDownloading,
                    accentColor = ApexColors.ClassicAmber,
                    onClick = {
                        onInteraction()
                        onOpenOfflineMaps()
                    }
                )
                OemTileDivider()

                OemControlTile(
                    icon = if (state.showMediaPlayer) Icons.Rounded.MusicNote else Icons.Rounded.MusicOff,
                    label = if (state.showMediaPlayer) "MÚSICA" else "SEM SOM",
                    active = state.showMediaPlayer,
                    accentColor = ApexColors.IceBlue,
                    onClick = {
                        onInteraction()
                        onToggleShowMediaPlayer()
                    }
                )
                OemTileDivider()

                OemControlTile(
                    icon = Icons.Rounded.Speed,
                    label = if (state.speedLimit.kmh == 0) "LIMITE" else "${state.speedLimit.kmh} KM/H",
                    active = state.speedLimit.kmh > 0,
                    accentColor = ApexColors.RacingRedHot,
                    onClick = {
                        onInteraction()
                        onCycleSpeedLimit()
                    }
                )
                OemTileDivider()

                OemControlTile(
                    icon = if (state.soundAlertEnabled) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                    label = if (state.soundAlertEnabled) "ALERTA" else "MUDO",
                    active = state.soundAlertEnabled,
                    accentColor = ApexColors.ClassicAmber,
                    onClick = {
                        onInteraction()
                        onToggleAlertSound()
                    }
                )
                OemTileDivider()

                OemControlTile(
                    icon = Icons.Rounded.Flip,
                    label = "HUD",
                    active = state.isHudMirrored,
                    accentColor = ApexColors.IceBlue,
                    onClick = {
                        onInteraction()
                        onToggleHudMirror()
                    }
                )
                OemTileDivider()

                OemControlTile(
                    icon = if (state.engineSoundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                    label = "MOTOR",
                    active = state.engineSoundEnabled,
                    accentColor = ApexColors.IceBlue,
                    onClick = {
                        onInteraction()
                        onToggleEngineSound()
                    }
                )
                OemTileDivider()

                OemControlTile(
                    icon = Icons.Rounded.GraphicEq,
                    label = state.engineSoundProfile.shortLabel.uppercase(),
                    active = state.engineSoundEnabled,
                    accentColor = ApexColors.GoldGt3,
                    onClick = {
                        onInteraction()
                        onCycleEngineProfile()
                    }
                )
                OemTileDivider()

                OemControlTile(
                    icon = Icons.Rounded.AspectRatio,
                    label = speedoScale.label,
                    active = speedoScale != SpeedoScaleOption.SCALE_100,
                    accentColor = ApexColors.IceBlue,
                    onClick = {
                        onInteraction()
                        onSelectSpeedoScale(speedoScale.next())
                    }
                )
                OemTileDivider()

                // Hidden Simulator / Test mode switch inside collapsible menu
                OemControlTile(
                    icon = Icons.Rounded.Science,
                    label = if (isSimMode) "TESTE ON" else "SIMULAR",
                    active = isSimMode,
                    accentColor = ApexColors.ClassicAmber,
                    onClick = {
                        onInteraction()
                        onToggleSimulationMode(!isSimMode)
                    }
                )
                OemTileDivider()

                OemControlTile(
                    icon = Icons.Rounded.Tune,
                    label = "AJUSTES",
                    active = false,
                    accentColor = ApexColors.IceBlue,
                    onClick = {
                        onInteraction()
                        onOpenSettings()
                    }
                )
            }

            HorizontalDivider(color = OemDivider, thickness = 1.dp)

            // Row 2: 10-Gauge OEM Tab Selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GaugeStyle.entries.forEachIndexed { idx, style ->
                    val selected = state.selectedGauge == style
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) OemTileActiveBg else Color.Transparent)
                            .clickable {
                                onInteraction()
                                onSelectGauge(style)
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "${idx + 1}. ${style.shortName}",
                            maxLines = 1,
                            style = TextStyle(
                                fontFamily = ShareTechMonoFamily,
                                fontSize = 10.5.sp,
                                color = if (selected) Color.White else ApexColors.MutedText
                            )
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Box(
                            modifier = Modifier
                                .width(24.dp)
                                .height(2.dp)
                                .background(if (selected) ApexColors.IceBlue else Color.Transparent)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OemControlTile(
    icon: ImageVector,
    label: String,
    active: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .widthIn(min = 66.dp)
            .background(if (active) OemTileActiveBg else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) Color.White else ApexColors.MutedText,
            modifier = Modifier.size(19.dp)
        )
        Text(
            text = label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(
                fontFamily = ShareTechMonoFamily,
                fontSize = 9.sp,
                letterSpacing = 0.6.sp,
                color = if (active) Color.White else ApexColors.MutedText
            )
        )
        Box(
            modifier = Modifier
                .width(22.dp)
                .height(2.dp)
                .background(if (active) accentColor else Color.Transparent)
        )
    }
}

@Composable
private fun OemTileDivider() {
    Spacer(
        modifier = Modifier
            .width(1.dp)
            .height(34.dp)
            .background(OemDivider)
    )
}

/**
 * Temporary Simulator / Test controls: ONLY visible when the user manually enables
 * "Modo Simulação / Testes" inside the menu or settings.
 */
@Composable
fun SimulatorActionControls(
    isThrottlePressed: Boolean,
    isAutoDemoActive: Boolean,
    onThrottleChanged: (Boolean) -> Unit,
    onToggleAutoDemo: () -> Unit,
    onExitSimMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Auto Demo button
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(if (isAutoDemoActive) Color(0xE6101F18) else Color(0xE6080B12))
                .border(
                    width = 1.dp,
                    color = if (isAutoDemoActive) ApexColors.NeonGreen.copy(alpha = 0.65f) else Color(0xFF1E2636),
                    shape = RoundedCornerShape(12.dp)
                )
                .clickable { onToggleAutoDemo() }
                .padding(horizontal = 14.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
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
            Text(
                text = if (isAutoDemoActive) "PARAR" else "TESTAR",
                style = TextStyle(
                    fontFamily = ShareTechMonoFamily,
                    fontSize = 8.sp,
                    color = ApexColors.MutedText
                )
            )
        }

        // Quick exit back to real GPS car mode
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xD9080B12))
                .border(1.dp, Color(0xFF1E2636), RoundedCornerShape(10.dp))
                .clickable { onExitSimMode() }
                .padding(horizontal = 10.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "VOLTAR P/ GPS",
                style = TextStyle(
                    fontFamily = ShareTechMonoFamily,
                    fontSize = 9.sp,
                    letterSpacing = 0.8.sp,
                    color = ApexColors.ClassicAmber
                )
            )
        }

        // Hold to Accelerate pedal button
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(if (isThrottlePressed) Color(0xE62E1216) else Color(0xE6080B12))
                .border(
                    width = 1.dp,
                    color = if (isThrottlePressed) ApexColors.RacingRedHot else Color(0xFF283246),
                    shape = RoundedCornerShape(12.dp)
                )
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        onThrottleChanged(true)
                        waitForUpOrCancellation()
                        onThrottleChanged(false)
                    }
                }
                .padding(horizontal = 16.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (isThrottlePressed) "ACELERANDO" else "ACELERAR",
                style = TextStyle(
                    fontFamily = RajdhaniFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp,
                    letterSpacing = 1.2.sp,
                    color = Color.White
                )
            )
            Text(
                text = "SEGURE",
                style = TextStyle(
                    fontFamily = ShareTechMonoFamily,
                    fontSize = 8.sp,
                    color = if (isThrottlePressed) ApexColors.RacingRedHot else ApexColors.MutedText
                )
            )
        }
    }
}
