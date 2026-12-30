package com.apexspeed.hud.ui.gauges

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.apexspeed.hud.model.TelemetryUiState
import com.apexspeed.hud.ui.theme.ApexColors
import com.apexspeed.hud.ui.theme.ChakraPetchFamily
import com.apexspeed.hud.ui.theme.ShareTechMonoFamily
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * 4. Supercar F1 Racing
 * Giant italic digits, oversized gear indicator, live G-Force radar ball,
 * and 15-LED Shift-Light bar (green -> yellow -> red -> flashing blue on shift cut).
 */
@Composable
fun SupercarF1Gauge(
    state: TelemetryUiState,
    modifier: Modifier = Modifier
) {
    val rpmRatio = ((state.rpm - 800f) / (state.maxRpm - 800f)).coerceIn(0f, 1f)
    val inCutZone = rpmRatio >= 0.90f || state.isShiftCut

    var blinkOn by remember { mutableStateOf(true) }
    LaunchedEffect(inCutZone) {
        if (inCutZone) {
            while (true) {
                blinkOn = !blinkOn
                delay(70L)
            }
        } else {
            blinkOn = true
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(ApexColors.OledBlack),
        contentAlignment = Alignment.Center
    ) {
        val isLandscape = maxWidth > maxHeight
        val refSize = min(maxWidth, maxHeight)
        val speedSp = (if (isLandscape) refSize.value * 0.44f else refSize.value * 0.36f).coerceIn(76f, 220f).sp
        val gearSp = (if (isLandscape) refSize.value * 0.34f else refSize.value * 0.25f).coerceIn(58f, 160f).sp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // 15-LED Shift-Light steering wheel bar
            Canvas(
                modifier = Modifier
                    .fillMaxWidth(if (isLandscape) 0.78f else 0.94f)
                    .height(if (isLandscape) 34.dp else 28.dp)
            ) {
                val ledCount = 15
                val gap = size.width / ledCount
                val radius = (minOf(gap * 0.34f, size.height * 0.40f))
                val activeLeds = (rpmRatio * ledCount).roundToInt().coerceIn(0, ledCount)

                for (i in 0 until ledCount) {
                    val cx = gap * i + gap * 0.5f
                    val cy = size.height * 0.5f

                    val baseColor = when {
                        i < 5 -> Color(0xFF1DFF65)     // Green
                        i < 10 -> Color(0xFFFFE119)    // Yellow
                        else -> Color(0xFFFF1E2D)      // Red
                    }
                    val litColor = if (inCutZone) Color(0xFF1E90FF) else baseColor
                    val isLit = if (inCutZone) blinkOn else i < activeLeds

                    // Housing
                    drawCircle(
                        color = Color(0xFF191D24),
                        radius = radius * 1.18f,
                        center = Offset(cx, cy)
                    )
                    if (isLit) {
                        drawCircle(
                            color = litColor.copy(alpha = 0.34f),
                            radius = radius * 1.75f,
                            center = Offset(cx, cy)
                        )
                        drawCircle(
                            color = litColor,
                            radius = radius,
                            center = Offset(cx, cy)
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.65f),
                            radius = radius * 0.38f,
                            center = Offset(cx - radius * 0.2f, cy - radius * 0.2f)
                        )
                    } else {
                        drawCircle(
                            color = baseColor.copy(alpha = 0.14f),
                            radius = radius,
                            center = Offset(cx, cy)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(if (isLandscape) 16.dp else 24.dp))

            // Main F1 telemetry layout
            if (isLandscape) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    // G-Force Radar
                    GForceRadar(
                        latG = state.gForceLat,
                        lonG = state.gForceLon,
                        modifier = Modifier.size((refSize * 0.36f).coerceIn(110.dp, 170.dp))
                    )

                    // Giant italic Speed
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = state.speedKmh.roundToInt().toString(),
                            style = TextStyle(
                                fontFamily = ChakraPetchFamily,
                                fontWeight = FontWeight.Bold,
                                fontStyle = FontStyle.Italic,
                                fontSize = speedSp,
                                color = if (state.isOverSpeed) ApexColors.RacingRedHot else Color.White,
                                fontFeatureSettings = "tnum",
                                shadow = Shadow(
                                    color = if (inCutZone) Color(0xFF1E90FF) else ApexColors.RacingRed.copy(alpha = 0.45f),
                                    blurRadius = 28f
                                )
                            )
                        )
                        Text(
                            text = "KM/H  •  ${state.rpm.roundToInt()} RPM",
                            style = TextStyle(
                                fontFamily = ShareTechMonoFamily,
                                fontSize = 13.sp,
                                letterSpacing = 2.sp,
                                color = ApexColors.MutedText,
                                fontFeatureSettings = "tnum"
                            )
                        )
                    }

                    // Oversized Gear Box
                    F1GearBox(gear = state.gear, isCut = inCutZone, fontSize = gearSp)
                }
            } else {
                // Portrait stack
                Text(
                    text = state.speedKmh.roundToInt().toString(),
                    style = TextStyle(
                        fontFamily = ChakraPetchFamily,
                        fontWeight = FontWeight.Bold,
                        fontStyle = FontStyle.Italic,
                        fontSize = speedSp,
                        color = if (state.isOverSpeed) ApexColors.RacingRedHot else Color.White,
                        fontFeatureSettings = "tnum",
                        shadow = Shadow(
                            color = if (inCutZone) Color(0xFF1E90FF) else ApexColors.RacingRed.copy(alpha = 0.45f),
                            blurRadius = 28f
                        )
                    )
                )
                Text(
                    text = "KM/H  •  ${state.rpm.roundToInt()} RPM",
                    style = TextStyle(
                        fontFamily = ShareTechMonoFamily,
                        fontSize = 13.sp,
                        letterSpacing = 2.sp,
                        color = ApexColors.MutedText,
                        fontFeatureSettings = "tnum"
                    )
                )

                Spacer(modifier = Modifier.height(22.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(28.dp)
                ) {
                    GForceRadar(
                        latG = state.gForceLat,
                        lonG = state.gForceLon,
                        modifier = Modifier.size(132.dp)
                    )
                    F1GearBox(gear = state.gear, isCut = inCutZone, fontSize = gearSp)
                }
            }
        }
    }
}

@Composable
private fun F1GearBox(gear: Int, isCut: Boolean, fontSize: androidx.compose.ui.unit.TextUnit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "GEAR",
            style = TextStyle(
                fontFamily = ShareTechMonoFamily,
                fontSize = 11.sp,
                letterSpacing = 2.5.sp,
                color = if (isCut) Color(0xFF3DA5FF) else ApexColors.MutedText
            )
        )
        Box(
            modifier = Modifier
                .width(108.dp)
                .border(
                    width = 2.dp,
                    brush = Brush.verticalGradient(
                        if (isCut) listOf(Color(0xFF289BFF), Color(0xFF0B46A1))
                        else listOf(Color(0xFFFFE119), Color(0xFFFF2436))
                    ),
                    shape = RoundedCornerShape(10.dp)
                )
                .background(Color(0xFF0B0E14), RoundedCornerShape(10.dp))
                .padding(vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = gear.toString(),
                style = TextStyle(
                    fontFamily = ChakraPetchFamily,
                    fontWeight = FontWeight.Bold,
                    fontStyle = FontStyle.Italic,
                    fontSize = fontSize,
                    color = if (isCut) Color(0xFF54B2FF) else ApexColors.ElectricYellow,
                    fontFeatureSettings = "tnum"
                )
            )
        }
    }
}

@Composable
private fun GForceRadar(
    latG: Float,
    lonG: Float,
    modifier: Modifier = Modifier
) {
    val totalG = hypot(latG.toDouble(), lonG.toDouble()).toFloat()
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(modifier = modifier) {
            val r = minOf(size.width, size.height) * 0.46f
            val center = Offset(size.width / 2f, size.height / 2f)

            drawCircle(color = Color(0xFF0A0E14), radius = r, center = center)
            drawCircle(color = Color(0xFF2A3444), radius = r, center = center, style = Stroke(2f))
            drawCircle(color = Color(0xFF202A38), radius = r * 0.66f, center = center, style = Stroke(1.5f))
            drawCircle(color = Color(0xFF1A222E), radius = r * 0.33f, center = center, style = Stroke(1.5f))

            // Crosshairs
            drawLine(Color(0xFF263242), Offset(center.x - r, center.y), Offset(center.x + r, center.y), 1.5f)
            drawLine(Color(0xFF263242), Offset(center.x, center.y - r), Offset(center.x, center.y + r), 1.5f)

            // Live G-ball vector clamped to 1.5G max ring
            val maxG = 1.5f
            val mag = hypot(latG.toDouble(), lonG.toDouble()).toFloat()
            val clampedLat = if (mag > maxG) latG / mag * maxG else latG
            val clampedLon = if (mag > maxG) lonG / mag * maxG else lonG
            val ball = Offset(
                x = center.x + (clampedLat / maxG) * r * 0.9f,
                y = center.y + (clampedLon / maxG) * r * 0.9f
            )

            drawLine(
                color = Color(0xFFFFE119).copy(alpha = 0.55f),
                start = center,
                end = ball,
                strokeWidth = 3f
            )
            drawCircle(
                color = ApexColors.RacingRed.copy(alpha = 0.35f),
                radius = r * 0.22f,
                center = ball
            )
            drawCircle(
                color = ApexColors.ElectricYellow,
                radius = r * 0.11f,
                center = ball
            )
        }
        Text(
            text = String.format(Locale.US, "G %.2f", totalG),
            style = TextStyle(
                fontFamily = ShareTechMonoFamily,
                fontSize = 11.sp,
                color = Color.White.copy(alpha = 0.85f),
                fontFeatureSettings = "tnum"
            )
        )
    }
}
