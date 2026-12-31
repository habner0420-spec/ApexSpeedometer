package com.apexspeed.hud.dashcam

import androidx.camera.view.PreviewView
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.apexspeed.hud.media.InstalledPlayerApp
import com.apexspeed.hud.media.MediaControlManager
import com.apexspeed.hud.media.MediaPlayerUiState
import com.apexspeed.hud.model.TelemetryUiState
import com.apexspeed.hud.ui.theme.ApexColors
import com.apexspeed.hud.ui.theme.OrbitronFamily
import com.apexspeed.hud.ui.theme.RajdhaniFamily
import com.apexspeed.hud.ui.theme.ShareTechMonoFamily
import kotlin.math.roundToInt

/**
 * Single persistent CameraX TextureView preview (ImplementationMode.COMPATIBLE).
 * Attached strictly via Preview.setSurfaceProvider(...) and detached ONLY if this
 * exact SurfaceProvider is still the active one, preventing black screens on layout switches.
 */
@Composable
fun LiveCameraPreview(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val previewView = remember(context) {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    DisposableEffect(previewView) {
        val provider = previewView.surfaceProvider
        DashcamController.setSurfaceProvider(provider)
        onDispose {
            // Safe reference-checked detach — never blanks out a newer PreviewView or stops recording
            DashcamController.clearSurfaceProvider(provider)
        }
    }

    Box(
        modifier = modifier.background(Color(0xFF06080C))
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { previewView },
            update = { view ->
                DashcamController.setSurfaceProvider(view.surfaceProvider)
            }
        )
    }
}

/**
 * Persistent camera container that keeps ONE LiveCameraPreview mounted across
 * PiP, Split Screen (50/50), and Fullscreen Camera (CAM) transitions by updating
 * only the container Modifier (size, offset, corner shape, zIndex) — zero flicker, zero black screen.
 */
@Composable
fun PersistentCameraHost(
    layoutMode: DashcamLayoutMode,
    floatingSize: FloatingWindowSize,
    containerWidth: Dp,
    containerHeight: Dp,
    isLandscape: Boolean,
    onCycleSize: () -> Unit,
    onSwapPip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val pipW by animateDpAsState(floatingSize.width, tween(180), label = "camPipW")
    val pipH by animateDpAsState(floatingSize.height, tween(180), label = "camPipH")

    val containerWPx = with(density) { containerWidth.toPx() }
    val containerHPx = with(density) { containerHeight.toPx() }
    val pipWPx = with(density) { pipW.toPx() }
    val pipHPx = with(density) { pipH.toPx() }
    val edgePadPx = with(density) { 14.dp.toPx() }
    val topSafePx = with(density) { 64.dp.toPx() }

    val maxPipX = (containerWPx - pipWPx - edgePadPx).coerceAtLeast(edgePadPx)
    val maxPipY = (containerHPx - pipHPx - edgePadPx).coerceAtLeast(topSafePx)

    var pipOffsetX by remember { mutableFloatStateOf(-1f) }
    var pipOffsetY by remember { mutableFloatStateOf(-1f) }

    val resolvedPipX = if (pipOffsetX < 0f) maxPipX else pipOffsetX.coerceIn(edgePadPx, maxPipX)
    val resolvedPipY = if (pipOffsetY < 0f) {
        (containerHPx * 0.16f).coerceIn(topSafePx, maxPipY)
    } else {
        pipOffsetY.coerceIn(edgePadPx, maxPipY)
    }

    val boxModifier = when (layoutMode) {
        DashcamLayoutMode.SPEEDOMETER_WITH_MINI_CAM -> {
            val shape = RoundedCornerShape(14.dp)
            modifier
                .zIndex(2f)
                .offset { IntOffset(resolvedPipX.roundToInt(), resolvedPipY.roundToInt()) }
                .size(width = pipW, height = pipH)
                .clip(shape)
                .border(1.dp, Color(0xFF283347), shape)
                .pointerInput(maxPipX, maxPipY) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val curX = if (pipOffsetX < 0f) maxPipX else pipOffsetX
                        val curY = if (pipOffsetY < 0f) (containerHPx * 0.16f).coerceIn(topSafePx, maxPipY) else pipOffsetY
                        pipOffsetX = (curX + dragAmount.x).coerceIn(edgePadPx, maxPipX)
                        pipOffsetY = (curY + dragAmount.y).coerceIn(edgePadPx, maxPipY)
                    }
                }
        }

        DashcamLayoutMode.SPLIT_SCREEN -> {
            if (isLandscape) {
                val halfW = containerWidth / 2f
                modifier
                    .zIndex(1f)
                    .offset(x = halfW, y = 0.dp)
                    .width(halfW)
                    .height(containerHeight)
                    .clip(RectangleShape)
            } else {
                val halfH = containerHeight / 2f
                modifier
                    .zIndex(1f)
                    .offset(x = 0.dp, y = halfH)
                    .width(containerWidth)
                    .height(halfH)
                    .clip(RectangleShape)
            }
        }

        DashcamLayoutMode.CAMERA_WITH_MINI_SPEEDO -> {
            modifier
                .zIndex(0f)
                .fillMaxSize()
                .clip(RectangleShape)
        }

        DashcamLayoutMode.SPEEDOMETER_ONLY -> {
            modifier.size(0.dp)
        }
    }

    Box(modifier = boxModifier) {
        // Single persistent TextureView PreviewView — never destroyed across camera layouts
        LiveCameraPreview(modifier = Modifier.fillMaxSize())

        if (layoutMode == DashcamLayoutMode.SPEEDOMETER_WITH_MINI_CAM) {
            PipWindowControls(
                floatingSize = floatingSize,
                onSwapPip = onSwapPip,
                onCycleSize = onCycleSize,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
            )
        }
    }
}

@Composable
private fun PipWindowControls(
    floatingSize: FloatingWindowSize,
    onSwapPip: () -> Unit,
    onCycleSize: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Quick Swap (Mode 2 <-> Mode 4)
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xD9080B12))
                .border(1.dp, Color(0xFF283347), RoundedCornerShape(8.dp))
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
                .height(24.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xD9080B12))
                .border(1.dp, Color(0xFF283347), RoundedCornerShape(8.dp))
                .clickable { onCycleSize() }
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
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
                    fontSize = 9.5.sp,
                    color = Color.White
                )
            )
        }
    }
}

/**
 * Draggable floating window bounded cleanly inside BoxWithConstraints using coerceIn.
 * Used for FloatingMiniSpeedometer in Mode 4 (Full Camera + Mini Speedo).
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
        val edgePadPx = with(density) { 14.dp.toPx() }
        val topSafePx = with(density) { 64.dp.toPx() }

        val maxOffsetX = (containerWPx - windowWPx - edgePadPx).coerceAtLeast(edgePadPx)
        val maxOffsetY = (containerHPx - windowHPx - edgePadPx).coerceAtLeast(topSafePx)

        var offsetX by remember { mutableFloatStateOf(-1f) }
        var offsetY by remember { mutableFloatStateOf(-1f) }

        val resolvedX = if (offsetX < 0f) {
            maxOffsetX
        } else {
            offsetX.coerceIn(edgePadPx, maxOffsetX)
        }
        val resolvedY = if (offsetY < 0f) {
            (containerHPx * 0.16f).coerceIn(topSafePx, maxOffsetY)
        } else {
            offsetY.coerceIn(edgePadPx, maxOffsetY)
        }

        Box(
            modifier = Modifier
                .offset { IntOffset(resolvedX.roundToInt(), resolvedY.roundToInt()) }
                .size(width = targetW, height = targetH)
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, Color(0xFF283347), RoundedCornerShape(14.dp))
                .pointerInput(maxOffsetX, maxOffsetY) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val curX = if (offsetX < 0f) maxOffsetX else offsetX
                        val curY = if (offsetY < 0f) (containerHPx * 0.16f).coerceIn(topSafePx, maxOffsetY) else offsetY
                        offsetX = (curX + dragAmount.x).coerceIn(edgePadPx, maxOffsetX)
                        offsetY = (curY + dragAmount.y).coerceIn(edgePadPx, maxOffsetY)
                    }
                }
        ) {
            content()

            PipWindowControls(
                floatingSize = floatingSize,
                onSwapPip = onSwapPip,
                onCycleSize = onCycleSize,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
            )
        }
    }
}

/**
 * Translucent dark-glass floating mini speedometer (#D9080B12) for Mode 4 (Full Camera + Mini Speedo).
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
            .background(Color(0xD9080B12))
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
 * OEM dark-glass cockpit settings modal covering Dashcam, Music Player (AURA / default app),
 * and Simulation / Test Mode.
 */
@Composable
fun DashcamSettingsSheet(
    dashcamState: DashcamUiState,
    telemetryState: TelemetryUiState,
    mediaState: MediaPlayerUiState,
    onDismiss: () -> Unit,
    onSelectResolution: (DashcamResolution) -> Unit,
    onToggleAudio: () -> Unit,
    onSelectSplitMode: (DashcamSplitMode) -> Unit,
    onToggleShowMediaPlayer: () -> Unit,
    onOpenNotificationListenerSettings: () -> Unit,
    onSelectDefaultMusicPlayer: (String?) -> Unit,
    onToggleSimulationMode: (Boolean) -> Unit
) {
    val context = LocalContext.current
    var showPlayerPicker by remember { mutableStateOf(false) }
    var installedPlayers by remember { mutableStateOf<List<InstalledPlayerApp>>(emptyList()) }

    LaunchedEffect(showPlayerPicker) {
        if (showPlayerPicker && installedPlayers.isEmpty()) {
            installedPlayers = MediaControlManager.listInstalledPlayerApps(context)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 640.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xF5090C12))
                .border(1.dp, Color(0xFF1C2333), RoundedCornerShape(16.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = ApexColors.IceBlue,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = "CONFIGURAÇÕES DO PAINEL",
                        style = TextStyle(
                            fontFamily = OrbitronFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            letterSpacing = 1.sp,
                            color = Color.White
                        )
                    )
                }
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF111622))
                        .border(1.dp, Color(0xFF1E2636), RoundedCornerShape(8.dp))
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Fechar",
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            HorizontalDivider(color = Color(0xFF1C2333), thickness = 1.dp)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // --- SECTION 1: MUSIC PLAYER & AURA ---
                SettingSectionHeader(
                    icon = Icons.Rounded.MusicNote,
                    title = "PLAYER DE MÚSICA & AURA"
                )

                OemSwitchRow(
                    title = "Exibir Player na Tela",
                    subtitle = "Card automotivo acima da barra TRIP/ODO",
                    checked = telemetryState.showMediaPlayer,
                    onCheckedChange = { onToggleShowMediaPlayer() }
                )

                // Notification listener permission row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF0F141E))
                        .border(1.dp, Color(0xFF1E2636), RoundedCornerShape(10.dp))
                        .clickable { onOpenNotificationListenerSettings() }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = if (mediaState.hasNotificationListenerPermission) ApexColors.NeonGreen else ApexColors.ClassicAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "Acesso a Notificações (Capa e Música)",
                                style = TextStyle(
                                    fontFamily = RajdhaniFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = Color.White
                                )
                            )
                            Text(
                                text = if (mediaState.hasNotificationListenerPermission) {
                                    "Ativo — lendo metadados e capas em tempo real"
                                } else {
                                    "Toque para liberar título, artista e capa"
                                },
                                style = TextStyle(
                                    fontFamily = ShareTechMonoFamily,
                                    fontSize = 9.sp,
                                    color = if (mediaState.hasNotificationListenerPermission) {
                                        ApexColors.NeonGreen
                                    } else {
                                        ApexColors.ClassicAmber
                                    }
                                )
                            )
                        }
                    }
                    Text(
                        text = if (mediaState.hasNotificationListenerPermission) "ATIVO" else "ABRIR",
                        style = TextStyle(
                            fontFamily = ShareTechMonoFamily,
                            fontSize = 10.sp,
                            color = if (mediaState.hasNotificationListenerPermission) ApexColors.NeonGreen else Color.White
                        )
                    )
                }

                // Default Player selector (AURA auto-detect or custom)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF0F141E))
                        .border(1.dp, Color(0xFF1E2636), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showPlayerPicker = !showPlayerPicker },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Player Padrão (sem mídia ativa)",
                                style = TextStyle(
                                    fontFamily = RajdhaniFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = Color.White
                                )
                            )
                            val currentDefaultDesc = if (telemetryState.defaultMusicPlayerPackage.isNullOrBlank()) {
                                "Automático (AURA)"
                            } else {
                                mediaState.defaultPlayerLabel ?: telemetryState.defaultMusicPlayerPackage
                            }
                            Text(
                                text = currentDefaultDesc,
                                style = TextStyle(
                                    fontFamily = ShareTechMonoFamily,
                                    fontSize = 9.5.sp,
                                    color = ApexColors.IceBlue
                                )
                            )
                        }
                        Text(
                            text = if (showPlayerPicker) "FECHAR" else "ESCOLHER",
                            style = TextStyle(
                                fontFamily = ShareTechMonoFamily,
                                fontSize = 10.sp,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        )
                    }

                    if (showPlayerPicker) {
                        HorizontalDivider(color = Color(0xFF1C2333), thickness = 1.dp)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 180.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            PlayerChoiceRow(
                                label = "Automático (Detectar AURA)",
                                sublabel = "Busca automaticamente o app AURA instalado",
                                selected = telemetryState.defaultMusicPlayerPackage.isNullOrBlank(),
                                onClick = {
                                    onSelectDefaultMusicPlayer(null)
                                    showPlayerPicker = false
                                }
                            )
                            installedPlayers.forEach { app ->
                                PlayerChoiceRow(
                                    label = app.label,
                                    sublabel = app.packageName,
                                    selected = telemetryState.defaultMusicPlayerPackage == app.packageName,
                                    onClick = {
                                        onSelectDefaultMusicPlayer(app.packageName)
                                        showPlayerPicker = false
                                    }
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = Color(0xFF1C2333), thickness = 1.dp)

                // --- SECTION 2: SIMULATION / TEST MODE ---
                SettingSectionHeader(
                    icon = Icons.Rounded.Science,
                    title = "MODO SIMULAÇÃO / TESTES"
                )

                val isSimMode = telemetryState.operatingMode == com.apexspeed.hud.model.OperatingMode.SIMULATOR
                OemSwitchRow(
                    title = "Modo Simulação / Testes",
                    subtitle = if (isSimMode) {
                        "Ativo — exibindo AUTO DEMO e ACELERAR na tela"
                    } else {
                        "Desativado — uso real no carro via GPS"
                    },
                    checked = isSimMode,
                    onCheckedChange = { onToggleSimulationMode(it) }
                )

                HorizontalDivider(color = Color(0xFF1C2333), thickness = 1.dp)

                // --- SECTION 3: DASHCAM ---
                SettingSectionHeader(
                    icon = Icons.Rounded.Videocam,
                    title = "DASHCAM & GRAVAÇÃO"
                )

                if (dashcamState.isRecording) {
                    Text(
                        text = "● Gravação ativa: alterações de resolução entram em vigor na próxima gravação.",
                        style = TextStyle(
                            fontFamily = ShareTechMonoFamily,
                            fontSize = 9.5.sp,
                            color = ApexColors.ClassicAmber
                        )
                    )
                }

                SettingSectionLabel("RESOLUÇÃO DE VÍDEO")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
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

                SettingSectionLabel("ÁUDIO DO MICROFONE")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF0F141E))
                        .border(1.dp, Color(0xFF1E2636), RoundedCornerShape(10.dp))
                        .clickable { onToggleAudio() }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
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
                            tint = if (dashcamState.audioEnabled) ApexColors.IceBlue else ApexColors.MutedText,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (dashcamState.audioEnabled) "Microfone Ligado" else "Microfone Desligado",
                            style = TextStyle(
                                fontFamily = RajdhaniFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.5.sp,
                                color = Color.White
                            )
                        )
                    }
                    Text(
                        text = if (dashcamState.audioEnabled) "ON" else "OFF",
                        style = TextStyle(
                            fontFamily = ShareTechMonoFamily,
                            fontSize = 11.sp,
                            color = if (dashcamState.audioEnabled) ApexColors.IceBlue else ApexColors.MutedText
                        )
                    )
                }

                SettingSectionLabel("DIVISÃO AUTOMÁTICA DE ARQUIVO")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                        .background(Color(0xFF0C1018))
                        .border(1.dp, Color(0xFF1A2230), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        tint = ApexColors.MutedText,
                        modifier = Modifier.size(15.dp)
                    )
                    Column {
                        Text(
                            text = "Movies/VelocimetroDashcam/REC_AAAA-MM-DD_HH-mm-ss.mp4",
                            style = TextStyle(
                                fontFamily = ShareTechMonoFamily,
                                fontSize = 8.8.sp,
                                color = Color.White.copy(alpha = 0.72f)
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
}

@Composable
private fun SettingSectionHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = ApexColors.MutedText,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = title,
            style = TextStyle(
                fontFamily = ShareTechMonoFamily,
                fontSize = 10.sp,
                letterSpacing = 1.6.sp,
                color = ApexColors.MutedText
            )
        )
    }
}

@Composable
private fun SettingSectionLabel(text: String) {
    Text(
        text = text,
        style = TextStyle(
            fontFamily = ShareTechMonoFamily,
            fontSize = 9.5.sp,
            letterSpacing = 1.4.sp,
            color = ApexColors.MutedText.copy(alpha = 0.85f)
        )
    )
}

@Composable
private fun OemSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF0F141E))
            .border(1.dp, Color(0xFF1E2636), RoundedCornerShape(10.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                text = title,
                style = TextStyle(
                    fontFamily = RajdhaniFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.5.sp,
                    color = Color.White
                )
            )
            Text(
                text = subtitle,
                style = TextStyle(
                    fontFamily = ShareTechMonoFamily,
                    fontSize = 9.sp,
                    color = ApexColors.MutedText
                )
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = ApexColors.IceBlue.copy(alpha = 0.7f),
                uncheckedThumbColor = ApexColors.MutedText,
                uncheckedTrackColor = Color(0xFF1A2232),
                uncheckedBorderColor = Color(0xFF2B364B)
            )
        )
    }
}

@Composable
private fun PlayerChoiceRow(
    label: String,
    sublabel: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) Color(0xFF162030) else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(
                    fontFamily = RajdhaniFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp,
                    color = if (selected) Color.White else Color.White.copy(alpha = 0.82f)
                )
            )
            Text(
                text = sublabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(
                    fontFamily = ShareTechMonoFamily,
                    fontSize = 8.5.sp,
                    color = ApexColors.MutedText
                )
            )
        }
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = ApexColors.IceBlue,
                modifier = Modifier.size(16.dp)
            )
        }
    }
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
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Color(0xFF131B29) else Color(0xFF0E131D))
            .border(
                width = 1.dp,
                color = Color(0xFF1E2636),
                shape = RoundedCornerShape(10.dp)
            )
            .clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(if (selected) accent else Color.Transparent)
        )
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = title,
                style = TextStyle(
                    fontFamily = RajdhaniFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.5.sp,
                    color = if (selected) Color.White else ApexColors.MutedText
                )
            )
            Text(
                text = subtitle,
                style = TextStyle(
                    fontFamily = ShareTechMonoFamily,
                    fontSize = 8.8.sp,
                    color = if (selected) accent.copy(alpha = 0.9f) else ApexColors.MutedText.copy(alpha = 0.7f)
                )
            )
        }
    }
}
