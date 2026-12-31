package com.apexspeed.hud.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.GpsNotFixed
import androidx.compose.material.icons.rounded.GpsOff
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apexspeed.hud.dashcam.DashcamUiState
import com.apexspeed.hud.map.MapUiState
import com.apexspeed.hud.model.DragTimerPhase
import com.apexspeed.hud.model.GpsSignalQuality
import com.apexspeed.hud.model.OperatingMode
import com.apexspeed.hud.model.TelemetryUiState
import com.apexspeed.hud.ui.theme.ApexColors
import com.apexspeed.hud.ui.theme.ShareTechMonoFamily
import java.util.Locale
import kotlin.math.roundToInt

private val TopBarBg = Color(0xE0080B12)
private val TopBarBorder = Color(0xFF1E2636)
private val TopBarDivider = Color(0xFF1C2333)

/**
 * Clean OEM top telemetry bar with safe horizontal spacing, GPS status (left),
 * single REC 00:00 + MAPA + LAYOUT + Settings controls (center), and 0-100 Drag Timer (right).
 * Zero duplicate recording timers overlapping the top-left corner.
 */
@Composable
fun TopTelemetryBadges(
    state: TelemetryUiState,
    dashcamState: DashcamUiState,
    mapState: MapUiState,
    onGpsBadgeClick: () -> Unit,
    onToggleRecord: () -> Unit,
    onCycleMapMode: () -> Unit,
    onCycleLayout: () -> Unit,
    onOpenDashcamSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(TopBarBg)
            .border(1.dp, TopBarBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left: GPS / Simulation Status
        val isSim = state.operatingMode == OperatingMode.SIMULATOR
        val signalColor = when {
            isSim -> ApexColors.ClassicAmber
            state.gpsQuality == GpsSignalQuality.EXCELLENT -> ApexColors.NeonGreen
            state.gpsQuality == GpsSignalQuality.GOOD -> ApexColors.IceBlue
            state.gpsQuality == GpsSignalQuality.WEAK -> ApexColors.ClassicAmber
            else -> ApexColors.RacingRedHot
        }
        val signalIcon = when {
            isSim -> Icons.Rounded.Science
            state.gpsQuality == GpsSignalQuality.NO_PERMISSION -> Icons.Rounded.GpsOff
            state.gpsQuality == GpsSignalQuality.SEARCHING -> Icons.Rounded.GpsNotFixed
            else -> Icons.Rounded.GpsFixed
        }
        val signalText = if (isSim) {
            if (state.isAutoDemoActive) "DEMO" else "SIM"
        } else {
            val acc = state.gpsAccuracyMeters?.let { " ±${it.roundToInt()}m" } ?: ""
            if (state.gpsQuality == GpsSignalQuality.NO_PERMISSION) "SEM GPS" else "GPS$acc"
        }

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { onGpsBadgeClick() }
                .padding(horizontal = 3.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = signalIcon,
                contentDescription = null,
                tint = signalColor,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = signalText.uppercase(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(
                    fontFamily = ShareTechMonoFamily,
                    fontSize = 9.sp,
                    letterSpacing = 0.4.sp,
                    color = Color.White.copy(alpha = 0.92f),
                    fontFeatureSettings = "tnum"
                )
            )
            if (!isSim) {
                SignalBars(bars = state.gpsQuality.bars, color = signalColor)
            }
        }

        // Center: Single clean ● REC 00:00 + MAPA + LAYOUT + Settings cluster
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val recActive = dashcamState.isRecording
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (recActive) Color(0xFF280D12) else Color(0xFF101521))
                    .border(
                        1.dp,
                        if (recActive) ApexColors.RacingRedHot.copy(alpha = 0.72f) else TopBarDivider,
                        RoundedCornerShape(8.dp)
                    )
                    .clickable { onToggleRecord() }
                    .padding(horizontal = 7.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (recActive) ApexColors.RacingRedHot else ApexColors.RacingRed.copy(alpha = 0.65f))
                )
                Text(
                    text = if (recActive) dashcamState.formattedElapsed else "REC",
                    style = TextStyle(
                        fontFamily = ShareTechMonoFamily,
                        fontSize = 9.sp,
                        letterSpacing = 0.5.sp,
                        color = Color.White,
                        fontFeatureSettings = "tnum"
                    )
                )
            }

            // MAPA 3-Mode Cycler (Sem Mapa -> Tela Dividida -> Mapa Tela Cheia)
            val mapActive = mapState.displayMode.isMapVisible()
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (mapActive) Color(0xFF121D2D) else Color(0xFF101521))
                    .border(
                        1.dp,
                        if (mapActive) ApexColors.IceBlue.copy(alpha = 0.62f) else TopBarDivider,
                        RoundedCornerShape(8.dp)
                    )
                    .clickable { onCycleMapMode() }
                    .padding(horizontal = 7.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Map,
                    contentDescription = "Alternar modo do mapa",
                    tint = if (mapActive) ApexColors.IceBlue else Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = mapState.displayMode.shortLabel,
                    style = TextStyle(
                        fontFamily = ShareTechMonoFamily,
                        fontSize = 9.sp,
                        letterSpacing = 0.4.sp,
                        color = Color.White
                    )
                )
            }

            // Dashcam Layout Cycler (VEL -> PiP -> 50/50 -> CAM)
            val camActive = dashcamState.layoutMode.usesCameraPreview()
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (camActive) Color(0xFF121D2D) else Color(0xFF101521))
                    .border(
                        1.dp,
                        if (camActive) ApexColors.IceBlue.copy(alpha = 0.55f) else TopBarDivider,
                        RoundedCornerShape(8.dp)
                    )
                    .clickable { onCycleLayout() }
                    .padding(horizontal = 7.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.GridView,
                    contentDescription = "Alternar layout da câmera",
                    tint = if (camActive) ApexColors.IceBlue else Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = dashcamState.layoutMode.shortLabel,
                    style = TextStyle(
                        fontFamily = ShareTechMonoFamily,
                        fontSize = 9.sp,
                        letterSpacing = 0.4.sp,
                        color = Color.White
                    )
                )
            }

            // Settings Button
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF101521))
                    .border(1.dp, TopBarDivider, RoundedCornerShape(8.dp))
                    .clickable { onOpenDashcamSettings() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = "Configurações",
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(13.dp)
                )
            }
        }

        // Right: 0-100 km/h Drag Timer
        val timerColor = when (state.dragPhase) {
            DragTimerPhase.RUNNING -> ApexColors.ElectricYellow
            DragTimerPhase.FINISHED -> ApexColors.NeonGreen
            else -> ApexColors.MutedText
        }
        val mainTimerText = when (state.dragPhase) {
            DragTimerPhase.RUNNING -> String.format(Locale.US, "%.2fs", state.dragCurrentSec)
            DragTimerPhase.FINISHED -> String.format(Locale.US, "%.2fs", state.dragLastSec ?: state.dragCurrentSec)
            else -> state.bestZeroToHundredSec?.let { String.format(Locale.US, "%.1fs", it) } ?: "0-100"
        }

        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Timer,
                contentDescription = null,
                tint = timerColor,
                modifier = Modifier.size(12.dp)
            )
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = mainTimerText,
                    style = TextStyle(
                        fontFamily = ShareTechMonoFamily,
                        fontSize = 9.5.sp,
                        letterSpacing = 0.5.sp,
                        color = if (state.dragPhase == DragTimerPhase.RUNNING || state.dragPhase == DragTimerPhase.FINISHED) {
                            timerColor
                        } else {
                            Color.White.copy(alpha = 0.88f)
                        },
                        fontFeatureSettings = "tnum"
                    )
                )
                if (state.bestZeroToHundredSec != null &&
                    (state.dragPhase == DragTimerPhase.RUNNING || state.dragPhase == DragTimerPhase.FINISHED)
                ) {
                    Text(
                        text = String.format(Locale.US, "R %.1f", state.bestZeroToHundredSec),
                        style = TextStyle(
                            fontFamily = ShareTechMonoFamily,
                            fontSize = 8.sp,
                            color = ApexColors.ClassicAmber.copy(alpha = 0.9f),
                            fontFeatureSettings = "tnum"
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun SignalBars(bars: Int, color: Color) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        for (i in 1..4) {
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height((4 + i * 2).dp)
                    .background(
                        color = if (i <= bars) color else Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(1.dp)
                    )
            )
        }
    }
}

/**
 * Compact OLED bottom trip computer strip: TRIP (tap to reset), ODO (persistent), VEL. MÁX.
 */
@Composable
fun BottomTelemetryStrip(
    state: TelemetryUiState,
    onResetTrip: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xE6080B12))
            .border(1.dp, TopBarBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        // TRIP with inline reset tap
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { onResetTrip() }
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            TelemetryMiniCell(
                label = "TRIP",
                value = String.format(Locale.US, "%.1f km", state.tripDistanceKm),
                valueColor = ApexColors.IceBlue
            )
            Icon(
                imageVector = Icons.Rounded.RestartAlt,
                contentDescription = "Zerar TRIP",
                tint = ApexColors.MutedText.copy(alpha = 0.75f),
                modifier = Modifier.size(13.dp)
            )
        }

        StripDivider()

        TelemetryMiniCell(
            label = "ODO",
            value = String.format(Locale.US, "%.1f km", state.odometerKm),
            valueColor = Color.White.copy(alpha = 0.92f)
        )

        StripDivider()

        TelemetryMiniCell(
            label = "VEL. MÁX",
            value = "${state.maxSpeedTripKmh.roundToInt()} km/h",
            valueColor = if (state.maxSpeedTripKmh >= 120f) ApexColors.ClassicAmber else Color.White.copy(alpha = 0.92f)
        )
    }
}

@Composable
private fun TelemetryMiniCell(label: String, value: String, valueColor: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = TextStyle(
                fontFamily = ShareTechMonoFamily,
                fontSize = 8.5.sp,
                letterSpacing = 1.4.sp,
                color = ApexColors.MutedText
            )
        )
        Text(
            text = value,
            style = TextStyle(
                fontFamily = ShareTechMonoFamily,
                fontSize = 12.sp,
                color = valueColor,
                fontFeatureSettings = "tnum"
            )
        )
    }
}

@Composable
private fun StripDivider() {
    Spacer(
        modifier = Modifier
            .width(1.dp)
            .height(22.dp)
            .background(TopBarDivider)
    )
}
