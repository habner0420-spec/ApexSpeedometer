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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.apexspeed.hud.model.TelemetryUiState
import com.apexspeed.hud.ui.theme.ApexColors
import com.apexspeed.hud.ui.theme.RajdhaniFamily
import com.apexspeed.hud.ui.theme.ShareTechMonoFamily
import java.util.Locale
import kotlin.math.roundToInt

/**
 * 2. Audi RS Virtual Cockpit
 * S-Line black & crimson aesthetic, giant condensed speed, sharp gear indicator,
 * angled twin wing RPM tach, and dynamic Turbo Boost (+0.0 to +1.8 BAR) bar.
 */
@Composable
fun AudiRsCockpitGauge(
    state: TelemetryUiState,
    modifier: Modifier = Modifier
) {
    val rsRed = Color(0xFFE5092A)
    val rsWhite = Color(0xFFF6F8FC)
    val rpmRatio = ((state.rpm - 800f) / (state.maxRpm - 800f)).coerceIn(0f, 1f)
    val boostDisplay = state.turboBoostBar.coerceIn(0f, 1.8f)
    val boostRatio = (boostDisplay / 1.8f).coerceIn(0f, 1f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF14070A), ApexColors.OledBlack),
                    radius = 900f
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        val isLandscape = maxWidth > maxHeight
        val refSize = min(maxWidth, maxHeight)
        val speedSp = (if (isLandscape) refSize.value * 0.50f else refSize.value * 0.42f).coerceIn(88f, 240f).sp

        // Background Canvas: RS boomerang RPM hockey-stick bars + subtle carbon grid glow
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Subtle red horizon glow
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(rsRed.copy(alpha = 0.08f * rpmRatio), Color.Transparent, rsRed.copy(alpha = 0.06f)),
                    startY = 0f,
                    endY = h
                )
            )

            // Signature RS Virtual Cockpit parallelogram RPM scale across the top
            val barCount = 34
            val marginX = w * 0.08f
            val totalW = w - marginX * 2f
            val segW = totalW / barCount
            val barTopY = h * if (isLandscape) 0.14f else 0.24f
            val maxBarH = h * if (isLandscape) 0.11f else 0.075f
            val skew = segW * 0.55f

            for (i in 0 until barCount) {
                val frac = i.toFloat() / (barCount - 1)
                val lit = frac <= rpmRatio
                val barH = maxBarH * (0.45f + 0.55f * frac)
                val x = marginX + i * segW + 2f
                val yBot = barTopY + maxBarH
                val yTop = yBot - barH

                val color = when {
                    frac >= 0.85f -> rsRed
                    frac >= 0.72f -> Color(0xFFFF6D1F)
                    else -> rsWhite
                }

                val path = Path().apply {
                    moveTo(x + skew, yTop)
                    lineTo(x + segW - 3f + skew, yTop)
                    lineTo(x + segW - 3f, yBot)
                    lineTo(x, yBot)
                    close()
                }
                if (lit) {
                    drawPath(path, color = color.copy(alpha = 0.28f))
                }
                drawPath(
                    path = path,
                    color = if (lit) color else Color(0xFF1F242D)
                )
            }

            // RS side angular red accent slashes flanking the center
            val leftSlash = Path().apply {
                moveTo(w * 0.07f, h * 0.38f)
                lineTo(w * 0.11f, h * 0.38f)
                lineTo(w * 0.07f, h * 0.68f)
                lineTo(w * 0.03f, h * 0.68f)
                close()
            }
            val rightSlash = Path().apply {
                moveTo(w * 0.93f, h * 0.38f)
                lineTo(w * 0.97f, h * 0.38f)
                lineTo(w * 0.93f, h * 0.68f)
                lineTo(w * 0.89f, h * 0.68f)
                close()
            }
            drawPath(leftSlash, brush = Brush.verticalGradient(listOf(rsRed, rsRed.copy(alpha = 0.15f))))
            drawPath(rightSlash, brush = Brush.verticalGradient(listOf(rsRed, rsRed.copy(alpha = 0.15f))))
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(modifier = Modifier.height(if (isLandscape) 44.dp else 20.dp))

            // RS Rhombus badge + RPM readout
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .background(rsRed, RoundedCornerShape(3.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "RS",
                        style = TextStyle(
                            fontFamily = RajdhaniFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            letterSpacing = 1.sp,
                            color = Color.White
                        )
                    )
                }
                Text(
                    text = "${state.rpm.roundToInt()} RPM",
                    style = TextStyle(
                        fontFamily = ShareTechMonoFamily,
                        fontSize = 13.sp,
                        letterSpacing = 1.5.sp,
                        color = if (rpmRatio > 0.85f) rsRed else ApexColors.MutedText,
                        fontFeatureSettings = "tnum"
                    )
                )
            }

            // Speed + Gear Row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = state.speedKmh.roundToInt().toString(),
                    style = TextStyle(
                        fontFamily = RajdhaniFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = speedSp,
                        color = if (state.isOverSpeed) rsRed else rsWhite,
                        fontFeatureSettings = "tnum",
                        letterSpacing = (-3).sp,
                        shadow = Shadow(
                            color = rsRed.copy(alpha = if (rpmRatio > 0.7f || state.isOverSpeed) 0.65f else 0.25f),
                            blurRadius = 28f
                        )
                    )
                )

                Spacer(modifier = Modifier.width(18.dp))

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .border(
                                width = 2.dp,
                                color = if (rpmRatio > 0.85f) rsRed else rsRed.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(8.dp)
                            )
                            .background(Color(0x8814080B), RoundedCornerShape(8.dp))
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (state.speedKmh < 1f) "D1" else "M${state.gear}",
                            style = TextStyle(
                                fontFamily = RajdhaniFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = if (isLandscape) 40.sp else 32.sp,
                                color = rsWhite,
                                fontFeatureSettings = "tnum"
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "KM/H",
                        style = TextStyle(
                            fontFamily = ShareTechMonoFamily,
                            fontSize = 12.sp,
                            letterSpacing = 2.sp,
                            color = rsRed
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(if (isLandscape) 12.dp else 22.dp))

            // Dynamic Turbo Boost Bar (+0.0 to +1.8 BAR)
            Column(
                modifier = Modifier.fillMaxWidth(if (isLandscape) 0.62f else 0.84f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "TURBO BOOST",
                        style = TextStyle(
                            fontFamily = ShareTechMonoFamily,
                            fontSize = 11.sp,
                            letterSpacing = 2.sp,
                            color = ApexColors.MutedText
                        )
                    )
                    Text(
                        text = String.format(Locale.US, "+%.2f BAR", boostDisplay),
                        style = TextStyle(
                            fontFamily = ShareTechMonoFamily,
                            fontSize = 14.sp,
                            letterSpacing = 1.sp,
                            color = if (boostDisplay > 1.35f) rsRed else rsWhite,
                            fontFeatureSettings = "tnum"
                        )
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    drawRoundRect(
                        color = Color(0xFF1A1E26),
                        cornerRadius = CornerRadius(4f, 4f),
                        size = Size(w, h)
                    )
                    val fillW = w * boostRatio
                    if (fillW > 2f) {
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color(0xFF9EA8B8), rsWhite, rsRed),
                                startX = 0f,
                                endX = w
                            ),
                            cornerRadius = CornerRadius(4f, 4f),
                            size = Size(fillW, h)
                        )
                    }
                    // Scale ticks for 0.6 and 1.2 BAR
                    listOf(0.333f, 0.666f).forEach { mark ->
                        drawLine(
                            color = Color.Black.copy(alpha = 0.7f),
                            start = Offset(w * mark, 0f),
                            end = Offset(w * mark, h),
                            strokeWidth = 3f
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 3.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    listOf("0.0", "0.6", "1.2", "1.8").forEach { tick ->
                        Text(
                            text = tick,
                            style = TextStyle(
                                fontFamily = ShareTechMonoFamily,
                                fontSize = 10.sp,
                                color = ApexColors.MutedText.copy(alpha = 0.7f)
                            )
                        )
                    }
                }
            }
        }
    }
}
