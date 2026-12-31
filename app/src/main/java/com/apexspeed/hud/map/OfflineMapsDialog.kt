package com.apexspeed.hud.map

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.apexspeed.hud.model.TelemetryUiState
import com.apexspeed.hud.ui.theme.ApexColors
import com.apexspeed.hud.ui.theme.OrbitronFamily
import com.apexspeed.hud.ui.theme.RajdhaniFamily
import com.apexspeed.hud.ui.theme.ShareTechMonoFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ModalBg = Color(0xF5090C12)
private val ModalCardBg = Color(0xFF0F141E)
private val ModalBorder = Color(0xFF1C2333)

/**
 * Dark OLED modal for downloading offline map regions + POIs and managing saved regions + Force Offline Mode.
 */
@Composable
fun OfflineMapsDialog(
    mapState: MapUiState,
    telemetryState: TelemetryUiState,
    onDismiss: () -> Unit,
    onStartDownload: (regionName: String, bounds: RegionBoundingBox, includeZoom16: Boolean) -> Unit,
    onCancelDownload: () -> Unit,
    onFocusRegion: (OfflineRegionRecord) -> Unit,
    onRefreshRegionPois: (OfflineRegionRecord) -> Unit,
    onDeleteRegion: (String) -> Unit,
    onToggleForceOffline: (Boolean) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Baixar Nova Região, 1 = Regiões Salvas
    var areaMode by remember { mutableStateOf(RegionAreaSelectionMode.RADIUS_10KM) }
    var regionName by remember { mutableStateOf("") }
    var includeZoom16 by remember { mutableStateOf(false) }

    val centerLat = telemetryState.latitude ?: mapState.currentCenterLat
    val centerLon = telemetryState.longitude ?: mapState.currentCenterLon

    val targetBounds = remember(areaMode, centerLat, centerLon, mapState.currentVisibleBounds) {
        when (areaMode) {
            RegionAreaSelectionMode.VISIBLE_AREA -> {
                mapState.currentVisibleBounds ?: MapTileSources.boundingBoxFromRadius(centerLat, centerLon, 10.0)
            }
            RegionAreaSelectionMode.RADIUS_10KM -> MapTileSources.boundingBoxFromRadius(centerLat, centerLon, 10.0)
            RegionAreaSelectionMode.RADIUS_20KM -> MapTileSources.boundingBoxFromRadius(centerLat, centerLon, 20.0)
            RegionAreaSelectionMode.RADIUS_35KM -> MapTileSources.boundingBoxFromRadius(centerLat, centerLon, 35.0)
        }
    }

    val minZoom = MapTileSources.DEFAULT_MIN_ZOOM
    val maxZoom = if (includeZoom16) MapTileSources.DETAIL_MAX_ZOOM else MapTileSources.DEFAULT_MAX_ZOOM
    val estimatedTiles = remember(targetBounds, minZoom, maxZoom) {
        MapTileSources.estimateTileCount(targetBounds, minZoom, maxZoom)
    }
    val estimatedMb = remember(estimatedTiles, mapState.tileStyle) {
        MapTileSources.estimateSizeMb(estimatedTiles, mapState.tileStyle)
    }
    val exceedsLimit = estimatedTiles > MapTileSources.MAX_OFFLINE_TILES
    val progress = mapState.downloadProgress

    Dialog(
        onDismissRequest = {
            if (!progress.isDownloading) onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.93f)
                .heightIn(max = 650.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(ModalBg)
                .border(1.dp, ModalBorder, RoundedCornerShape(16.dp))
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
                        imageVector = Icons.Rounded.CloudDownload,
                        contentDescription = null,
                        tint = ApexColors.IceBlue,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = "MAPAS OFFLINE",
                        style = TextStyle(
                            fontFamily = OrbitronFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp,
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
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Two Tabs: Baixar Nova Região | Regiões Salvas
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ModalCardBg)
                    .border(1.dp, ModalBorder, RoundedCornerShape(10.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                OfflineTabButton(
                    title = "Baixar Nova Região",
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    modifier = Modifier.weight(1f)
                )
                OfflineTabButton(
                    title = "Regiões Salvas (${mapState.savedRegions.size})",
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider(color = ModalBorder, thickness = 1.dp)

            if (selectedTab == 0) {
                // --- TAB 1: DOWNLOAD NEW REGION ---
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Region name input
                    Text(
                        text = "NOME DA REGIÃO",
                        style = TextStyle(
                            fontFamily = ShareTechMonoFamily,
                            fontSize = 9.5.sp,
                            letterSpacing = 1.4.sp,
                            color = ApexColors.MutedText
                        )
                    )
                    OutlinedTextField(
                        value = regionName,
                        onValueChange = { if (it.length <= 32) regionName = it },
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = "Ex: Minha Cidade, Estrada, Litoral",
                                style = TextStyle(
                                    fontFamily = RajdhaniFamily,
                                    fontSize = 14.sp,
                                    color = ApexColors.MutedText.copy(alpha = 0.65f)
                                )
                            )
                        },
                        textStyle = TextStyle(
                            fontFamily = RajdhaniFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = Color.White
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ApexColors.IceBlue,
                            unfocusedBorderColor = Color(0xFF232D42),
                            focusedContainerColor = ModalCardBg,
                            unfocusedContainerColor = ModalCardBg,
                            cursorColor = ApexColors.IceBlue
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Area selection (Visible Area or Radius 10 / 20 / 35 km)
                    Text(
                        text = "SELEÇÃO DE ÁREA (CENTRO DO GPS / MAPA)",
                        style = TextStyle(
                            fontFamily = ShareTechMonoFamily,
                            fontSize = 9.5.sp,
                            letterSpacing = 1.3.sp,
                            color = ApexColors.MutedText
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RegionAreaSelectionMode.entries.forEach { option ->
                            val selected = areaMode == option
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) Color(0xFF141E2F) else ModalCardBg)
                                    .border(
                                        1.dp,
                                        if (selected) ApexColors.IceBlue.copy(alpha = 0.7f) else ModalBorder,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable(enabled = !progress.isDownloading) { areaMode = option }
                                    .padding(vertical = 9.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = option.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TextStyle(
                                        fontFamily = RajdhaniFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp,
                                        color = if (selected) Color.White else ApexColors.MutedText
                                    )
                                )
                            }
                        }
                    }

                    // Optional Zoom 16 checkbox
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ModalCardBg)
                            .border(1.dp, ModalBorder, RoundedCornerShape(10.dp))
                            .clickable(enabled = !progress.isDownloading) { includeZoom16 = !includeZoom16 }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = includeZoom16,
                            onCheckedChange = { if (!progress.isDownloading) includeZoom16 = it },
                            colors = CheckboxDefaults.colors(
                                checkedColor = ApexColors.IceBlue,
                                uncheckedColor = ApexColors.MutedText,
                                checkmarkColor = Color.Black
                            )
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Detalhe máximo de rua — Zoom 16",
                                style = TextStyle(
                                    fontFamily = RajdhaniFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = Color.White
                                )
                            )
                            Text(
                                text = "Padrão: Zoom 11 a 15 • Zoom 16 aumenta o tamanho do pacote",
                                style = TextStyle(
                                    fontFamily = ShareTechMonoFamily,
                                    fontSize = 8.8.sp,
                                    color = ApexColors.MutedText
                                )
                            )
                        }
                    }

                    // Live Estimation Preview Card
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF0C111A))
                            .border(
                                1.dp,
                                if (exceedsLimit) ApexColors.RacingRedHot.copy(alpha = 0.7f) else ModalBorder,
                                RoundedCornerShape(10.dp)
                            )
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            EstimationCell("ESTILO", mapState.tileStyle.label.uppercase(), ApexColors.IceBlue)
                            EstimationCell("ZOOM", "$minZoom – $maxZoom", Color.White)
                            EstimationCell(
                                "TILES",
                                "$estimatedTiles / ${MapTileSources.MAX_OFFLINE_TILES}",
                                if (exceedsLimit) ApexColors.RacingRedHot else Color.White
                            )
                            EstimationCell(
                                "TAMANHO",
                                String.format(Locale.US, "~%.1f MB", estimatedMb),
                                ApexColors.ClassicAmber
                            )
                        }

                        if (exceedsLimit) {
                            Text(
                                text = "Máximo permitido: ${MapTileSources.MAX_OFFLINE_TILES} tiles. Diminua o raio ou desmarque Zoom 16.",
                                style = TextStyle(
                                    fontFamily = ShareTechMonoFamily,
                                    fontSize = 9.sp,
                                    color = ApexColors.RacingRedHot
                                )
                            )
                        }
                    }

                    // Active download progress or status banner
                    if (progress.isDownloading) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(ModalCardBg)
                                .border(1.dp, ApexColors.IceBlue.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = progress.statusMessage ?: "Baixando mapa...",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                    style = TextStyle(
                                        fontFamily = RajdhaniFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = Color.White
                                    )
                                )
                                Text(
                                    text = "${progress.progressPercent}%",
                                    style = TextStyle(
                                        fontFamily = OrbitronFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = ApexColors.IceBlue,
                                        fontFeatureSettings = "tnum"
                                    )
                                )
                            }

                            LinearProgressIndicator(
                                progress = { progress.progressFraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = ApexColors.IceBlue,
                                trackColor = Color(0xFF1A2232)
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${progress.completedTiles} / ${progress.totalTiles} tiles",
                                    style = TextStyle(
                                        fontFamily = ShareTechMonoFamily,
                                        fontSize = 9.5.sp,
                                        color = ApexColors.MutedText,
                                        fontFeatureSettings = "tnum"
                                    )
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFF2B1218))
                                        .border(1.dp, ApexColors.RacingRedHot.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                                        .clickable { onCancelDownload() }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = "CANCELAR",
                                        style = TextStyle(
                                            fontFamily = ShareTechMonoFamily,
                                            fontSize = 10.sp,
                                            color = Color.White
                                        )
                                    )
                                }
                            }
                        }
                    } else {
                        if (!progress.statusMessage.isNullOrBlank()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (progress.isError) Color(0xFF261015)
                                        else if (progress.isCompleted) Color(0xFF0E2119)
                                        else ModalCardBg
                                    )
                                    .border(
                                        1.dp,
                                        if (progress.isError) ApexColors.RacingRedHot.copy(alpha = 0.6f)
                                        else if (progress.isCompleted) ApexColors.NeonGreen.copy(alpha = 0.6f)
                                        else ModalBorder,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (progress.isError) Icons.Rounded.ErrorOutline else Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = if (progress.isError) ApexColors.RacingRedHot else ApexColors.NeonGreen,
                                    modifier = Modifier.size(17.dp)
                                )
                                Text(
                                    text = progress.statusMessage,
                                    style = TextStyle(
                                        fontFamily = ShareTechMonoFamily,
                                        fontSize = 9.5.sp,
                                        color = Color.White
                                    )
                                )
                            }
                        }

                        // Primary Download Action Button
                        val canDownload = !exceedsLimit && estimatedTiles > 0
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (canDownload) Color(0xFF152538) else Color(0xFF11151E))
                                .border(
                                    1.dp,
                                    if (canDownload) ApexColors.IceBlue.copy(alpha = 0.7f) else ModalBorder,
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable(enabled = canDownload) {
                                    val fallbackName = when (areaMode) {
                                        RegionAreaSelectionMode.VISIBLE_AREA -> "Área Visível"
                                        else -> "Região ${areaMode.label}"
                                    }
                                    onStartDownload(
                                        regionName.trim().ifBlank { fallbackName },
                                        targetBounds,
                                        includeZoom16
                                    )
                                }
                                .padding(vertical = 13.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudDownload,
                                    contentDescription = null,
                                    tint = if (canDownload) ApexColors.IceBlue else ApexColors.MutedText,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "BAIXAR REGIÃO OFFLINE",
                                    style = TextStyle(
                                        fontFamily = OrbitronFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        letterSpacing = 1.sp,
                                        color = if (canDownload) Color.White else ApexColors.MutedText
                                    )
                                )
                            }
                        }
                    }
                }
            } else {
                // --- TAB 2: SAVED REGIONS & FORCE OFFLINE MODE ---
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Force Offline Mode Switch
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ModalCardBg)
                            .border(
                                1.dp,
                                if (mapState.forceOfflineMode) ApexColors.ClassicAmber.copy(alpha = 0.6f) else ModalBorder,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { onToggleForceOffline(!mapState.forceOfflineMode) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f).padding(end = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudOff,
                                contentDescription = null,
                                tint = if (mapState.forceOfflineMode) ApexColors.ClassicAmber else ApexColors.MutedText,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "Forçar Modo Offline",
                                    style = TextStyle(
                                        fontFamily = RajdhaniFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.5.sp,
                                        color = Color.White
                                    )
                                )
                                Text(
                                    text = if (mapState.forceOfflineMode) {
                                        "Carregando somente do cache local (zero dados)"
                                    } else {
                                        "Sem internet, o cache local assume automaticamente"
                                    },
                                    style = TextStyle(
                                        fontFamily = ShareTechMonoFamily,
                                        fontSize = 8.8.sp,
                                        color = ApexColors.MutedText
                                    )
                                )
                            }
                        }
                        Switch(
                            checked = mapState.forceOfflineMode,
                            onCheckedChange = onToggleForceOffline,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = ApexColors.ClassicAmber.copy(alpha = 0.75f),
                                uncheckedThumbColor = ApexColors.MutedText,
                                uncheckedTrackColor = Color(0xFF1A2232),
                                uncheckedBorderColor = Color(0xFF2B364B)
                            )
                        )
                    }

                    if (!mapState.poiStatusBanner.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF0E1724))
                                .border(1.dp, ApexColors.IceBlue.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Place,
                                contentDescription = null,
                                tint = ApexColors.IceBlue,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = mapState.poiStatusBanner,
                                style = TextStyle(
                                    fontFamily = ShareTechMonoFamily,
                                    fontSize = 9.2.sp,
                                    color = Color.White
                                )
                            )
                        }
                    }

                    if (mapState.savedRegions.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF0C1018))
                                .border(1.dp, ModalBorder, RoundedCornerShape(10.dp))
                                .padding(vertical = 24.dp, horizontal = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Place,
                                contentDescription = null,
                                tint = ApexColors.MutedText.copy(alpha = 0.6f),
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = "Nenhuma região offline salva ainda",
                                style = TextStyle(
                                    fontFamily = RajdhaniFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            )
                            Text(
                                text = "Use a aba \"Baixar Nova Região\" para salvar sua cidade ou estrada.",
                                style = TextStyle(
                                    fontFamily = ShareTechMonoFamily,
                                    fontSize = 9.sp,
                                    color = ApexColors.MutedText
                                )
                            )
                        }
                    } else {
                        val dateFormat = remember { SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR")) }
                        mapState.savedRegions.forEach { region ->
                            SavedRegionCard(
                                region = region,
                                formattedDate = dateFormat.format(Date(region.dataCriacao)),
                                isRefreshingPois = mapState.refreshingPoisRegionId == region.id,
                                anyPoiRefreshBusy = mapState.refreshingPoisRegionId != null,
                                onGoToRegion = { onFocusRegion(region) },
                                onRefreshPois = { onRefreshRegionPois(region) },
                                onDelete = { onDeleteRegion(region.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OfflineTabButton(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) Color(0xFF162030) else Color.Transparent)
            .clickable { onClick() }
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(
                fontFamily = RajdhaniFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp,
                color = if (selected) Color.White else ApexColors.MutedText
            )
        )
        Spacer(modifier = Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth(0.45f)
                .height(2.dp)
                .background(if (selected) ApexColors.IceBlue else Color.Transparent)
        )
    }
}

@Composable
private fun EstimationCell(label: String, value: String, valueColor: Color) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = label,
            style = TextStyle(
                fontFamily = ShareTechMonoFamily,
                fontSize = 8.sp,
                letterSpacing = 1.sp,
                color = ApexColors.MutedText
            )
        )
        Text(
            text = value,
            style = TextStyle(
                fontFamily = ShareTechMonoFamily,
                fontSize = 10.5.sp,
                color = valueColor,
                fontFeatureSettings = "tnum"
            )
        )
    }
}

@Composable
private fun SavedRegionCard(
    region: OfflineRegionRecord,
    formattedDate: String,
    isRefreshingPois: Boolean,
    anyPoiRefreshBusy: Boolean,
    onGoToRegion: () -> Unit,
    onRefreshPois: () -> Unit,
    onDelete: () -> Unit
) {
    val styleLabel = MapTileStyle.entries.firstOrNull { it.name == region.tileStyleName }?.label ?: "Escuro"
    val needsRetry = region.poiFetchFailed || region.poiCount == 0

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(ModalCardBg)
            .border(1.dp, ModalBorder, RoundedCornerShape(10.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = region.nome,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(
                        fontFamily = RajdhaniFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.5.sp,
                        color = Color.White
                    )
                )
                Text(
                    text = "$styleLabel • Z${region.minZoom}–${region.maxZoom} • ~${String.format(Locale.US, "%.1f", region.tamanhoEstimadoMb)} MB • $formattedDate",
                    style = TextStyle(
                        fontFamily = ShareTechMonoFamily,
                        fontSize = 8.8.sp,
                        color = ApexColors.MutedText,
                        fontFeatureSettings = "tnum"
                    )
                )
                Text(
                    text = when {
                        isRefreshingPois -> "Baixando locais offline via Overpass..."
                        region.poiCount > 0 -> "${region.poiCount} locais salvos offline (postos, oficinas, hospitais...)"
                        region.poiFetchFailed -> "Locais não baixados (Overpass indisponível na hora)"
                        else -> "Nenhum local salvo nesta região ainda"
                    },
                    style = TextStyle(
                        fontFamily = ShareTechMonoFamily,
                        fontSize = 8.6.sp,
                        color = when {
                            isRefreshingPois -> ApexColors.IceBlue
                            region.poiCount > 0 -> ApexColors.NeonGreen
                            else -> ApexColors.ClassicAmber
                        }
                    )
                )
            }
        }

        // Discreet button to Download / Update or Retry POIs independently of map tiles
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(if (needsRetry) Color(0xFF1F1A11) else Color(0xFF101824))
                .border(
                    1.dp,
                    if (needsRetry) ApexColors.ClassicAmber.copy(alpha = 0.55f) else Color(0xFF233044),
                    RoundedCornerShape(8.dp)
                )
                .clickable(enabled = !anyPoiRefreshBusy) { onRefreshPois() }
                .padding(vertical = 6.dp, horizontal = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = null,
                tint = if (needsRetry) ApexColors.ClassicAmber else ApexColors.IceBlue,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.size(6.dp))
            Text(
                text = when {
                    isRefreshingPois -> "BAIXANDO LOCAIS..."
                    region.poiFetchFailed -> "TENTAR BAIXAR LOCAIS NOVAMENTE"
                    region.poiCount == 0 -> "BAIXAR LOCAIS OFFLINE"
                    else -> "ATUALIZAR LOCAIS"
                },
                style = TextStyle(
                    fontFamily = ShareTechMonoFamily,
                    fontSize = 9.sp,
                    letterSpacing = 0.5.sp,
                    color = if (anyPoiRefreshBusy && !isRefreshingPois) ApexColors.MutedText else Color.White
                )
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF142132))
                    .border(1.dp, ApexColors.IceBlue.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                    .clickable { onGoToRegion() }
                    .padding(vertical = 7.dp, horizontal = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.MyLocation,
                    contentDescription = null,
                    tint = ApexColors.IceBlue,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text(
                    text = "IR PARA REGIÃO",
                    style = TextStyle(
                        fontFamily = ShareTechMonoFamily,
                        fontSize = 9.5.sp,
                        letterSpacing = 0.6.sp,
                        color = Color.White
                    )
                )
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF221216))
                    .border(1.dp, ApexColors.RacingRedHot.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                    .clickable { onDelete() }
                    .padding(vertical = 7.dp, horizontal = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Excluir região",
                    tint = ApexColors.RacingRedHot,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.size(4.dp))
                Text(
                    text = "EXCLUIR",
                    style = TextStyle(
                        fontFamily = ShareTechMonoFamily,
                        fontSize = 9.5.sp,
                        letterSpacing = 0.6.sp,
                        color = Color.White
                    )
                )
            }
        }
    }
}
