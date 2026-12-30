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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.res.ResourcesCompat
import com.apexspeed.hud.R
import com.apexspeed.hud.model.TelemetryUiState
import com.apexspeed.hud.ui.components.drawAutomotiveNeedle
import com.apexspeed.hud.ui.components.drawDialGlassReflection
import com.apexspeed.hud.ui.components.drawDialText
import com.apexspeed.hud.ui.components.drawGlowArc
import com.apexspeed.hud.ui.components.drawMetallicBezel
import com.apexspeed.hud.ui.components.pointOnCircle
import com.apexspeed.hud.ui.theme.ApexColors
import kotlin.math.roundToInt

/**
 * 7. NFS Underground Neon
 * Futuristic circular dial with glowing neon cyan-to-green arc trailing the needle,
 * luminous sweep trail, crisp scale ticks up to 260 km/h, and large digital readout at the base.
 */
@Composable
fun NfsNeonAnalogGauge(
    state: TelemetryUiState,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val orbitronBold = ResourcesCompat.getFont(context, R.font.orbitron_bold)
        ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    val monoTypeface = ResourcesCompat.getFont(context, R.font.share_tech_mono)
        ?: Typeface.MONOSPACE

    val maxSpeed = 260f
    val neonCyan = ApexColors.NeonCyan
    val neonGreen = ApexColors.NeonGreen
    val neonHot = Color(0xFFFF2A6D)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF01050A)),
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

            // Ambient underglow behind dial (NFS street vibe)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(neonCyan.copy(alpha = 0.22f), neonGreen.copy(alpha = 0.06f), Color.Transparent),
                    center = center,
                    radius = dialR * 1.55f
                ),
                radius = dialR * 1.55f,
                center = center
            )

            // Brushed dark gunmetal bezel with neon inner rim
            drawMetallicBezel(
                center = center,
                radius = dialR * 1.03f,
                ringWidth = dialR * 0.075f,
                highlightColor = Color(0xFF9CDDF2),
                midColor = Color(0xFF1F2D3A),
                darkColor = Color(0xFF050A10),
                innerRimGlow = neonCyan
            )

            // Deep glossy navy-black dial face
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF091B2B), Color(0xFF030910), Color(0xFF000204)),
                    center = center,
                    radius = dialR * 0.96f
                ),
                radius = dialR * 0.96f,
                center = center
            )

            // Concentric tech rings
            drawCircle(
                color = neonCyan.copy(alpha = 0.14f),
                radius = dialR * 0.62f,
                center = center,
                style = Stroke(width = 1.8f)
            )
            drawCircle(
                color = neonGreen.copy(alpha = 0.14f),
                radius = dialR * 0.45f,
                center = center,
                style = Stroke(width = 1.5f)
            )

            // Luminous sweep trail following the needle
            val trailSweep = sweepTotal * speedRatio
            val trailR = dialR * 0.78f
            if (trailSweep > 1f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        0.0f to Color.Transparent,
                        0.37f to Color.Transparent,
                        0.55f to neonCyan.copy(alpha = 0.25f),
                        0.85f to neonGreen.copy(alpha = 0.35f),
                        1.0f to neonHot.copy(alpha = 0.45f),
                        center = center
                    ),
                    startAngle = startAngle,
                    sweepAngle = trailSweep,
                    useCenter = false,
                    topLeft = Offset(center.x - trailR, center.y - trailR),
                    size = Size(trailR * 2, trailR * 2),
                    style = Stroke(width = dialR * 0.22f, cap = StrokeCap.Butt)
                )
            }

            // Outer glowing neon progress arc
            val arcR = dialR * 0.89f
            drawArc(
                color = Color(0xFF0C2230),
                startAngle = startAngle,
                sweepAngle = sweepTotal,
                useCenter = false,
                topLeft = Offset(center.x - arcR, center.y - arcR),
                size = Size(arcR * 2, arcR * 2),
                style = Stroke(width = dialR * 0.042f, cap = StrokeCap.Round)
            )
            val activeArcColor = when {
                speedRatio >= 0.82f -> neonHot
                speedRatio >= 0.50f -> neonGreen
                else -> neonCyan
            }
            drawGlowArc(
                color = activeArcColor,
                startAngle = startAngle,
                sweepAngle = trailSweep,
                topLeft = Offset(center.x - arcR, center.y - arcR),
                size = Size(arcR * 2, arcR * 2),
                strokeWidth = dialR * 0.045f,
                cap = StrokeCap.Round,
                glowMultiplier = 1.25f
            )

            // Scale ticks 0..260 every 10 km/h (major every 20)
            for (v in 0..260 step 10) {
                val frac = v / maxSpeed
                val angle = startAngle + frac * sweepTotal
                val isMajor = v % 20 == 0
                val isLit = v <= state.speedKmh
                val isRed = v >= 220

                val tickColor = when {
                    isRed -> neonHot
                    isLit -> if (frac > 0.5f) neonGreen else neonCyan
                    else -> Color(0xFF2E4D5F)
                }

                val outer = pointOnCircle(center, dialR * 0.83f, angle)
                val inner = pointOnCircle(center, dialR * if (isMajor) 0.72f else 0.77f, angle)
                drawLine(
                    color = tickColor,
                    start = inner,
                    end = outer,
                    strokeWidth = if (isMajor) 3.8f else 2f,
                    cap = StrokeCap.Round
                )

                if (isMajor) {
                    val textPos = pointOnCircle(center, dialR * 0.61f, angle)
                    drawDialText(
                        text = v.toString(),
                        center = textPos,
                        textSizePx = dialR * 0.095f,
                        color = if (isLit) Color.White else Color(0xFF5D8EA8),
                        typeface = orbitronBold,
                        glowColor = if (isLit) tickColor else null
                    )
                }
            }

            // Neon automotive needle
            drawAutomotiveNeedle(
                center = center,
                length = dialR * 0.80f,
                tailLength = dialR * 0.17f,
                baseHalfWidth = dialR * 0.032f,
                angleDeg = needleAngle,
                bodyColor = activeArcColor,
                glowColor = activeArcColor,
                coreColor = Color.White,
                hubRadius = dialR * 0.09f
            )

            // Large integrated digital readout at base of dial
            drawDialText(
                text = state.speedKmh.roundToInt().toString(),
                center = Offset(center.x, center.y + dialR * 0.42f),
                textSizePx = dialR * 0.28f,
                color = if (state.isOverSpeed) neonHot else Color.White,
                typeface = orbitronBold,
                glowColor = if (state.isOverSpeed) neonHot else neonCyan
            )
            drawDialText(
                text = "KM/H  •  M${state.gear}",
                center = Offset(center.x, center.y + dialR * 0.60f),
                textSizePx = dialR * 0.085f,
                color = neonGreen,
                typeface = monoTypeface
            )

            drawDialGlassReflection(center = center, radius = dialR * 0.96f, alpha = 0.085f)
        }
    }
}
