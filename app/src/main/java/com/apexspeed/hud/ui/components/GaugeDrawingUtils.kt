package com.apexspeed.hud.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

fun degToRad(deg: Float): Float = (deg * PI / 180.0).toFloat()

fun pointOnCircle(center: Offset, radius: Float, angleDeg: Float): Offset {
    val rad = degToRad(angleDeg)
    return Offset(
        x = center.x + cos(rad) * radius,
        y = center.y + sin(rad) * radius
    )
}

/**
 * Draws a multi-layered realistic brushed metallic / titanium circular bezel.
 */
fun DrawScope.drawMetallicBezel(
    center: Offset,
    radius: Float,
    ringWidth: Float,
    highlightColor: Color = Color(0xFFD8E0EC),
    midColor: Color = Color(0xFF3E4652),
    darkColor: Color = Color(0xFF10141B),
    innerRimGlow: Color? = null
) {
    // Outer soft drop shadow halo
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(darkColor.copy(alpha = 0.0f), Color(0xFF000000).copy(alpha = 0.85f)),
            center = center,
            radius = radius + ringWidth * 1.4f
        ),
        radius = radius + ringWidth * 1.2f,
        center = center
    )

    // Primary brushed steel gradient ring
    drawCircle(
        brush = Brush.sweepGradient(
            colorStops = arrayOf(
                0.00f to midColor,
                0.14f to highlightColor,
                0.28f to darkColor,
                0.45f to midColor,
                0.62f to highlightColor.copy(alpha = 0.85f),
                0.78f to darkColor,
                0.92f to midColor,
                1.00f to midColor
            ),
            center = center
        ),
        radius = radius,
        center = center,
        style = Stroke(width = ringWidth)
    )

    // Inner bevel chamfer
    drawCircle(
        brush = Brush.linearGradient(
            colors = listOf(darkColor, highlightColor.copy(alpha = 0.65f)),
            start = Offset(center.x - radius, center.y - radius),
            end = Offset(center.x + radius, center.y + radius)
        ),
        radius = radius - ringWidth * 0.45f,
        center = center,
        style = Stroke(width = ringWidth * 0.16f)
    )

    // Crisp outer rim line
    drawCircle(
        color = Color.White.copy(alpha = 0.22f),
        radius = radius + ringWidth * 0.48f,
        center = center,
        style = Stroke(width = 1.5f)
    )

    // Optional neon inner accent ring
    if (innerRimGlow != null) {
        drawCircle(
            color = innerRimGlow.copy(alpha = 0.28f),
            radius = radius - ringWidth * 0.62f,
            center = center,
            style = Stroke(width = ringWidth * 0.35f)
        )
        drawCircle(
            color = innerRimGlow.copy(alpha = 0.8f),
            radius = radius - ringWidth * 0.62f,
            center = center,
            style = Stroke(width = 2f)
        )
    }
}

/**
 * Draws a subtle diagonal curved automotive glass reflection across a dial.
 */
fun DrawScope.drawDialGlassReflection(center: Offset, radius: Float, alpha: Float = 0.08f) {
    val clipPath = Path().apply {
        addOval(
            androidx.compose.ui.geometry.Rect(
                center.x - radius,
                center.y - radius,
                center.x + radius,
                center.y + radius
            )
        )
    }
    drawContext.canvas.save()
    drawContext.canvas.clipPath(clipPath)
    val sheenPath = Path().apply {
        moveTo(center.x - radius * 1.1f, center.y - radius * 0.9f)
        lineTo(center.x + radius * 1.1f, center.y - radius * 0.9f)
        lineTo(center.x + radius * 0.25f, center.y + radius * 0.15f)
        quadraticTo(center.x - radius * 0.35f, center.y - radius * 0.05f, center.x - radius * 1.1f, center.y + radius * 0.25f)
        close()
    }
    drawPath(
        path = sheenPath,
        brush = Brush.verticalGradient(
            colors = listOf(Color.White.copy(alpha = alpha * 1.8f), Color.White.copy(alpha = 0f)),
            startY = center.y - radius,
            endY = center.y + radius * 0.2f
        )
    )
    drawContext.canvas.restore()
}

/**
 * Draws a multi-pass glowing arc without washed-out clipping.
 */
fun DrawScope.drawGlowArc(
    color: Color,
    startAngle: Float,
    sweepAngle: Float,
    topLeft: Offset,
    size: Size,
    strokeWidth: Float,
    cap: StrokeCap = StrokeCap.Round,
    glowMultiplier: Float = 1f
) {
    if (sweepAngle <= 0.2f) return
    drawArc(
        color = color.copy(alpha = (0.14f * glowMultiplier).coerceAtMost(0.4f)),
        startAngle = startAngle,
        sweepAngle = sweepAngle,
        useCenter = false,
        topLeft = topLeft,
        size = size,
        style = Stroke(width = strokeWidth * 2.8f, cap = cap)
    )
    drawArc(
        color = color.copy(alpha = (0.34f * glowMultiplier).coerceAtMost(0.65f)),
        startAngle = startAngle,
        sweepAngle = sweepAngle,
        useCenter = false,
        topLeft = topLeft,
        size = size,
        style = Stroke(width = strokeWidth * 1.6f, cap = cap)
    )
    drawArc(
        color = color,
        startAngle = startAngle,
        sweepAngle = sweepAngle,
        useCenter = false,
        topLeft = topLeft,
        size = size,
        style = Stroke(width = strokeWidth, cap = cap)
    )
}

/**
 * Draws a precision tapered automotive needle with glowing core and metallic hub cap.
 */
fun DrawScope.drawAutomotiveNeedle(
    center: Offset,
    length: Float,
    tailLength: Float,
    baseHalfWidth: Float,
    angleDeg: Float,
    bodyColor: Color,
    glowColor: Color,
    coreColor: Color = Color.White,
    hubRadius: Float = length * 0.11f
) {
    rotate(degrees = angleDeg + 90f, pivot = center) {
        val needlePath = Path().apply {
            moveTo(center.x - baseHalfWidth, center.y + tailLength)
            lineTo(center.x - baseHalfWidth * 0.28f, center.y - length)
            lineTo(center.x + baseHalfWidth * 0.28f, center.y - length)
            lineTo(center.x + baseHalfWidth, center.y + tailLength)
            close()
        }
        // Soft shadow offset slightly
        drawPath(
            path = needlePath,
            color = Color.Black.copy(alpha = 0.55f),
            style = Stroke(width = baseHalfWidth * 1.8f, cap = StrokeCap.Round)
        )
        // Neon glow halo
        drawLine(
            color = glowColor.copy(alpha = 0.35f),
            start = Offset(center.x, center.y + tailLength * 0.6f),
            end = Offset(center.x, center.y - length * 0.98f),
            strokeWidth = baseHalfWidth * 3.2f,
            cap = StrokeCap.Round
        )
        // Body
        drawPath(
            path = needlePath,
            color = bodyColor
        )
        // Bright illuminated center ridge
        drawLine(
            color = coreColor,
            start = Offset(center.x, center.y + tailLength * 0.2f),
            end = Offset(center.x, center.y - length * 0.96f),
            strokeWidth = (baseHalfWidth * 0.45f).coerceAtLeast(1.8f),
            cap = StrokeCap.Round
        )
    }

    // Center hub cap with metallic ring
    drawCircle(
        color = Color.Black.copy(alpha = 0.7f),
        radius = hubRadius * 1.25f,
        center = center
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF3E4652), Color(0xFF0A0D12)),
            center = Offset(center.x - hubRadius * 0.25f, center.y - hubRadius * 0.25f),
            radius = hubRadius * 1.3f
        ),
        radius = hubRadius,
        center = center
    )
    drawCircle(
        brush = Brush.linearGradient(
            colors = listOf(Color.White.copy(alpha = 0.55f), Color.Transparent),
            start = Offset(center.x - hubRadius, center.y - hubRadius),
            end = Offset(center.x + hubRadius, center.y + hubRadius)
        ),
        radius = hubRadius * 0.92f,
        center = center,
        style = Stroke(width = hubRadius * 0.16f)
    )
    drawCircle(
        color = glowColor.copy(alpha = 0.9f),
        radius = hubRadius * 0.36f,
        center = center
    )
}

/**
 * Draws crisp canvas text using native Paint for zero-overhead gauge dial numbers.
 */
fun DrawScope.drawDialText(
    text: String,
    center: Offset,
    textSizePx: Float,
    color: Color,
    typeface: Typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD),
    glowColor: Color? = null,
    align: Paint.Align = Paint.Align.CENTER
) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.textSize = textSizePx
        this.color = color.toArgb()
        this.typeface = typeface
        this.textAlign = align
        this.fontFeatureSettings = "tnum"
        if (glowColor != null) {
            setShadowLayer(textSizePx * 0.35f, 0f, 0f, glowColor.copy(alpha = 0.65f).toArgb())
        }
    }
    val fm = paint.fontMetrics
    val baselineY = center.y - (fm.ascent + fm.descent) / 2f
    drawContext.canvas.nativeCanvas.drawText(text, center.x, baselineY, paint)
}
