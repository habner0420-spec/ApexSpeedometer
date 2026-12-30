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
import com.apexspeed.hud.ui.components.drawDialGlassReflection
import com.apexspeed.hud.ui.components.drawDialText
import com.apexspeed.hud.ui.components.drawGlowArc
import com.apexspeed.hud.ui.components.drawMetallicBezel
import com.apexspeed.hud.ui.components.pointOnCircle
import com.apexspeed.hud.ui.theme.ApexColors
import kotlin.math.roundToInt

/**
 * 3. Porsche 911 GT3 Classic
 * Iconic circular warm amber/gold tachometer with progressive RPM ring,
 * sharp high-contrast digital center readout, and gear indicator box.
 */
@Composable
fun PorscheGt3Gauge(
    state: TelemetryUiState,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val rajdhaniBold = ResourcesCompat.getFont(context, R.font.rajdhani_bold)
        ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    val monoTypeface = ResourcesCompat.getFont(context, R.font.share_tech_mono)
        ?: Typeface.MONOSPACE

    val gold = ApexColors.GoldGt3
    val warmAmber = ApexColors.ClassicAmber
    val redline = Color(0xFFE82727)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(ApexColors.OledBlack),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val center = Offset(w * 0.5f, h * 0.49f)
            val dialR = minOf(w, h) * 0.42f

            // Subtle warm halo behind the GT3 bezel
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(warmAmber.copy(alpha = 0.14f), Color.Transparent),
                    center = center,
                    radius = dialR * 1.45f
                ),
                radius = dialR * 1.45f,
                center = center
            )

            // Brushed dark gold/titanium bezel
            drawMetallicBezel(
                center = center,
                radius = dialR * 1.03f,
                ringWidth = dialR * 0.085f,
                highlightColor = Color(0xFFD9C5A0),
                midColor = Color(0xFF3E382E),
                darkColor = Color(0xFF0E0C0A),
                innerRimGlow = gold.copy(alpha = 0.5f)
            )

            // Deep satin charcoal dial face
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF1A1510), Color(0xFF080706), Color(0xFF020202)),
                    center = Offset(center.x, center.y - dialR * 0.1f),
                    radius = dialR
                ),
                radius = dialR * 0.97f,
                center = center
            )

            // RPM arc geometry (135° to 405° = 270° sweep)
            val startAngle = 135f
            val sweepTotal = 270f
            val rpmRatio = ((state.rpm - 0f) / state.maxRpm).coerceIn(0f, 1f)
            val rpmArcR = dialR * 0.87f
            val arcStroke = dialR * 0.072f

            // Base track
            drawArc(
                color = Color(0xFF231D15),
                startAngle = startAngle,
                sweepAngle = sweepTotal,
                useCenter = false,
                topLeft = Offset(center.x - rpmArcR, center.y - rpmArcR),
                size = Size(rpmArcR * 2, rpmArcR * 2),
                style = Stroke(width = arcStroke, cap = StrokeCap.Butt)
            )

            // Redline zone (last 20% = 6400..8000)
            drawArc(
                color = redline.copy(alpha = 0.35f),
                startAngle = startAngle + sweepTotal * 0.8f,
                sweepAngle = sweepTotal * 0.2f,
                useCenter = false,
                topLeft = Offset(center.x - rpmArcR, center.y - rpmArcR),
                size = Size(rpmArcR * 2, rpmArcR * 2),
                style = Stroke(width = arcStroke, cap = StrokeCap.Butt)
            )

            // Active progressive golden-amber RPM ring
            val activeSweep = sweepTotal * rpmRatio
            val activeColor = if (rpmRatio >= 0.82f) redline else gold
            drawGlowArc(
                color = activeColor,
                startAngle = startAngle,
                sweepAngle = activeSweep,
                topLeft = Offset(center.x - rpmArcR, center.y - rpmArcR),
                size = Size(rpmArcR * 2, rpmArcR * 2),
                strokeWidth = arcStroke,
                cap = StrokeCap.Butt,
                glowMultiplier = 0.9f
            )

            // Crisp Porsche-style radial ticks and 0..8 RPM numerals
            for (i in 0..40) {
                val frac = i / 40f
                val angle = startAngle + frac * sweepTotal
                val isMajor = i % 5 == 0
                val isRed = frac >= 0.8f
                val outer = pointOnCircle(center, dialR * 0.93f, angle)
                val inner = pointOnCircle(center, dialR * if (isMajor) 0.77f else 0.82f, angle)
                drawLine(
                    color = if (isRed) redline else if (isMajor) gold else Color(0xFF8C7A5B),
                    start = inner,
                    end = outer,
                    strokeWidth = if (isMajor) 4f else 2f,
                    cap = StrokeCap.Butt
                )
                if (isMajor) {
                    val labelPos = pointOnCircle(center, dialR * 0.67f, angle)
                    drawDialText(
                        text = (i / 5).toString(),
                        center = labelPos,
                        textSizePx = dialR * 0.135f,
                        color = if (isRed) redline else Color(0xFFF5E6C8),
                        typeface = rajdhaniBold
                    )
                }
            }

            // GT3 heritage micro-badge above speed
            drawDialText(
                text = "GT3 · 1/MIN × 1000",
                center = Offset(center.x, center.y - dialR * 0.34f),
                textSizePx = dialR * 0.068f,
                color = gold.copy(alpha = 0.78f),
                typeface = monoTypeface
            )

            // Giant high-contrast digital speed in center
            drawDialText(
                text = state.speedKmh.roundToInt().toString(),
                center = Offset(center.x, center.y + dialR * 0.01f),
                textSizePx = dialR * 0.54f,
                color = if (state.isOverSpeed) redline else Color(0xFFFFF8EC),
                typeface = rajdhaniBold,
                glowColor = if (state.isOverSpeed) redline else warmAmber
            )

            drawDialText(
                text = "km/h",
                center = Offset(center.x, center.y + dialR * 0.25f),
                textSizePx = dialR * 0.11f,
                color = gold.copy(alpha = 0.9f),
                typeface = monoTypeface
            )

            // Classic Porsche gear box in lower dial cavity
            val boxW = dialR * 0.30f
            val boxH = dialR * 0.24f
            val boxTopLeft = Offset(center.x - boxW / 2f, center.y + dialR * 0.41f)
            drawRoundRect(
                color = Color(0xFF14110D),
                topLeft = boxTopLeft,
                size = Size(boxW, boxH),
                cornerRadius = CornerRadius(dialR * 0.04f, dialR * 0.04f)
            )
            drawRoundRect(
                color = if (rpmRatio >= 0.85f) redline else gold.copy(alpha = 0.72f),
                topLeft = boxTopLeft,
                size = Size(boxW, boxH),
                cornerRadius = CornerRadius(dialR * 0.04f, dialR * 0.04f),
                style = Stroke(width = 2.5f)
            )
            drawDialText(
                text = if (state.speedKmh < 1f) "N" else state.gear.toString(),
                center = Offset(center.x, boxTopLeft.y + boxH * 0.5f),
                textSizePx = dialR * 0.17f,
                color = if (rpmRatio >= 0.85f) redline else Color.White,
                typeface = rajdhaniBold
            )

            // Subtle convex sapphire glass sheen
            drawDialGlassReflection(center = center, radius = dialR * 0.96f, alpha = 0.075f)
        }
    }
}
