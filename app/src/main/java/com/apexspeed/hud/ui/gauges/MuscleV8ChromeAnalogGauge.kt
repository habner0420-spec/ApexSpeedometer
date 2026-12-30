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
import com.apexspeed.hud.ui.components.drawMetallicBezel
import com.apexspeed.hud.ui.components.pointOnCircle
import com.apexspeed.hud.ui.theme.ApexColors
import kotlin.math.roundToInt

/**
 * 10. Muscle V8 Cromado
 * Realistic brushed chrome metallic bezel with subtle rivets, warm classic incandescent
 * amber lighting, crisp precision markings, and high-contrast classic red needle.
 */
@Composable
fun MuscleV8ChromeAnalogGauge(
    state: TelemetryUiState,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val rajdhaniBold = ResourcesCompat.getFont(context, R.font.rajdhani_bold)
        ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    val monoTypeface = ResourcesCompat.getFont(context, R.font.share_tech_mono)
        ?: Typeface.MONOSPACE

    val warmBulb = Color(0xFFFFD8A6)
    val warmAmber = Color(0xFFFF9F2E)
    val classicRed = Color(0xFFE01F2D)
    val maxSpeed = 240f

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF040302)),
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

            // Warm vintage ambient dash glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(warmAmber.copy(alpha = 0.16f), Color.Transparent),
                    center = center,
                    radius = dialR * 1.45f
                ),
                radius = dialR * 1.45f,
                center = center
            )

            // Realistic thick brushed chrome bezel
            drawMetallicBezel(
                center = center,
                radius = dialR * 1.035f,
                ringWidth = dialR * 0.105f,
                highlightColor = Color(0xFFF6F9FC),
                midColor = Color(0xFF6B7482),
                darkColor = Color(0xFF1A1E24),
                innerRimGlow = warmBulb.copy(alpha = 0.45f)
            )

            // Chrome mounting rivets around bezel
            for (i in 0 until 8) {
                val rPos = pointOnCircle(center, dialR * 1.035f, i * 45f + 22.5f)
                drawCircle(color = Color(0xFF1C2026), radius = dialR * 0.018f, center = rPos)
                drawCircle(color = Color(0xFFDDE5EE), radius = dialR * 0.011f, center = Offset(rPos.x - 1f, rPos.y - 1f))
            }

            // Deep satin black dial face with subtle warm center lighting
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF201A14), Color(0xFF0C0A08), Color(0xFF040404)),
                    center = Offset(center.x, center.y - dialR * 0.15f),
                    radius = dialR * 0.96f
                ),
                radius = dialR * 0.95f,
                center = center
            )

            // Inner chrome pinstripe ring
            drawCircle(
                color = ApexColors.ChromeBright.copy(alpha = 0.42f),
                radius = dialR * 0.89f,
                center = center,
                style = Stroke(width = 2.2f)
            )

            // Vintage ticks 0..240 km/h
            for (v in 0..240 step 5) {
                val frac = v / maxSpeed
                val angle = startAngle + frac * sweepTotal
                val isMajor = v % 20 == 0
                val isMid = v % 10 == 0 && !isMajor
                val isRed = v >= 180

                val outer = pointOnCircle(center, dialR * 0.85f, angle)
                val inner = pointOnCircle(
                    center,
                    dialR * when {
                        isMajor -> 0.72f
                        isMid -> 0.77f
                        else -> 0.80f
                    },
                    angle
                )
                drawLine(
                    color = if (isRed) classicRed else if (isMajor) warmBulb else Color(0xFF9C8E7A),
                    start = inner,
                    end = outer,
                    strokeWidth = if (isMajor) 4.5f else if (isMid) 2.6f else 1.5f,
                    cap = StrokeCap.Butt
                )

                if (isMajor) {
                    val pos = pointOnCircle(center, dialR * 0.61f, angle)
                    drawDialText(
                        text = v.toString(),
                        center = pos,
                        textSizePx = dialR * 0.115f,
                        color = if (isRed) classicRed else warmBulb,
                        typeface = rajdhaniBold
                    )
                }
            }

            // Classic American muscle badge
            drawDialText(
                text = "MUSCLE V8",
                center = Offset(center.x, center.y - dialR * 0.28f),
                textSizePx = dialR * 0.092f,
                color = warmBulb,
                typeface = rajdhaniBold
            )
            drawDialText(
                text = "KM/H",
                center = Offset(center.x, center.y - dialR * 0.17f),
                textSizePx = dialR * 0.068f,
                color = warmAmber,
                typeface = monoTypeface
            )

            // Mechanical rolling-drum style odometer/digital speed window at base
            val drumW = dialR * 0.50f
            val drumH = dialR * 0.20f
            val drumTL = Offset(center.x - drumW / 2f, center.y + dialR * 0.36f)
            drawRoundRect(
                color = Color(0xFF0A0908),
                topLeft = drumTL,
                size = Size(drumW, drumH),
                cornerRadius = CornerRadius(6f, 6f)
            )
            drawRoundRect(
                color = ApexColors.ChromeMid.copy(alpha = 0.8f),
                topLeft = drumTL,
                size = Size(drumW, drumH),
                cornerRadius = CornerRadius(6f, 6f),
                style = Stroke(width = 2.5f)
            )
            drawDialText(
                text = String.format(java.util.Locale.US, "%03d", state.speedKmh.roundToInt()),
                center = Offset(center.x, drumTL.y + drumH * 0.5f),
                textSizePx = dialR * 0.145f,
                color = if (state.isOverSpeed) classicRed else warmBulb,
                typeface = monoTypeface
            )
            drawDialText(
                text = "M${state.gear} · ${(state.rpm).roundToInt()} RPM",
                center = Offset(center.x, center.y + dialR * 0.65f),
                textSizePx = dialR * 0.072f,
                color = warmAmber.copy(alpha = 0.85f),
                typeface = monoTypeface
            )

            // High-contrast classic red muscle needle with chrome hub
            drawAutomotiveNeedle(
                center = center,
                length = dialR * 0.78f,
                tailLength = dialR * 0.20f,
                baseHalfWidth = dialR * 0.032f,
                angleDeg = needleAngle,
                bodyColor = classicRed,
                glowColor = warmAmber,
                coreColor = Color(0xFFFFB3B8),
                hubRadius = dialR * 0.105f
            )

            drawDialGlassReflection(center = center, radius = dialR * 0.95f, alpha = 0.09f)
        }
    }
}
