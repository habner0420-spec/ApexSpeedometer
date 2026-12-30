package com.apexspeed.hud.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.apexspeed.hud.R

object ApexColors {
    val OledBlack = Color(0xFF000000)
    val DeepNight = Color(0xFF05070B)
    val PanelGlass = Color(0xB80A0F18)
    val PanelBorder = Color(0x38FFFFFF)

    // Accents across gauges
    val IceBlue = Color(0xFF28D8FF)
    val IceBlueDim = Color(0xFF0C3444)
    val ClassicAmber = Color(0xFFFFA524)
    val ClassicAmberDim = Color(0xFF422806)
    val RacingRed = Color(0xFFFF2436)
    val RacingRedHot = Color(0xFFFF4655)
    val ElectricYellow = Color(0xFFFFE600)
    val NeonGreen = Color(0xFF19FF8C)
    val NeonCyan = Color(0xFF00F0FF)
    val CopaOrange = Color(0xFFFF6A00)
    val ChromeBright = Color(0xFFE7EDF5)
    val ChromeMid = Color(0xFF7B8796)
    val ChromeDark = Color(0xFF20262E)
    val GoldGt3 = Color(0xFFFFC145)
    val MutedText = Color(0xFF8A96A8)
}

val OrbitronFamily = FontFamily(
    Font(R.font.orbitron_medium, FontWeight.Medium),
    Font(R.font.orbitron_bold, FontWeight.Bold),
    Font(R.font.orbitron_black, FontWeight.Black)
)

val RajdhaniFamily = FontFamily(
    Font(R.font.rajdhani_medium, FontWeight.Medium),
    Font(R.font.rajdhani_semibold, FontWeight.SemiBold),
    Font(R.font.rajdhani_bold, FontWeight.Bold)
)

val ChakraPetchFamily = FontFamily(
    Font(R.font.chakra_petch_medium, FontWeight.Medium),
    Font(R.font.chakra_petch_bold, FontWeight.Bold),
    Font(R.font.chakra_petch_bold_italic, FontWeight.Bold, FontStyle.Italic)
)

val ShareTechMonoFamily = FontFamily(
    Font(R.font.share_tech_mono, FontWeight.Normal)
)

private val DarkOledScheme = darkColorScheme(
    primary = ApexColors.IceBlue,
    secondary = ApexColors.RacingRed,
    tertiary = ApexColors.ClassicAmber,
    background = ApexColors.OledBlack,
    surface = ApexColors.DeepNight,
    onPrimary = Color.Black,
    onBackground = Color.White,
    onSurface = Color.White
)

@Composable
fun ApexSpeedTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkOledScheme,
        content = content
    )
}
