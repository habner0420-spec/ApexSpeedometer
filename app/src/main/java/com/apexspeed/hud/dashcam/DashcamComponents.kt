package com.apexspeed.hud.dashcam

import androidx.camera.view.PreviewView
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.apexspeed.hud.model.TelemetryUiState
import com.apexspeed.hud.ui.theme.ApexColors
import com.apexspeed.hud.ui.theme.OrbitronFamily
import com.apexspeed.hud.ui.theme.RajdhaniFamily
import com.apexspeed.hud.ui.theme.ShareTechMonoFamily
import kotlin.math.roundToInt

/**
 * Live CameraX preview attached solely via Preview.setSurfaceProvider(...).
 * Disposing this composable detaches the surface (null) WITHOUT unbinding VideoCapture,
 * so background recording continues completely uninterrupted.
 */
@Composable
fun LiveCameraPreview(
    modifier: Modifier = Modifier,
    isRecording: Boolean = false,
    elapsedText: String = ""
) {
    Box(
        modifier = modifier.background(Color(0xFF06080C))
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PreviewView(ctx).apply {
                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                    DashcamController.setSurfaceProvider(surfaceProvider)
                }
            },
            update = { view ->
                DashcamController.setSurfaceProvider(view.surfaceProvider)
            }
        )

        DisposableEffect(Unit) {
            onDispose {
                // Only detach surface — never call unbindAll()!
                DashcamController.setSurfaceProvider(null)
            }
        }

        if (isRecording) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xBB08080C))
                    .border(1.dp, ApexColors.RacingRed.copy(alpha = 0.7f), RoundedCornerShape(50))
                    .padding(horizontal = 7.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(ApexColors.RacingRedHot)
                )
                Text(
                    text = elapsedText,
                    style = TextStyle(
                        fontFamily = ShareTechMonoFamily,
                        fontSize = 9.5.sp,
                        color = Color.White,
                        fontFeatureSettings = "tnum"
                    )
                )
            }
        }
    }
}

/**
 * Draggable floating window bounded cleanly inside BoxWithConstraints using coerceIn.
 * Includes discreet top-right P/M/G resize toggle (⤢) and quick PiP swap button (⇅).
 */
@Composable
fun DraggableFloatingWindow(
    floatingSize: FloatingWindowSize,
    onCycleSize: () -> Unit,
    onSwapPip: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    BoxWithConstraints(
        modifier = modifier.fillMaxSize()
    ) {
        val density = LocalDensity.current
        val targetW by animateDpAsState(floatingSize.width, tween(180), label = "pipW")
        val targetH by animateDpAsState(floatingSize.height, tween(180), label = "pipH")

        val containerWPx = with(density) { maxWidth.toPx() }
        val containerHPx = with(density) { maxHeight.toPx() }
        val windowWPx = with(density) { targetW.toPx() }
        val windowHPx = with(density) { targetH.toPx() }
        val edgePadPx = with(density) { 12.dp.toPx() }

        val maxOffsetX = (containerWPx - windowWPx - edgePadPx).coerceAtLeast(edgePadPx)
        val maxOffsetY = (containerHPx - windowHPx - edgePadPx).coerceAtLeast(edgePadPx)

        // Default neatly in lower-right corner above telemetry strip
        var offsetX by remember { mutableFloatStateOf(-1f) }
        var offsetY by remember { mutableFloatStateOf(-1f) }

        val resolvedX = if (offsetX < 0f) {
            maxOffsetX
        } else {
            offsetX.coerceIn(edgePadPx, maxOffsetX)
        }
        val resolvedY = if (offsetY < 0f) {
            (containerHPx * 0.16f).coerceIn(edgePadPx, maxOffsetY)
        } else {
            offsetY.coerceIn(edgePadPx, maxOffsetY)
        }

        Box(
            modifier = Modifier
                .offset { IntOffset(resolvedX.roundToInt(), resolvedY.roundToInt()) }
                .size(width = targetW, height = targetH)
                .clip(RoundedCornerShape(14.dp))
                .border(1.5.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
                .pointerInput(maxOffsetX, maxOffsetY) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val curX = if (offsetX < 0f) maxOffsetX else offsetX
                        val curY = if (offsetY < 0f) (containerHPx * 0.16f).coerceIn(edgePadPx, maxOffsetY) else offsetY
                        offsetX = (curX + dragAmount.x).coerceIn(edgePadPx, maxOffsetX)
                        offsetY = (curY + dragAmount.y).coerceIn(edgePadPx, maxOffsetY)
                    }
                }
        ) {
            content()

            // Top-right discreet control buttons: Swap (⇅) + Resize P/M/G (⤢)
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Quick Swap (Mode 2 <-> Mode 4)
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(Color(0xBB05070B))
                        .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                        .clickable { onSwapPip() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapVert,
                        contentDescription = "Inverter Tela",
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }

                // P / M / G Resize Toggle
                Row(
                    modifier = Modifier
                        .height(22.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xBB05070B))
                        .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(50))
                        .clickable { onCycleSize() }
                        .padding(horizontal = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = "Redimensionar",
                        tint = ApexColors.IceBlue,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = floatingSize.shortLabel,
                        style = TextStyle(
                            fontFamily = ShareTechMonoFamily,
                            fontSize = 9.sp,
                            color = Color.White
                        )
                    )
                }
            }
        }
    }
}

/**
 * Translucent dark-glass floating mini speedometer (#CC05070B) for Mode 4 (Full Camera + Mini Speedo).
 */
@Composable
fun FloatingMiniSpeedometer(
    state: TelemetryUiState,
    floatingSize: FloatingWindowSize,
    onPrevGauge: () -> Unit,
    onNextGauge: () -> Unit,
    modifier: Modifier = Modifier
) {
    val speedSp = when (floatingSize) {
        FloatingWindowSize.SMALL -> 28.sp
        FloatingWindowSize.MEDIUM -> 44.sp
        FloatingWindowSize.LARGE -> 62.sp
    }
    val showGaugeName = floatingSize != FloatingWindowSize.SMALL

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xCC05070B))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = state.speedKmh.roundToInt().toString(),
                style = TextStyle(
                    fontFamily = OrbitronFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = speedSp,
                    color = if (state.isOverSpeed) ApexColors.RacingRedHot else Color.White,
                    fontFeatureSettings = "tnum"
                )
            )
            Spacer(modifier = Modifier.width(5.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "M${state.gear}",
                    style = TextStyle(
                        fontFamily = RajdhaniFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (floatingSize == FloatingWindowSize.SMALL) 11.sp else 14.sp,
                        color = ApexColors.IceBlue,
                        fontFeatureSettings = "tnum"
                    )
                )
                Text(
                    text = "KM/H",
                    style = TextStyle(
                        fontFamily = ShareTechMonoFamily,
                        fontSize = 8.sp,
                        color = ApexColors.MutedText
                    )
                )
            }
        }

        if (showGaugeName) {
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ChevronLeft,
                    contentDescription = "Painel anterior",
                    tint = ApexColors.IceBlue,
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .clickable { onPrevGauge() }
                )
                Text(
                    text = state.selectedGauge.shortName.uppercase(),
                    style = TextStyle(
                        fontFamily = ShareTechMonoFamily,
                        fontSize = 9.sp,
                        letterSpacing = 0.8.sp,
                        color = Color.White.copy(alpha = 0.82f)
                    )
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "Próximo painel",
                    tint = ApexColors.IceBlue,
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .clickable { onNextGauge() }
                )
            }
        }
    }
}

/**
 * Dark OLED Dashcam settings modal dialog.
 */
@Composable
fun DashcamSettingsSheet(
    dashcamState: DashcamUiState,
    onDismiss: () -> Unit,
    onSelectResolution: (DashcamResolution) -> Unit,
    onToggleAudio: () -> Unit,
    onSelectSplitMode: (DashcamSplitMode) -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xF2080C14))
                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(22.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Videocam,
                        contentDescription = null,
                        tint = ApexColors.RacingRedHot,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "CONFIGURAÇÕES DA DASHCAM",
                        style = TextStyle(
                            fontFamily = OrbitronFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            letterSpacing = 1.sp,
                            color = Color.White
                        )
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Fechar",
                    tint = ApexColors.MutedText,
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .clickable { onDismiss() }
                )
            }

            if (dashcamState.isRecording) {
                Text(
                    text = "● Gravação ativa: alterações de resolução entram em vigor na próxima gravação.",
                    style = TextStyle(
                        fontFamily = ShareTechMonoFamily,
                        fontSize = 10.sp,
                        color = ApexColors.ClassicAmber
                    )
                )
            }

            // Resolution Selector
            SettingSectionLabel("RESOLUÇÃO DE VÍDEO")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DashcamResolution.entries.forEach { res ->
                    val selected = dashcamState.resolution == res
                    val subtitle = if (res == DashcamResolution.HD_720P) "Mais leve / menos calor" else "Alta definição"
                    SelectableOptionCard(
                        title = res.label,
                        subtitle = subtitle,
                        selected = selected,
                        accent = ApexColors.IceBlue,
                        onClick = { onSelectResolution(res) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Audio Toggle
            SettingSectionLabel("ÁUDIO DO MICROFONE")
            val audioBg by animateColorAsState(
                targetValue = if (dashcamState.audioEnabled) ApexColors.NeonGreen.copy(alpha = 0.16f) else Color(0xFF131822),
                label = "audioBg"
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(audioBg)
                    .border(
                        1.dp,
                        if (dashcamState.audioEnabled) ApexColors.NeonGreen else Color.White.copy(alpha = 0.12f),
                        RoundedCornerShape(12.dp)
                    )
                    .clickable { onToggleAudio() }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (dashcamState.audioEnabled) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                        contentDescription = null,
                        tint = if (dashcamState.audioEnabled) ApexColors.NeonGreen else ApexColors.MutedText,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (dashcamState.audioEnabled) "Microfone Ligado" else "Microfone Desligado",
                        style = TextStyle(
                            fontFamily = RajdhaniFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = Color.White
                        )
                    )
                }
                Text(
                    text = if (dashcamState.audioEnabled) "ON" else "OFF",
                    style = TextStyle(
                        fontFamily = ShareTechMonoFamily,
                        fontSize = 12.sp,
                        color = if (dashcamState.audioEnabled) ApexColors.NeonGreen else ApexColors.MutedText
                    )
                )
            }

            // Auto-Split Selector
            SettingSectionLabel("DIVISÃO AUTOMÁTICA DE ARQUIVO")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DashcamSplitMode.entries.forEach { split ->
                    val selected = dashcamState.splitMode == split
                    val subtitle = if (split == DashcamSplitMode.FIVE_MINUTES) "Protege contra perda" else "1 único arquivo"
                    SelectableOptionCard(
                        title = split.label,
                        subtitle = subtitle,
                        selected = selected,
                        accent = ApexColors.ClassicAmber,
                        onClick = { onSelectSplitMode(split) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Storage path footer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF0E131D))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.FolderOpen,
                    contentDescription = null,
                    tint = ApexColors.MutedText,
                    modifier = Modifier.size(16.dp)
                )
                Column {
                    Text(
                        text = "Movies/VelocimetroDashcam/REC_AAAA-MM-DD_HH-mm-ss.mp4",
                        style = TextStyle(
                            fontFamily = ShareTechMonoFamily,
                            fontSize = 9.sp,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                    )
                    if (dashcamState.lastSavedFileName != null) {
                        Text(
                            text = "Último salvo: ${dashcamState.lastSavedFileName}",
                            style = TextStyle(
                                fontFamily = ShareTechMonoFamily,
                                fontSize = 8.5.sp,
                                color = ApexColors.NeonGreen
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingSectionLabel(text: String) {
    Text(
        text = text,
        style = TextStyle(
            fontFamily = ShareTechMonoFamily,
            fontSize = 10.sp,
            letterSpacing = 1.6.sp,
            color = ApexColors.MutedText
        )
    )
}

@Composable
private fun SelectableOptionCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) accent.copy(alpha = 0.16f) else Color(0xFF121721))
            .border(
                width = 1.2.dp,
                color = if (selected) accent else Color.White.copy(alpha = 0.12f),
                shape = RoundedCornerShape(12.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Text(
            text = title,
            style = TextStyle(
                fontFamily = RajdhaniFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = if (selected) Color.White else ApexColors.MutedText
            )
        )
        Text(
            text = subtitle,
            style = TextStyle(
                fontFamily = ShareTechMonoFamily,
                fontSize = 9.sp,
                color = if (selected) accent else ApexColors.MutedText.copy(alpha = 0.7f)
            )
        )
    }
}
