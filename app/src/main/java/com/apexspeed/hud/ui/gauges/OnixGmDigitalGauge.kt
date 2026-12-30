package com.apexspeed.hud.ui.gauges

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.apexspeed.hud.model.OnixColorScheme
import com.apexspeed.hud.model.TelemetryUiState
import com.apexspeed.hud.ui.components.pointOnCircle
import com.apexspeed.hud.ui.theme.ApexColors
import com.apexspeed.hud.ui.theme.OrbitronFamily
import com.apexspeed.hud.ui.theme.ShareTechMonoFamily
import kotlin.math.roundToInt

/**
 * 1. Onix GM Digital
 * Giant centered tabular speed, curved 32-segment LED rev/accel arc across the top
 * with redline zone, plus quick Ice Blue / Classic Amber toggle pill.
 */
@Composable
fun OnixGmDigitalGauge(
    state: TelemetryUiState,
    onToggleColorScheme: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isIce = state.onixColorScheme == OnixColorScheme.ICE_BLUE
    val primaryColor by animateColorAsState(
        targetValue = if (isIce) ApexColors.IceBlue else ApexColors.ClassicAmber,
        animationSpec = tween(260),
        label = "onixPrimary"
    )
    val dimColor by animateColorAsState(
        targetValue = if (isIce) ApexColors.IceBlueDim else ApexColors.ClassicAmberDim,
        animationSpec = tween(260),
        label = "onixDim"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(ApexColors.OledBlack),
        contentAlignment = Alignment.Center
    ) {
        val isLandscape = maxWidth > maxHeight
        val refSize = min(maxWidth, maxHeight)
        val speedFontSize = (if (isLandscape) refSize.value * 0.44f else refSize.value * 0.34f).coerceIn(72f, 220f).sp

        // Full-frame Canvas for the iconic 32-segment curved top LED bar & subtle ambient OLED floor glow
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Subtle ambient radial halo behind the giant speed
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primaryColor.copy(alpha = 0.14f), Color.Transparent),
                    center = Offset(w * 0.5f, h * 0.52f),
                    radius = minOf(w, h) * 0.62f
                ),
                radius = minOf(w, h) * 0.62f,
                center = Offset(w * 0.5f, h * 0.52f)
            )

            // 32-segment curved LED arc across the top
            val arcRadius = if (isLandscape) h * 0.78f else w * 0.76f
            val arcCenter = Offset(w * 0.5f, if (isLandscape) h * 0.90f else h * 0.62f)
            val totalSegments = 32
            val startAngle = if (isLandscape) 218f else 224f
            val sweepTotal = if (isLandscape) 104f else 92f
            val segGapDeg = sweepTotal / totalSegments

            // Drive active LEDs smoothly by RPM fraction (weighted lightly by speed)
            val rpmFraction = ((state.rpm - 800f) / (state.maxRpm - 800f)).coerceIn(0f, 1f)
            val speedFraction = (state.speedKmh / 220f).coerceIn(0f, 1f)
            val activeRatio = (rpmFraction * 0.72f + speedFraction * 0.28f).coerceIn(0f, 1f)
            val activeCount = (activeRatio * totalSegments).roundToInt()

            for (i in 0 until totalSegments) {
                val angle = startAngle + i * segGapDeg + segGapDeg * 0.5f
                val isRedline = i >= 26
                val isLit = i < activeCount

                val segHeight = if (isLandscape) {
                    (h * 0.055f) + (if (isRedline) h * 0.015f else 0f)
                } else {
                    (w * 0.068f) + (if (isRedline) w * 0.018f else 0f)
                }
                val innerR = arcRadius - segHeight * 0.5f
                val outerR = arcRadius + segHeight * 0.5f

                val p1 = pointOnCircle(arcCenter, innerR, angle)
                val p2 = pointOnCircle(arcCenter, outerR, angle)

                val litColor = if (isRedline) ApexColors.RacingRed else primaryColor
                val unlitColor = if (isRedline) ApexColors.RacingRed.copy(alpha = 0.22f) else dimColor.copy(alpha = 0.55f)
                val strokeW = (if (isLandscape) w * 0.014f else w * 0.017f).coerceIn(6f, 22f)

                if (isLit) {
                    drawLine(
                        color = litColor.copy(alpha = 0.30f),
                        start = p1,
                        end = p2,
                        strokeWidth = strokeW * 2.1f,
                        cap = StrokeCap.Butt
                    )
                }
                drawLine(
                    color = if (isLit) litColor else unlitColor,
                    start = p1,
                    end = p2,
                    strokeWidth = strokeW,
                    cap = StrokeCap.Butt
                )
            }

            // Crisp horizontal framing hairlines flanking speed area (GM cockpit signature)
            val lineYTop = h * if (isLandscape) 0.28f else 0.34f
            val lineYBot = h * if (isLandscape) 0.78f else 0.67f
            val lineHalfW = w * if (isLandscape) 0.36f else 0.42f
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, primaryColor.copy(alpha = 0.45f), Color.Transparent),
                    startX = w * 0.5f - lineHalfW,
                    endX = w * 0.5f + lineHalfW
                ),
                start = Offset(w * 0.5f - lineHalfW, lineYTop),
                end = Offset(w * 0.5f + lineHalfW, lineYTop),
                strokeWidth = 2f
            )
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, primaryColor.copy(alpha = 0.45f), Color.Transparent),
                    startX = w * 0.5f - lineHalfW,
                    endX = w * 0.5f + lineHalfW
                ),
                start = Offset(w * 0.5f - lineHalfW, lineYBot),
                end = Offset(w * 0.5f + lineHalfW, lineYBot),
                strokeWidth = 2f
            )

            // Secondary slim curve bar directly under the LED arc
            val subR = arcRadius - (if (isLandscape) h * 0.068f else w * 0.08f)
            drawArc(
                color = primaryColor.copy(alpha = 0.25f),
                startAngle = startAngle,
                sweepAngle = sweepTotal,
                useCenter = false,
                topLeft = Offset(arcCenter.x - subR, arcCenter.y - subR),
                size = Size(subR * 2, subR * 2),
                style = Stroke(width = 2.5f)
            )
        }

        // Giant central speed readout
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(top = if (isLandscape) 24.dp else 12.dp)
        ) {
            Text(
                text = "ONIX DIGITAL",
                style = TextStyle(
                    fontFamily = ShareTechMonoFamily,
                    fontSize = 11.sp,
                    letterSpacing = 4.sp,
                    color = primaryColor.copy(alpha = 0.72f)
                )
            )

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = state.speedKmh.roundToInt().toString(),
                    style = TextStyle(
                        fontFamily = OrbitronFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = speedFontSize,
                        color = if (state.isOverSpeed) ApexColors.RacingRedHot else Color.White,
                        fontFeatureSettings = "tnum",
                        letterSpacing = (-2).sp,
                        shadow = androidx.compose.ui.graphics.Shadow(
                            color = (if (state.isOverSpeed) ApexColors.RacingRed else primaryColor).copy(alpha = 0.55f),
                            blurRadius = 32f
                        )
                    )
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Text(
                    text = "km/h",
                    style = TextStyle(
                        fontFamily = ShareTechMonoFamily,
                        fontSize = 16.sp,
                        letterSpacing = 3.sp,
                        color = primaryColor
                    )
                )

                Text(
                    text = "M${state.gear}",
                    style = TextStyle(
                        fontFamily = OrbitronFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = if (state.rpm > 6800f) ApexColors.RacingRedHot else Color.White.copy(alpha = 0.9f),
                        fontFeatureSettings = "tnum"
                    )
                )

                Text(
                    text = "${(state.rpm / 1000f).let { String.format(java.util.Locale.US, "%.1f", it) }}k RPM",
                    style = TextStyle(
                        fontFamily = ShareTechMonoFamily,
                        fontSize = 13.sp,
                        color = ApexColors.MutedText,
                        fontFeatureSettings = "tnum"
                    )
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Quick Onix Color Scheme Toggle (Azul Ice <-> Âmbar Clássico)
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color(0x66121A24))
                    .border(1.dp, primaryColor.copy(alpha = 0.45f), RoundedCornerShape(50))
                    .clickable { onToggleColorScheme() }
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(primaryColor)
                )
                Text(
                    text = state.onixColorScheme.label.uppercase(),
                    style = TextStyle(
                        fontFamily = ShareTechMonoFamily,
                        fontSize = 11.sp,
                        letterSpacing = 1.5.sp,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                )
            }
        }
    }
}
