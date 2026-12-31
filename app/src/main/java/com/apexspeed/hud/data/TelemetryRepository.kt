package com.apexspeed.hud.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.apexspeed.hud.model.EngineSoundProfile
import com.apexspeed.hud.model.GaugeStyle
import com.apexspeed.hud.model.OnixColorScheme
import com.apexspeed.hud.model.SpeedLimitOption
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "apex_speed_prefs")

data class PersistedSettings(
    val odometerKm: Float = 0f,
    val bestZeroToHundredSec: Float? = null,
    val selectedGauge: GaugeStyle = GaugeStyle.ONIX_GM,
    val onixColorScheme: OnixColorScheme = OnixColorScheme.ICE_BLUE,
    val speedLimit: SpeedLimitOption = SpeedLimitOption.OFF,
    val engineSoundProfile: EngineSoundProfile = EngineSoundProfile.TURBO_4CC,
    val soundAlertEnabled: Boolean = true,
    val showMediaPlayer: Boolean = true,
    val defaultMusicPlayerPackage: String? = null
)

class TelemetryRepository(private val context: Context) {

    private object Keys {
        val ODOMETER_KM = floatPreferencesKey("odometer_km")
        val BEST_0_100 = floatPreferencesKey("best_0_100_sec")
        val SELECTED_GAUGE = stringPreferencesKey("selected_gauge")
        val ONIX_COLOR = stringPreferencesKey("onix_color_scheme")
        val SPEED_LIMIT_KMH = intPreferencesKey("speed_limit_kmh")
        val ENGINE_PROFILE = stringPreferencesKey("engine_sound_profile")
        val ALERT_SOUND_ENABLED = booleanPreferencesKey("alert_sound_enabled")
        val SHOW_MEDIA_PLAYER = booleanPreferencesKey("show_media_player")
        val DEFAULT_MUSIC_PLAYER_PKG = stringPreferencesKey("default_music_player_pkg")
    }

    val settingsFlow: Flow<PersistedSettings> = context.dataStore.data.map { prefs ->
        val gaugeName = prefs[Keys.SELECTED_GAUGE]
        val gauge = GaugeStyle.entries.firstOrNull { it.name == gaugeName } ?: GaugeStyle.ONIX_GM

        val onixName = prefs[Keys.ONIX_COLOR]
        val onix = OnixColorScheme.entries.firstOrNull { it.name == onixName } ?: OnixColorScheme.ICE_BLUE

        val limitVal = prefs[Keys.SPEED_LIMIT_KMH] ?: 0
        val limit = SpeedLimitOption.entries.firstOrNull { it.kmh == limitVal } ?: SpeedLimitOption.OFF

        val profileName = prefs[Keys.ENGINE_PROFILE]
        val profile = EngineSoundProfile.entries.firstOrNull { it.name == profileName }
            ?: EngineSoundProfile.TURBO_4CC

        val bestRaw = prefs[Keys.BEST_0_100]
        val savedPlayerPkg = prefs[Keys.DEFAULT_MUSIC_PLAYER_PKG]?.takeIf { it.isNotBlank() }
        PersistedSettings(
            odometerKm = prefs[Keys.ODOMETER_KM] ?: 0f,
            bestZeroToHundredSec = bestRaw?.takeIf { it > 0f },
            selectedGauge = gauge,
            onixColorScheme = onix,
            speedLimit = limit,
            engineSoundProfile = profile,
            soundAlertEnabled = prefs[Keys.ALERT_SOUND_ENABLED] ?: true,
            showMediaPlayer = prefs[Keys.SHOW_MEDIA_PLAYER] ?: true,
            defaultMusicPlayerPackage = savedPlayerPkg
        )
    }

    suspend fun saveOdometer(km: Float) {
        context.dataStore.edit { it[Keys.ODOMETER_KM] = km }
    }

    suspend fun saveBestZeroToHundred(seconds: Float) {
        context.dataStore.edit { it[Keys.BEST_0_100] = seconds }
    }

    suspend fun saveSelectedGauge(gauge: GaugeStyle) {
        context.dataStore.edit { it[Keys.SELECTED_GAUGE] = gauge.name }
    }

    suspend fun saveOnixColorScheme(scheme: OnixColorScheme) {
        context.dataStore.edit { it[Keys.ONIX_COLOR] = scheme.name }
    }

    suspend fun saveSpeedLimit(limit: SpeedLimitOption) {
        context.dataStore.edit { it[Keys.SPEED_LIMIT_KMH] = limit.kmh }
    }

    suspend fun saveEngineSoundProfile(profile: EngineSoundProfile) {
        context.dataStore.edit { it[Keys.ENGINE_PROFILE] = profile.name }
    }

    suspend fun saveAlertSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ALERT_SOUND_ENABLED] = enabled }
    }

    suspend fun saveShowMediaPlayer(show: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_MEDIA_PLAYER] = show }
    }

    suspend fun saveDefaultMusicPlayerPackage(packageName: String?) {
        context.dataStore.edit { it[Keys.DEFAULT_MUSIC_PLAYER_PKG] = packageName.orEmpty() }
    }
}
