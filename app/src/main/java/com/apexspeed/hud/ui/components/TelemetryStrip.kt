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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.GpsNotFixed
import androidx.compose.material.icons.rounded.GpsOff
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.RestartAlt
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apexspeed.hud.dashcam.DashcamUiState
import com.apexspeed.hud.model.DragTimerPhase
import com.apexspeed.hud.model.GpsSignalQuality
import com.apexspeed.hud.model.OperatingMode
import com.apexspeed.hud.model.TelemetryUiState
import com.apexspeed.hud.ui.theme.ApexColors
import com.apexspeed.hud.ui.theme.ShareTechMonoFamily
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Discreet top-edge telemetry badges: GPS signal quality (left), Dashcam REC / LAYOUT (center),
 * and 0-100 km/h Drag Timer (right).
 */
@Composable
fun TopTelemetryBadges(
    state: TelemetryUiState,
    dashcamState: DashcamUiState,
    onRequestGpsOrToggle: () -> Unit,
    onToggleRecord: () -> Unit,
    onCycleLayout: () -> Unit,
    onOpenDashcamSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left: GPS / SIM Signal Indicator
        val isSim = state.operatingMode == OperatingMode.SIMULATOR
        val signalColor = when {
            isSim -> ApexColors.ElectricYellow
            state.gpsQuality == GpsSignalQuality.EXCELLENT -> ApexColors.NeonGreen
            state.gpsQuality == GpsSignalQuality.GOOD -> ApexColors.IceBlue
            state.gpsQuality == GpsSignalQuality.WEAK -> ApexColors.ClassicAmber
            else -> ApexColors.RacingRed
        }
        val signalIcon = when {
            isSim -> Icons.Rounded.GpsNotFixed
            state.gpsQuality == GpsSignalQuality.NO_PERMISSION -> Icons.Rounded.GpsOff
            state.gpsQuality == GpsSignalQuality.SEARCHING -> Icons.Rounded.GpsNotFixed
            else -> Icons.Rounded.GpsFixed
        }
        val signalText = if (isSim) {
            if (state.isAutoDemoActive) "DEMO" else "SIM"
        } else {
            val acc = state.gpsAccuracyMeters?.let { " ±${it.roundToInt()}m" } ?: ""
            "${state.gpsQuality.label}$acc"
        }

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Color(0x8A080C12))
                .border(1.dp, signalColor.copy(alpha = 0.38f), RoundedCornerShape(50))
                .clickable { onRequestGpsOrToggle() }
                .padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = signalIcon,
                contentDescription = null,
                tint = signalColor,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = signalText.uppercase(),
                style = TextStyle(
                    fontFamily = ShareTechMonoFamily,
                    fontSize = 9.5.sp,
                    letterSpacing = 0.8.sp,
                    color = Color.White.copy(alpha = 0.9f),
                    fontFeatureSettings = "tnum"
                )
            )
            if (!isSim) {
                SignalBars(bars = state.gpsQuality.bars, color = signalColor)
            }
        }

        // Center: Compact Dashcam REC + LAYOUT + Settings pill cluster
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // REC Button
            val recActive = dashcamState.isRecording
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (recActive) ApexColors.RacingRed.copy(alpha = 0.28f) else Color(0x8A080C12))
                    .border(
                        1.dp,
                        if (recActive) ApexColors.RacingRedHot else Color.White.copy(alpha = 0.24f),
                        RoundedCornerShape(50)
                    )
                    .clickable { onToggleRecord() }
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (recActive) ApexColors.RacingRedHot else ApexColors.RacingRed.copy(alpha = 0.72f))
                )
                Text(
                    text = if (recActive) "REC ${dashcamState.formattedElapsed}" else "REC",
                    style = TextStyle(
                        fontFamily = ShareTechMonoFamily,
                        fontSize = 9.5.sp,
                        letterSpacing = 0.6.sp,
                        color = Color.White,
                        fontFeatureSettings = "tnum"
                    )
                )
            }

            // LAYOUT Cycler Button
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (dashcamState.layoutMode.usesCameraPreview()) ApexColors.IceBlue.copy(alpha = 0.20f)
                        else Color(0x8A080C12)
                    )
                    .border(
                        1.dp,
                        if (dashcamState.layoutMode.usesCameraPreview()) ApexColors.IceBlue
                        else Color.White.copy(alpha = 0.22f),
                        RoundedCornerShape(50)
                    )
                    .clickable { onCycleLayout() }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.GridView,
                    contentDescription = "Alternar layout",
                    tint = if (dashcamState.layoutMode.usesCameraPreview()) ApexColors.IceBlue else Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = if (dashcamState.layoutMode.usesCameraPreview()) dashcamState.layoutMode.shortLabel else "LAYOUT",
                    style = TextStyle(
                        fontFamily = ShareTechMonoFamily,
                        fontSize = 9.5.sp,
                        letterSpacing = 0.6.sp,
                        color = Color.White
                    )
                )
            }

            // Dashcam Settings Icon
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color(0x8A080C12))
                    .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                    .clickable { onOpenDashcamSettings() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = "Configurações da Dashcam",
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(13.dp)
                )
            }
        }

        // Right: 0-100 km/h Drag Timer Badge
        val timerColor = when (state.dragPhase) {
            DragTimerPhase.RUNNING -> ApexColors.ElectricYellow
            DragTimerPhase.FINISHED -> ApexColors.NeonGreen
            else -> ApexColors.MutedText
        }
        val mainTimerText = when (state.dragPhase) {
            DragTimerPhase.RUNNING -> String.format(Locale.US, "%.2fs", state.dragCurrentSec)
            DragTimerPhase.FINISHED -> String.format(Locale.US, "%.2fs", state.dragLastSec ?: state.dragCurrentSec)
            else -> state.bestZeroToHundredSec?.let { String.format(Locale.US, "REC %.1f", it) } ?: "0-100"
        }

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Color(0x8A080C12))
                .border(1.dp, timerColor.copy(alpha = 0.42f), RoundedCornerShape(50))
                .padding(horizontal = 8.dp, vertical = 4.dp),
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
                        letterSpacing = 0.6.sp,
                        color = if (state.dragPhase == DragTimerPhase.RUNNING || state.dragPhase == DragTimerPhase.FINISHED) timerColor else Color.White.copy(alpha = 0.9f),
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
 * Compact bottom trip computer strip: TRIP (with reset), ODO (persistent), VEL. MAX.
 */
@Composable
fun BottomTelemetryStrip(
    state: TelemetryUiState,
    onResetTrip: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x9905080D))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp)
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
                tint = ApexColors.MutedText.copy(alpha = 0.7f),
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
            .background(Color.White.copy(alpha = 0.12f))
    )
}
