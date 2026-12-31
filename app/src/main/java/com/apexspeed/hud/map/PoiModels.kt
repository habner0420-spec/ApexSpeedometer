package com.apexspeed.hud.map

import android.location.Location
import java.text.Normalizer
import java.util.Locale

enum class PoiCategory(
    val id: String,
    val label: String,
    val chipLabel: String,
    val defaultName: String
) {
    FUEL("fuel", "Posto de Combustível", "Postos", "Posto de Combustível"),
    REPAIR("repair", "Oficina / Borracharia", "Oficinas", "Oficina / Borracharia"),
    HOSPITAL("hospital", "Hospital / UPA / Clínica", "Hospitais", "Hospital / UPA"),
    MARKET_PHARMACY("market", "Mercado / Farmácia", "Mercados", "Mercado / Farmácia"),
    POLICE("police", "Polícia / PRF", "Polícia", "Polícia / PRF");

    companion object {
        fun fromId(raw: String?): PoiCategory? =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true) }
    }
}

enum class PoiFilterMode(val label: String, val category: PoiCategory?) {
    HIDE("Ocultar", null),
    ALL("Todos", null),
    FUEL("Postos", PoiCategory.FUEL),
    REPAIR("Oficinas", PoiCategory.REPAIR),
    HOSPITAL("Hospitais", PoiCategory.HOSPITAL),
    MARKET_PHARMACY("Mercados", PoiCategory.MARKET_PHARMACY),
    POLICE("Polícia", PoiCategory.POLICE)
}

data class OfflinePoi(
    val id: String,
    val nome: String,
    val categoria: PoiCategory,
    val lat: Double,
    val lon: Double,
    val regionId: String = ""
)

object PoiDistanceUtils {

    private val brLocale = Locale("pt", "BR")
    private val accentRegex = Regex("\\p{InCombiningDiacriticalMarks}+")

    fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Float {
        val out = FloatArray(1)
        Location.distanceBetween(lat1, lon1, lat2, lon2, out)
        return (out[0] / 1000f).coerceAtLeast(0f)
    }

    fun formatDistance(distanceKm: Float): String {
        return if (distanceKm < 1.0f) {
            val meters = (distanceKm * 1000f).toInt().coerceAtLeast(1)
            "$meters m"
        } else if (distanceKm < 100f) {
            String.format(brLocale, "%.1f km", distanceKm)
        } else {
            String.format(brLocale, "%.0f km", distanceKm)
        }
    }

    fun normalizeSearchText(text: String): String {
        val decomposed = Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        return accentRegex.replace(decomposed, "").trim()
    }
}
