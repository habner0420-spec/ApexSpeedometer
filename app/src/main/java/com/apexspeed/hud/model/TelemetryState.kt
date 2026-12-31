package com.apexspeed.hud.model

enum class GaugeStyle(
    val displayName: String,
    val shortName: String,
    val category: String
) {
    ONIX_GM("Onix GM Digital", "Onix", "DIGITAL"),
    AUDI_RS("Audi RS Virtual Cockpit", "Audi RS", "HÍBRIDO"),
    PORSCHE_GT3("Porsche 911 GT3 Classic", "GT3", "HÍBRIDO"),
    SUPERCAR_F1("Supercar F1 Racing", "F1", "DIGITAL"),
    TESLA_HUD("Tesla HUD Minimal OLED", "Tesla", "DIGITAL"),
    JDM_SUPRA("JDM Supra / Skyline 90s", "JDM 90s", "DIGITAL"),
    NFS_NEON("NFS Underground Neon", "NFS Neon", "ANALÓGICO"),
    COPA_TURBO("Copa Turbo", "Copa Turbo", "ANALÓGICO"),
    CYBERPUNK_QUADRA("Cyberpunk Quadra", "Cyberpunk", "ANALÓGICO"),
    MUSCLE_V8("Muscle V8 Cromado", "Muscle V8", "ANALÓGICO")
}

enum class OnixColorScheme(val label: String) {
    ICE_BLUE("Azul Ice"),
    CLASSIC_AMBER("Âmbar Clássico")
}

enum class EngineSoundProfile(val label: String, val shortLabel: String) {
    TURBO_4CC("4cc Turbo", "4ccT"),
    MUSCLE_V8("V8 Muscle", "V8"),
    F1_V10("F1 V10", "V10")
}

enum class SpeedLimitOption(val kmh: Int, val label: String) {
    OFF(0, "OFF"),
    LIMIT_60(60, "60"),
    LIMIT_80(80, "80"),
    LIMIT_100(100, "100"),
    LIMIT_120(120, "120");

    fun next(): SpeedLimitOption {
        val values = entries
        return values[(ordinal + 1) % values.size]
    }
}

enum class GpsSignalQuality(val label: String, val bars: Int) {
    NO_PERMISSION("Sem GPS", 0),
    SEARCHING("Buscando", 1),
    WEAK("Fraco", 2),
    GOOD("Bom", 3),
    EXCELLENT("Preciso", 4)
}

enum class OperatingMode(val label: String) {
    GPS("GPS"),
    SIMULATOR("SIM")
}

enum class DragTimerPhase {
    IDLE,
    ARMED,
    RUNNING,
    FINISHED
}

data class TelemetryUiState(
    val speedKmh: Float = 0f,
    val rawTargetSpeedKmh: Float = 0f,
    val rpm: Float = 850f,
    val maxRpm: Float = 8000f,
    val gear: Int = 1, // 0 = N, 1..6 = gears
    val turboBoostBar: Float = 0f, // -0.2 to +1.8 BAR
    val gForceLat: Float = 0f, // Lateral G
    val gForceLon: Float = 0f, // Longitudinal G (+ accel, - brake)
    val powerRatio: Float = 0f, // -1f (regen/brake) to +1f (full power)
    val isShiftCut: Boolean = false,
    val isThrottlePressed: Boolean = false,
    val isAutoDemoActive: Boolean = false,

    // Trip computer & Fuel cost
    val tripDistanceKm: Float = 0f,
    val odometerKm: Float = 0f,
    val maxSpeedTripKmh: Float = 0f,
    val fuelConsumptionKmPerL: Float = 10.0f,
    val fuelPricePerLiter: Float = 6.00f,

    // 0-100 km/h Drag Timer
    val dragPhase: DragTimerPhase = DragTimerPhase.ARMED,
    val dragCurrentSec: Float = 0f,
    val dragLastSec: Float? = null,
    val bestZeroToHundredSec: Float? = null,

    // Modes & settings
    val operatingMode: OperatingMode = OperatingMode.GPS,
    val gpsQuality: GpsSignalQuality = GpsSignalQuality.SEARCHING,
    val gpsAccuracyMeters: Float? = null,
    val hasLocationPermission: Boolean = false,
    val isHudMirrored: Boolean = false,
    val speedLimit: SpeedLimitOption = SpeedLimitOption.OFF,
    val isOverSpeed: Boolean = false,
    val soundAlertEnabled: Boolean = true,
    val engineSoundEnabled: Boolean = false,
    val engineSoundProfile: EngineSoundProfile = EngineSoundProfile.TURBO_4CC,
    val onixColorScheme: OnixColorScheme = OnixColorScheme.ICE_BLUE,
    val selectedGauge: GaugeStyle = GaugeStyle.ONIX_GM,
    val showMediaPlayer: Boolean = true,
    val defaultMusicPlayerPackage: String? = null
) {
    val fuelLitersUsed: Float
        get() = if (fuelConsumptionKmPerL > 0f && tripDistanceKm > 0f) {
            tripDistanceKm / fuelConsumptionKmPerL
        } else {
            0f
        }

    val fuelCostBrl: Float
        get() = if (fuelConsumptionKmPerL > 0f && fuelPricePerLiter > 0f && tripDistanceKm > 0f) {
            fuelLitersUsed * fuelPricePerLiter
        } else {
            0f
        }
}
