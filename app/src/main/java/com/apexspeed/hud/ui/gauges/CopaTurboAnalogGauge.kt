package com.apexspeed.hud.ui.gauges

import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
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
import java.util.Locale
import kotlin.math.roundToInt

/**
 * 8. Copa Turbo
 * Aggressive red & orange racing dial, prominent redline danger zone,
 * white motorsport needle with crimson core, plus turbo boost & gear readout.
 */
@Composable
fun CopaTurboAnalogGauge(
    state: TelemetryUiState,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val chakraItalic = ResourcesCompat.getFont(context, R.font.chakra_petch_bold_italic)
        ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC)
    val monoTypeface = ResourcesCompat.getFont(context, R.font.share_tech_mono)
        ?: Typeface.MONOSPACE

    val maxSpeed = 240f
    val orange = ApexColors.CopaOrange
    val red = ApexColors.RacingRed

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF060201)),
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

            // Fiery racing ambient backlight
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(orange.copy(alpha = 0.22f), red.copy(alpha = 0.08f), Color.Transparent),
                    center = center,
                    radius = dialR * 1.48f
                ),
                radius = dialR * 1.48f,
                center = center
            )

            // Dark carbon-anodized bezel with red rim
            drawMetallicBezel(
                center = center,
                radius = dialR * 1.03f,
                ringWidth = dialR * 0.08f,
                highlightColor = Color(0xFFFFA57A),
                midColor = Color(0xFF331812),
                darkColor = Color(0xFF0C0504),
                innerRimGlow = red
            )

            // Matte racing dial face
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF210B07), Color(0xFF0C0403), Color(0xFF040202)),
                    center = center,
                    radius = dialR * 0.96f
                ),
                radius = dialR * 0.96f,
                center = center
            )

            // Highlighted redline arc zone (180..240 km/h)
            val redStart = startAngle + sweepTotal * (180f / maxSpeed)
            val redSweep = sweepTotal * (60f / maxSpeed)
            val trackR = dialR * 0.86f
            drawArc(
                color = red.copy(alpha = 0.48f),
                startAngle = redStart,
                sweepAngle = redSweep,
                useCenter = false,
                topLeft = Offset(center.x - trackR, center.y - trackR),
                size = Size(trackR * 2, trackR * 2),
                style = Stroke(width = dialR * 0.09f, cap = StrokeCap.Butt)
            )

            // Active glowing orange-to-red progress arc
            drawGlowArc(
                color = if (state.speedKmh >= 180f) red else orange,
                startAngle = startAngle,
                sweepAngle = sweepTotal * speedRatio,
                topLeft = Offset(center.x - trackR, center.y - trackR),
                size = Size(trackR * 2, trackR * 2),
                strokeWidth = dialR * 0.036f,
                cap = StrokeCap.Round,
                glowMultiplier = 1.0f
            )

            // Racing dial ticks 0..240
            for (v in 0..240 step 10) {
                val frac = v / maxSpeed
                val angle = startAngle + frac * sweepTotal
                val isMajor = v % 20 == 0
                val isRed = v >= 180
                val outer = pointOnCircle(center, dialR * 0.91f, angle)
                val inner = pointOnCircle(center, dialR * if (isMajor) 0.75f else 0.81f, angle)
                drawLine(
                    color = if (isRed) red else if (isMajor) Color.White else orange.copy(alpha = 0.75f),
                    start = inner,
                    end = outer,
                    strokeWidth = if (isMajor) 4.4f else 2.2f,
                    cap = StrokeCap.Butt
                )
                if (isMajor) {
                    val pos = pointOnCircle(center, dialR * 0.64f, angle)
                    drawDialText(
                        text = v.toString(),
                        center = pos,
                        textSizePx = dialR * 0.11f,
                        color = if (isRed) red else Color(0xFFFFEFE6),
                        typeface = chakraItalic
                    )
                }
            }

            // Branding crest
            drawDialText(
                text = "COPA TURBO",
                center = Offset(center.x, center.y - dialR * 0.30f),
                textSizePx = dialR * 0.088f,
                color = orange,
                typeface = chakraItalic
            )

            // Turbo Pressure + Gear mini-pods inside dial
            val podY = center.y + dialR * 0.38f
            val podW = dialR * 0.56f
            val podH = dialR * 0.24f
            drawRoundRect(
                color = Color(0xFF140705),
                topLeft = Offset(center.x - podW / 2f, podY - podH / 2f),
                size = Size(podW, podH),
                cornerRadius = CornerRadius(dialR * 0.04f, dialR * 0.04f)
            )
            drawRoundRect(
                color = orange.copy(alpha = 0.55f),
                topLeft = Offset(center.x - podW / 2f, podY - podH / 2f),
                size = Size(podW, podH),
                cornerRadius = CornerRadius(dialR * 0.04f, dialR * 0.04f),
                style = Stroke(width = 2f)
            )
            drawDialText(
                text = String.format(Locale.US, "+%.1fB", state.turboBoostBar.coerceAtLeast(0f)),
                center = Offset(center.x - podW * 0.22f, podY),
                textSizePx = dialR * 0.11f,
                color = orange,
                typeface = monoTypeface
            )
            drawLine(
                color = Color.White.copy(alpha = 0.2f),
                start = Offset(center.x, podY - podH * 0.3f),
                end = Offset(center.x, podY + podH * 0.3f),
                strokeWidth = 2f
            )
            drawDialText(
                text = "M${state.gear}",
                center = Offset(center.x + podW * 0.24f, podY),
                textSizePx = dialR * 0.12f,
                color = Color.White,
                typeface = chakraItalic
            )

            drawDialText(
                text = "${state.speedKmh.roundToInt()} KM/H",
                center = Offset(center.x, center.y + dialR * 0.62f),
                textSizePx = dialR * 0.105f,
                color = if (state.isOverSpeed) red else Color.White.copy(alpha = 0.9f),
                typeface = monoTypeface
            )

            // Competition white needle with crimson core
            drawAutomotiveNeedle(
                center = center,
                length = dialR * 0.80f,
                tailLength = dialR * 0.18f,
                baseHalfWidth = dialR * 0.036f,
                angleDeg = needleAngle,
                bodyColor = Color.White,
                glowColor = red,
                coreColor = red,
                hubRadius = dialR * 0.095f
            )

            drawDialGlassReflection(center = center, radius = dialR * 0.96f, alpha = 0.07f)
        }
    }
}
