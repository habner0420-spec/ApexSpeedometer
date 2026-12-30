package com.apexspeed.hud.ui.gauges

import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.res.ResourcesCompat
import com.apexspeed.hud.R
import com.apexspeed.hud.model.TelemetryUiState
import com.apexspeed.hud.ui.components.drawAutomotiveNeedle
import com.apexspeed.hud.ui.components.drawDialText
import com.apexspeed.hud.ui.components.drawGlowArc
import com.apexspeed.hud.ui.components.pointOnCircle
import com.apexspeed.hud.ui.theme.ApexColors
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 9. Cyberpunk Quadra
 * Angular futuristic octagonal bezel in electric yellow, neon cyan, and crimson,
 * 260 km/h high-tech scale, reticle lines, and razor-sharp HUD aesthetics.
 */
@Composable
fun CyberpunkQuadraAnalogGauge(
    state: TelemetryUiState,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val orbitronBlack = ResourcesCompat.getFont(context, R.font.orbitron_black)
        ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    val monoTypeface = ResourcesCompat.getFont(context, R.font.share_tech_mono)
        ?: Typeface.MONOSPACE

    val yellow = ApexColors.ElectricYellow
    val cyan = ApexColors.NeonCyan
    val crimson = Color(0xFFFF003C)
    val maxSpeed = 260f

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF040308)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val center = Offset(w * 0.5f, h * 0.48f)
            val dialR = minOf(w, h) * 0.42f

            val startAngle = 135f
            val sweepTotal = 270f
            val speedRatio = (state.speedKmh / maxSpeed).coerceIn(0f, 1f)
            val needleAngle = startAngle + speedRatio * sweepTotal

            // Ambient electric yellow/crimson split halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(crimson.copy(alpha = 0.16f), yellow.copy(alpha = 0.05f), Color.Transparent),
                    center = center,
                    radius = dialR * 1.45f
                ),
                radius = dialR * 1.45f,
                center = center
            )

            // Angular chamfered octagonal frame
            fun polygonPath(radius: Float, sides: Int = 8, offsetDeg: Float = 22.5f): Path {
                return Path().apply {
                    for (i in 0 until sides) {
                        val ang = Math.toRadians((i * 360.0 / sides) + offsetDeg)
                        val px = center.x + (cos(ang) * radius).toFloat()
                        val py = center.y + (sin(ang) * radius).toFloat()
                        if (i == 0) moveTo(px, py) else lineTo(px, py)
                    }
                    close()
                }
            }

            // Outer frame glow & fill
            val outerOct = polygonPath(dialR * 1.07f)
            drawPath(outerOct, color = yellow.copy(alpha = 0.18f), style = Stroke(width = 14f))
            drawPath(outerOct, color = yellow, style = Stroke(width = 3.5f))
            val innerOct = polygonPath(dialR * 0.99f)
            drawPath(
                innerOct,
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF140814), Color(0xFF06040A)),
                    center = center,
                    radius = dialR
                )
            )
            drawPath(innerOct, color = cyan.copy(alpha = 0.55f), style = Stroke(width = 2f))

            // High-tech reticle corner brackets on landscape/sides
            val sideOffset = dialR * 1.18f
            if (w > dialR * 2.5f) {
                drawLine(cyan, Offset(center.x - sideOffset, center.y - 36f), Offset(center.x - sideOffset, center.y + 36f), 4f)
                drawLine(crimson, Offset(center.x + sideOffset, center.y - 36f), Offset(center.x + sideOffset, center.y + 36f), 4f)
                drawDialText("SYS//2077", Offset(center.x - sideOffset - 46f, center.y), 20f, cyan, monoTypeface)
                drawDialText("RPM ${(state.rpm / 1000f).let { String.format(java.util.Locale.US, "%.1f", it) }}", Offset(center.x + sideOffset + 54f, center.y), 20f, yellow, monoTypeface)
            }

            // Segmented angular speed arc
            val arcR = dialR * 0.82f
            drawArc(
                color = Color(0xFF1F1624),
                startAngle = startAngle,
                sweepAngle = sweepTotal,
                useCenter = false,
                topLeft = Offset(center.x - arcR, center.y - arcR),
                size = Size(arcR * 2, arcR * 2),
                style = Stroke(width = dialR * 0.065f, cap = StrokeCap.Butt)
            )

            val activeColor = when {
                speedRatio > 0.78f -> crimson
                speedRatio > 0.45f -> yellow
                else -> cyan
            }
            drawGlowArc(
                color = activeColor,
                startAngle = startAngle,
                sweepAngle = sweepTotal * speedRatio,
                topLeft = Offset(center.x - arcR, center.y - arcR),
                size = Size(arcR * 2, arcR * 2),
                strokeWidth = dialR * 0.065f,
                cap = StrokeCap.Butt,
                glowMultiplier = 1.1f
            )

            // Crisp Cyberpunk tick marks 0..260
            for (v in 0..260 step 10) {
                val frac = v / maxSpeed
                val angle = startAngle + frac * sweepTotal
                val isMajor = v % 20 == 0
                val isLit = v <= state.speedKmh
                val tickCol = when {
                    v >= 200 -> crimson
                    isLit -> yellow
                    else -> cyan.copy(alpha = 0.45f)
                }
                val p1 = pointOnCircle(center, dialR * if (isMajor) 0.70f else 0.74f, angle)
                val p2 = pointOnCircle(center, dialR * 0.89f, angle)
                drawLine(
                    color = tickCol,
                    start = p1,
                    end = p2,
                    strokeWidth = if (isMajor) 4f else 2f,
                    cap = StrokeCap.Butt
                )
                if (v % 40 == 0 || v == 260) {
                    val labelPos = pointOnCircle(center, dialR * 0.58f, angle)
                    drawDialText(
                        text = v.toString(),
                        center = labelPos,
                        textSizePx = dialR * 0.092f,
                        color = if (v >= 200) crimson else if (isLit) yellow else cyan,
                        typeface = monoTypeface
                    )
                }
            }

            // Inner crosshair tag
            drawDialText(
                text = "QUADRA // V-TECH",
                center = Offset(center.x, center.y - dialR * 0.28f),
                textSizePx = dialR * 0.068f,
                color = yellow.copy(alpha = 0.85f),
                typeface = monoTypeface
            )

            // Sharp needle in electric crimson/yellow
            drawAutomotiveNeedle(
                center = center,
                length = dialR * 0.76f,
                tailLength = dialR * 0.14f,
                baseHalfWidth = dialR * 0.028f,
                angleDeg = needleAngle,
                bodyColor = crimson,
                glowColor = yellow,
                coreColor = yellow,
                hubRadius = dialR * 0.085f
            )

            // Bottom integrated digital speed
            drawDialText(
                text = state.speedKmh.roundToInt().toString(),
                center = Offset(center.x, center.y + dialR * 0.42f),
                textSizePx = dialR * 0.27f,
                color = if (state.isOverSpeed) crimson else yellow,
                typeface = orbitronBlack,
                glowColor = if (state.isOverSpeed) crimson else yellow
            )
            drawDialText(
                text = "KM/H  //  G${state.gear}",
                center = Offset(center.x, center.y + dialR * 0.60f),
                textSizePx = dialR * 0.08f,
                color = cyan,
                typeface = monoTypeface
            )
        }
    }
}
