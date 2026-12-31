package com.apexspeed.hud.ui.components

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.RestartAlt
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.apexspeed.hud.model.TelemetryUiState
import com.apexspeed.hud.ui.theme.ApexColors
import com.apexspeed.hud.ui.theme.OrbitronFamily
import com.apexspeed.hud.ui.theme.RajdhaniFamily
import com.apexspeed.hud.ui.theme.ShareTechMonoFamily
import java.util.Locale

private val FuelCardBg = Color(0xCC080B12)
private val FuelCardBorder = Color(0xFF1F293B)
private val FuelModalBg = Color(0xF5090C12)
private val FuelInputBg = Color(0xFF0F141E)
private val FuelAccentMoney = Color(0xFF2AD98E)
private val BrLocale = Locale("pt", "BR")

/**
 * Always-visible compact OLED Dark Glass mini fuel cost panel.
 * Displays real-time trip distance (km), fuel consumed (L), and money spent (R$)
 * with tabular numerals. Tap anywhere on the card to configure km/L and R$/L.
 */
@Composable
fun FuelCostMiniCard(
    state: TelemetryUiState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val distText = String.format(BrLocale, "%.1f km", state.tripDistanceKm)
    val litersText = String.format(BrLocale, "%.2f L", state.fuelLitersUsed)
    val moneyText = String.format(BrLocale, "R$ %.2f", state.fuelCostBrl)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(FuelCardBg)
            .border(1.dp, FuelCardBorder, RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.LocalGasStation,
                contentDescription = "Configurar gasto de combustível",
                tint = ApexColors.ClassicAmber,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = moneyText,
                style = TextStyle(
                    fontFamily = ShareTechMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = FuelAccentMoney,
                    fontFeatureSettings = "tnum"
                )
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = distText,
                style = TextStyle(
                    fontFamily = ShareTechMonoFamily,
                    fontSize = 9.5.sp,
                    color = Color.White.copy(alpha = 0.88f),
                    fontFeatureSettings = "tnum"
                )
            )
            Text(
                text = "•",
                style = TextStyle(
                    fontFamily = ShareTechMonoFamily,
                    fontSize = 9.sp,
                    color = ApexColors.MutedText
                )
            )
            Text(
                text = litersText,
                style = TextStyle(
                    fontFamily = ShareTechMonoFamily,
                    fontSize = 9.5.sp,
                    color = ApexColors.ClassicAmber.copy(alpha = 0.92f),
                    fontFeatureSettings = "tnum"
                )
            )
        }
    }
}

/**
 * 1-tap dark automotive modal to configure vehicle average consumption (km/L),
 * fuel price (R$/L), and reset current trip cost.
 */
@Composable
fun FuelConfigDialog(
    state: TelemetryUiState,
    onDismiss: () -> Unit,
    onSave: (kmPerLiter: Float, pricePerLiter: Float) -> Unit,
    onResetTrip: () -> Unit
) {
    var avgText by remember(state.fuelConsumptionKmPerL) {
        mutableStateOf(String.format(BrLocale, "%.1f", state.fuelConsumptionKmPerL))
    }
    var priceText by remember(state.fuelPricePerLiter) {
        mutableStateOf(String.format(BrLocale, "%.2f", state.fuelPricePerLiter))
    }

    val parsedAvg = parseDecimalInput(avgText)
    val parsedPrice = parseDecimalInput(priceText)
    val previewLiters = if (parsedAvg != null && parsedAvg > 0f && state.tripDistanceKm > 0f) {
        state.tripDistanceKm / parsedAvg
    } else {
        0f
    }
    val previewCost = if (parsedPrice != null && parsedPrice > 0f) {
        previewLiters * parsedPrice
    } else {
        0f
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .clip(RoundedCornerShape(16.dp))
                .background(FuelModalBg)
                .border(1.dp, FuelCardBorder, RoundedCornerShape(16.dp))
                .padding(18.dp)
                .verticalScroll(rememberScrollState()),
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
                        imageVector = Icons.Rounded.LocalGasStation,
                        contentDescription = null,
                        tint = ApexColors.ClassicAmber,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = "GASTO DE COMBUSTÍVEL",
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
                        .border(1.dp, FuelCardBorder, RoundedCornerShape(8.dp))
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

            HorizontalDivider(color = FuelCardBorder, thickness = 1.dp)

            // Current trip live preview strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF0C1018))
                    .border(1.dp, FuelCardBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FuelSummaryCell(
                    label = "VIAGEM",
                    value = String.format(BrLocale, "%.1f km", state.tripDistanceKm),
                    valueColor = Color.White
                )
                FuelSummaryCell(
                    label = "CONSUMO",
                    value = String.format(BrLocale, "%.2f L", previewLiters),
                    valueColor = ApexColors.ClassicAmber
                )
                FuelSummaryCell(
                    label = "VALOR",
                    value = String.format(BrLocale, "R$ %.2f", previewCost),
                    valueColor = FuelAccentMoney
                )
            }

            // Input 1: Average consumption (km/L)
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = "MÉDIA DO VEÍCULO (km/L)",
                    style = TextStyle(
                        fontFamily = ShareTechMonoFamily,
                        fontSize = 9.5.sp,
                        letterSpacing = 1.3.sp,
                        color = ApexColors.MutedText
                    )
                )
                OutlinedTextField(
                    value = avgText,
                    onValueChange = { raw ->
                        val cleaned = raw.filter { it.isDigit() || it == ',' || it == '.' }
                        if (cleaned.length <= 7) avgText = cleaned
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    suffix = {
                        Text(
                            text = "km/L",
                            style = TextStyle(
                                fontFamily = ShareTechMonoFamily,
                                fontSize = 11.sp,
                                color = ApexColors.MutedText
                            )
                        )
                    },
                    placeholder = {
                        Text(
                            text = "Ex: 10,5",
                            style = TextStyle(
                                fontFamily = ShareTechMonoFamily,
                                fontSize = 14.sp,
                                color = ApexColors.MutedText.copy(alpha = 0.6f)
                            )
                        )
                    },
                    textStyle = TextStyle(
                        fontFamily = ShareTechMonoFamily,
                        fontSize = 16.sp,
                        color = Color.White,
                        fontFeatureSettings = "tnum"
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ApexColors.IceBlue,
                        unfocusedBorderColor = Color(0xFF232E42),
                        focusedContainerColor = FuelInputBg,
                        unfocusedContainerColor = FuelInputBg,
                        cursorColor = ApexColors.IceBlue
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Input 2: Fuel price (R$/L)
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = "PREÇO DO COMBUSTÍVEL (R$/L)",
                    style = TextStyle(
                        fontFamily = ShareTechMonoFamily,
                        fontSize = 9.5.sp,
                        letterSpacing = 1.3.sp,
                        color = ApexColors.MutedText
                    )
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { raw ->
                        val cleaned = raw.filter { it.isDigit() || it == ',' || it == '.' }
                        if (cleaned.length <= 7) priceText = cleaned
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    prefix = {
                        Text(
                            text = "R$ ",
                            style = TextStyle(
                                fontFamily = ShareTechMonoFamily,
                                fontSize = 13.sp,
                                color = FuelAccentMoney
                            )
                        )
                    },
                    placeholder = {
                        Text(
                            text = "Ex: 6,19",
                            style = TextStyle(
                                fontFamily = ShareTechMonoFamily,
                                fontSize = 14.sp,
                                color = ApexColors.MutedText.copy(alpha = 0.6f)
                            )
                        )
                    },
                    textStyle = TextStyle(
                        fontFamily = ShareTechMonoFamily,
                        fontSize = 16.sp,
                        color = Color.White,
                        fontFeatureSettings = "tnum"
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = FuelAccentMoney,
                        unfocusedBorderColor = Color(0xFF232E42),
                        focusedContainerColor = FuelInputBg,
                        unfocusedContainerColor = FuelInputBg,
                        cursorColor = FuelAccentMoney
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            // Primary Save Button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF132620))
                    .border(1.dp, FuelAccentMoney.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                    .clickable {
                        val finalAvg = (parsedAvg ?: 0f).coerceAtLeast(0f)
                        val finalPrice = (parsedPrice ?: 0f).coerceAtLeast(0f)
                        onSave(finalAvg, finalPrice)
                        onDismiss()
                    }
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = FuelAccentMoney,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "SALVAR",
                    style = TextStyle(
                        fontFamily = OrbitronFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        letterSpacing = 1.sp,
                        color = Color.White
                    )
                )
            }

            // Reset Trip / Fuel Cost Button (keeps saved average & price)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF1F1216))
                    .border(1.dp, ApexColors.RacingRedHot.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                    .clickable {
                        onResetTrip()
                        onDismiss()
                    }
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = null,
                    tint = ApexColors.RacingRedHot,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "ZERAR GASTO / VIAGEM",
                    style = TextStyle(
                        fontFamily = RajdhaniFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                        letterSpacing = 0.8.sp,
                        color = Color.White
                    )
                )
            }
        }
    }
}

@Composable
private fun FuelSummaryCell(label: String, value: String, valueColor: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = TextStyle(
                fontFamily = ShareTechMonoFamily,
                fontSize = 8.sp,
                letterSpacing = 1.1.sp,
                color = ApexColors.MutedText
            )
        )
        Text(
            text = value,
            style = TextStyle(
                fontFamily = ShareTechMonoFamily,
                fontSize = 11.5.sp,
                color = valueColor,
                fontFeatureSettings = "tnum"
            )
        )
    }
}

private fun parseDecimalInput(raw: String): Float? {
    val normalized = raw.trim().replace(',', '.')
    if (normalized.isEmpty() || normalized == ".") return null
    return normalized.toFloatOrNull()
}
