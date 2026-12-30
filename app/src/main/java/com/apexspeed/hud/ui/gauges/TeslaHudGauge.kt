package com.apexspeed.hud.ui.gauges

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.apexspeed.hud.model.TelemetryUiState
import com.apexspeed.hud.ui.theme.ApexColors
import com.apexspeed.hud.ui.theme.RajdhaniFamily
import com.apexspeed.hud.ui.theme.ShareTechMonoFamily
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 5. Tesla HUD Minimal OLED
 * Pure black canvas, monumental crisp white numerals, ultra-thin horizontal
 * power/regen bar, and interactive speed limit road sign (tap to cycle).
 */
@Composable
fun TeslaHudGauge(
    state: TelemetryUiState,
    onCycleSpeedLimit: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(ApexColors.OledBlack),
        contentAlignment = Alignment.Center
    ) {
        val isLandscape = maxWidth > maxHeight
        val refSize = min(maxWidth, maxHeight)
        val speedSp = (if (isLandscape) refSize.value * 0.56f else refSize.value * 0.46f).coerceIn(104f, 260f).sp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Subtle power/regen minimal bar above speed
            Column(
                modifier = Modifier.fillMaxWidth(if (isLandscape) 0.58f else 0.80f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                ) {
                    val mid = size.width / 2f
                    drawRoundRect(
                        color = Color(0xFF1C2026),
                        cornerRadius = CornerRadius(3f, 3f),
                        size = size
                    )
                    val p = state.powerRatio.coerceIn(-1f, 1f)
                    if (p > 0.01f) {
                        val w = mid * p
                        drawRoundRect(
                            color = Color.White,
                            topLeft = Offset(mid, 0f),
                            size = Size(w, size.height),
                            cornerRadius = CornerRadius(3f, 3f)
                        )
                    } else if (p < -0.01f) {
                        val w = mid * abs(p)
                        drawRoundRect(
                            color = ApexColors.NeonGreen,
                            topLeft = Offset(mid - w, 0f),
                            size = Size(w, size.height),
                            cornerRadius = CornerRadius(3f, 3f)
                        )
                    }
                    // Center notch
                    drawLine(
                        color = Color.Black,
                        start = Offset(mid, 0f),
                        end = Offset(mid, size.height),
                        strokeWidth = 3f
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "REGEN",
                        style = TextStyle(
                            fontFamily = ShareTechMonoFamily,
                            fontSize = 10.sp,
                            letterSpacing = 2.sp,
                            color = if (state.powerRatio < -0.05f) ApexColors.NeonGreen else Color(0xFF3E4552)
                        )
                    )
                    Text(
                        text = "POWER",
                        style = TextStyle(
                            fontFamily = ShareTechMonoFamily,
                            fontSize = 10.sp,
                            letterSpacing = 2.sp,
                            color = if (state.powerRatio > 0.05f) Color.White.copy(alpha = 0.85f) else Color(0xFF3E4552)
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(if (isLandscape) 8.dp else 20.dp))

            // Monumental minimalist speed + interactive traffic limit sign
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = state.speedKmh.roundToInt().toString(),
                        style = TextStyle(
                            fontFamily = RajdhaniFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = speedSp,
                            color = if (state.isOverSpeed) ApexColors.RacingRedHot else Color.White,
                            fontFeatureSettings = "tnum",
                            letterSpacing = (-4).sp
                        )
                    )
                    Text(
                        text = "KM/H",
                        style = TextStyle(
                            fontFamily = ShareTechMonoFamily,
                            fontSize = 14.sp,
                            letterSpacing = 4.sp,
                            color = Color(0xFF7D8594)
                        )
                    )
                }

                Spacer(modifier = Modifier.size(if (isLandscape) 40.dp else 22.dp))

                // Interactive Road Speed Limit Sign (tap to cycle OFF/60/80/100/120)
                val isOff = state.speedLimit.kmh == 0
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clickable { onCycleSpeedLimit() }
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (isLandscape) 82.dp else 68.dp)
                            .clip(CircleShape)
                            .background(if (isOff) Color(0xFF14181F) else Color.White)
                            .border(
                                width = if (isOff) 2.dp else 7.dp,
                                color = if (isOff) Color(0xFF3C4452) else Color(0xFFD92626),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isOff) "OFF" else state.speedLimit.kmh.toString(),
                            style = TextStyle(
                                fontFamily = RajdhaniFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = if (isOff) 20.sp else 28.sp,
                                color = if (isOff) Color(0xFF8C96A8) else Color(0xFF111317),
                                fontFeatureSettings = "tnum"
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = "LIMITE",
                        style = TextStyle(
                            fontFamily = ShareTechMonoFamily,
                            fontSize = 9.sp,
                            letterSpacing = 1.5.sp,
                            color = Color(0xFF5A6270)
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Subtle PRND gear strip
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                val activeDrive = state.speedKmh >= 1f
                listOf("P", "R", "N", "D").forEach { mode ->
                    val isActive = (mode == "D" && activeDrive) || (mode == "P" && !activeDrive)
                    Text(
                        text = mode,
                        style = TextStyle(
                            fontFamily = RajdhaniFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = if (isActive) Color.White else Color(0xFF343B46)
                        )
                    )
                }
            }
        }
    }
}
