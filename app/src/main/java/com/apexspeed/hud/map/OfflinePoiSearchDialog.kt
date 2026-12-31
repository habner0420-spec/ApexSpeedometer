package com.apexspeed.hud.map

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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

private val SearchModalBg = Color(0xF5090C12)
private val SearchCardBg = Color(0xFF0F141E)
private val SearchBorder = Color(0xFF1C2333)

private data class PoiSearchResult(
    val poi: OfflinePoi,
    val distanceKm: Float
)

/**
 * 100% Offline Quick Search modal querying exclusively local saved JSON POIs.
 * Filters by normalized text and/or category and sorts strictly by shortest distance in km
 * from the current GPS location.
 */
@Composable
fun OfflinePoiSearchDialog(
    mapState: MapUiState,
    telemetryState: TelemetryUiState,
    onDismiss: () -> Unit,
    onSelectResult: (OfflinePoi) -> Unit,
    onOpenOfflineMaps: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<PoiCategory?>(null) }

    val refLat = telemetryState.latitude ?: mapState.currentCenterLat
    val refLon = telemetryState.longitude ?: mapState.currentCenterLon
    val hasLiveGps = telemetryState.latitude != null && telemetryState.longitude != null

    val sortedResults = remember(mapState.loadedPois, query, selectedCategory, refLat, refLon) {
        val normQuery = PoiDistanceUtils.normalizeSearchText(query)
        mapState.loadedPois
            .asSequence()
            .filter { poi ->
                if (selectedCategory != null && poi.categoria != selectedCategory) {
                    return@filter false
                }
                if (normQuery.isNotEmpty()) {
                    val normName = PoiDistanceUtils.normalizeSearchText(poi.nome)
                    val normCat = PoiDistanceUtils.normalizeSearchText(poi.categoria.label)
                    normName.contains(normQuery) || normCat.contains(normQuery)
                } else {
                    true
                }
            }
            .map { poi ->
                PoiSearchResult(
                    poi = poi,
                    distanceKm = PoiDistanceUtils.distanceKm(refLat, refLon, poi.lat, poi.lon)
                )
            }
            .sortedBy { it.distanceKm }
            .take(80)
            .toList()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.93f)
                .heightIn(max = 640.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(SearchModalBg)
                .border(1.dp, SearchBorder, RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = ApexColors.IceBlue,
                        modifier = Modifier.size(19.dp)
                    )
                    Column {
                        Text(
                            text = "BUSCA RÁPIDA OFFLINE",
                            style = TextStyle(
                                fontFamily = OrbitronFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                letterSpacing = 1.sp,
                                color = Color.White
                            )
                        )
                        Text(
                            text = if (hasLiveGps) {
                                "${mapState.loadedPois.size} locais salvos • ordenado por distância GPS"
                            } else {
                                "${mapState.loadedPois.size} locais salvos • ordenado pelo centro do mapa"
                            },
                            style = TextStyle(
                                fontFamily = ShareTechMonoFamily,
                                fontSize = 8.5.sp,
                                color = ApexColors.MutedText
                            )
                        )
                    }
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
                        contentDescription = "Fechar busca",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Text search input
            OutlinedTextField(
                value = query,
                onValueChange = { if (it.length <= 48) query = it },
                singleLine = true,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = ApexColors.MutedText,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Limpar texto",
                            tint = ApexColors.MutedText,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { query = "" }
                        )
                    }
                },
                placeholder = {
                    Text(
                        text = "Ex: Shell, Ipiranga, Hospital, Farmácia...",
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
                    focusedContainerColor = SearchCardBg,
                    unfocusedContainerColor = SearchCardBg,
                    cursorColor = ApexColors.IceBlue
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // Category chips (Todos + 5 driver categories)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SearchCategoryChip(
                    label = "Todos",
                    selected = selectedCategory == null,
                    accent = ApexColors.IceBlue,
                    icon = null,
                    onClick = { selectedCategory = null }
                )
                PoiCategory.entries.forEach { cat ->
                    SearchCategoryChip(
                        label = cat.chipLabel,
                        selected = selectedCategory == cat,
                        accent = poiCategoryColor(cat),
                        icon = poiCategoryIcon(cat),
                        onClick = {
                            selectedCategory = if (selectedCategory == cat) null else cat
                        }
                    )
                }
            }

            HorizontalDivider(color = SearchBorder, thickness = 1.dp)

            if (mapState.loadedPois.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF0C1018))
                        .border(1.dp, SearchBorder, RoundedCornerShape(10.dp))
                        .padding(vertical = 22.dp, horizontal = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Nenhum local offline salvo ainda",
                        style = TextStyle(
                            fontFamily = RajdhaniFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = Color.White
                        )
                    )
                    Text(
                        text = "Baixe uma região em Mapas Offline (ou atualize os locais de uma região salva) para pesquisar sem internet.",
                        style = TextStyle(
                            fontFamily = ShareTechMonoFamily,
                            fontSize = 9.sp,
                            color = ApexColors.MutedText
                        )
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(Color(0xFF142234))
                            .border(1.dp, ApexColors.IceBlue.copy(alpha = 0.6f), RoundedCornerShape(9.dp))
                            .clickable {
                                onDismiss()
                                onOpenOfflineMaps()
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudDownload,
                            contentDescription = null,
                            tint = ApexColors.IceBlue,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "ABRIR MAPAS OFFLINE",
                            style = TextStyle(
                                fontFamily = ShareTechMonoFamily,
                                fontSize = 10.sp,
                                color = Color.White
                            )
                        )
                    }
                }
            } else if (sortedResults.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Nenhum local encontrado para \"$query\".",
                        style = TextStyle(
                            fontFamily = ShareTechMonoFamily,
                            fontSize = 10.sp,
                            color = ApexColors.MutedText
                        )
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(sortedResults, key = { it.poi.id }) { item ->
                        val accent = poiCategoryColor(item.poi.categoria)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(SearchCardBg)
                                .border(1.dp, SearchBorder, RoundedCornerShape(10.dp))
                                .clickable { onSelectResult(item.poi) }
                                .padding(horizontal = 11.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(accent.copy(alpha = 0.14f))
                                    .border(1.dp, accent.copy(alpha = 0.42f), RoundedCornerShape(9.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = poiCategoryIcon(item.poi.categoria),
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.poi.nome,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TextStyle(
                                        fontFamily = RajdhaniFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = Color.White
                                    )
                                )
                                Text(
                                    text = item.poi.categoria.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TextStyle(
                                        fontFamily = ShareTechMonoFamily,
                                        fontSize = 8.8.sp,
                                        color = ApexColors.MutedText
                                    )
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = PoiDistanceUtils.formatDistance(item.distanceKm),
                                    style = TextStyle(
                                        fontFamily = ShareTechMonoFamily,
                                        fontSize = 11.sp,
                                        color = accent,
                                        fontFeatureSettings = "tnum"
                                    )
                                )
                                Icon(
                                    imageVector = Icons.Rounded.NearMe,
                                    contentDescription = "Ir ao local",
                                    tint = ApexColors.MutedText,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchCategoryChip(
    label: String,
    selected: Boolean,
    accent: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) Color(0xFF141E2F) else SearchCardBg)
            .border(
                1.dp,
                if (selected) accent.copy(alpha = 0.72f) else SearchBorder,
                RoundedCornerShape(8.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 9.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accent else ApexColors.MutedText,
                modifier = Modifier.size(13.dp)
            )
        }
        Text(
            text = label,
            style = TextStyle(
                fontFamily = ShareTechMonoFamily,
                fontSize = 9.5.sp,
                color = if (selected) Color.White else ApexColors.MutedText
            )
        )
    }
}
