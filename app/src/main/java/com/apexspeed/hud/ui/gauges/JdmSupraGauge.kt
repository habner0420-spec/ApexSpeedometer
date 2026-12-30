package com.apexspeed.hud.ui.gauges

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.apexspeed.hud.model.TelemetryUiState
import com.apexspeed.hud.ui.components.drawDialText
import com.apexspeed.hud.ui.theme.ApexColors
import com.apexspeed.hud.ui.theme.ChakraPetchFamily
import com.apexspeed.hud.ui.theme.ShareTechMonoFamily
import java.util.Locale
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * 6. JDM Supra / Skyline 90s
 * Iconic ascending curved fluorescent RPM bar graph (cyan/green -> amber -> red)
 * paired with nostalgic crisp green-cyan digital speed readout.
 */
@Composable
fun JdmSupraGauge(
    state: TelemetryUiState,
    modifier: Modifier = Modifier
) {
    val jdmCyan = Color(0xFF00FFD1)
    val jdmGreen = Color(0xFF39FF5A)
    val jdmYellow = Color(0xFFFFD600)
    val jdmRed = Color(0xFFFF2438)
    val rpmRatio = ((state.rpm - 500f) / (state.maxRpm - 500f)).coerceIn(0f, 1f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF010606)),
        contentAlignment = Alignment.Center
    ) {
        val isLandscape = maxWidth > maxHeight
        val refSize = min(maxWidth, maxHeight)
        val speedSp = (if (isLandscape) refSize.value * 0.44f else refSize.value * 0.34f).coerceIn(72f, 200f).sp

        // Fullscreen Canvas for the sweeping 90s rising fluorescent tachometer bar graph
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Subtle retro scanlines atmosphere
            var y = 0f
            while (y < h) {
                drawLine(
                    color = jdmCyan.copy(alpha = 0.025f),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.5f
                )
                y += 10f
            }

            // Sweeping curved bar graph across the upper half
            val barCount = 42
            val marginX = w * 0.06f
            val totalW = w - marginX * 2f
            val stepW = totalW / barCount
            val barW = stepW * 0.72f
            val baseLineY = h * if (isLandscape) 0.46f else 0.44f
            val maxHeight = h * if (isLandscape) 0.30f else 0.22f
            val activeBars = (rpmRatio * barCount).roundToInt()

            for (i in 0 until barCount) {
                val frac = i.toFloat() / (barCount - 1)
                // Iconic exponential JDM tach curve
                val barH = maxHeight * (0.14f + 0.86f * frac.pow(1.45f))
                val x = marginX + i * stepW
                val yTop = baseLineY - barH

                val barColor = when {
                    frac >= 0.84f -> jdmRed
                    frac >= 0.68f -> jdmYellow
                    frac >= 0.35f -> jdmGreen
                    else -> jdmCyan
                }
                val isLit = i < activeBars

                if (isLit) {
                    // Glow behind fluorescent bar
                    drawRoundRect(
                        color = barColor.copy(alpha = 0.26f),
                        topLeft = Offset(x - 2f, yTop - 3f),
                        size = Size(barW + 4f, barH + 6f),
                        cornerRadius = CornerRadius(3f, 3f)
                    )
                }
                // Segmented vertical bar cells (2-cell to 6-cell feel)
                val segH = (if (isLandscape) 10f else 8f)
                val gapH = 4f
                var currY = baseLineY - segH
                while (currY >= yTop) {
                    drawRect(
                        color = if (isLit) barColor else barColor.copy(alpha = 0.11f),
                        topLeft = Offset(x, currY),
                        size = Size(barW, segH)
                    )
                    currY -= (segH + gapH)
                }

                // Scale numbers 1..8 under baseline
                if (i % 5 == 4) {
                    val label = ((i + 1) / 5).toString()
                    drawDialText(
                        text = label,
                        center = Offset(x + barW * 0.5f, baseLineY + (if (isLandscape) 22f else 18f)),
                        textSizePx = if (isLandscape) 28f else 22f,
                        color = if (frac >= 0.84f) jdmRed else jdmCyan.copy(alpha = 0.85f)
                    )
                }
            }

            // Glowing baseline rail under graph
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(jdmCyan, jdmGreen, jdmYellow, jdmRed),
                    startX = marginX,
                    endX = marginX + totalW
                ),
                start = Offset(marginX, baseLineY + 4f),
                end = Offset(marginX + totalW, baseLineY + 4f),
                strokeWidth = 3f
            )
        }

        // Digital nostalgic readout tucked in lower half
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = if (isLandscape) 52.dp else 110.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "TURBO",
                        style = TextStyle(
                            fontFamily = ShareTechMonoFamily,
                            fontSize = 10.sp,
                            letterSpacing = 2.sp,
                            color = jdmGreen.copy(alpha = 0.7f)
                        )
                    )
                    Text(
                        text = String.format(Locale.US, "%.1f", state.turboBoostBar.coerceAtLeast(0f)),
                        style = TextStyle(
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 26.sp,
                            color = jdmYellow,
                            fontFeatureSettings = "tnum"
                        )
                    )
                    Text(
                        text = "BAR",
                        style = TextStyle(
                            fontFamily = ShareTechMonoFamily,
                            fontSize = 9.sp,
                            color = ApexColors.MutedText
                        )
                    )
                }

                // Giant retro speed
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = state.speedKmh.roundToInt().toString(),
                        style = TextStyle(
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontStyle = FontStyle.Italic,
                            fontSize = speedSp,
                            color = if (state.isOverSpeed) jdmRed else jdmCyan,
                            fontFeatureSettings = "tnum",
                            shadow = Shadow(
                                color = (if (state.isOverSpeed) jdmRed else jdmCyan).copy(alpha = 0.72f),
                                blurRadius = 30f
                            )
                        )
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "GEAR",
                        style = TextStyle(
                            fontFamily = ShareTechMonoFamily,
                            fontSize = 10.sp,
                            letterSpacing = 2.sp,
                            color = jdmGreen.copy(alpha = 0.7f)
                        )
                    )
                    Text(
                        text = state.gear.toString(),
                        style = TextStyle(
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 32.sp,
                            color = if (rpmRatio > 0.85f) jdmRed else jdmGreen,
                            fontFeatureSettings = "tnum"
                        )
                    )
                    Text(
                        text = "KM/H",
                        style = TextStyle(
                            fontFamily = ShareTechMonoFamily,
                            fontSize = 10.sp,
                            color = jdmCyan
                        )
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "SUPRA / GT-R  •  DIGITAL CLUSTER 1994",
                style = TextStyle(
                    fontFamily = ShareTechMonoFamily,
                    fontSize = 10.sp,
                    letterSpacing = 3.sp,
                    color = jdmCyan.copy(alpha = 0.55f)
                )
            )
        }
    }
}
