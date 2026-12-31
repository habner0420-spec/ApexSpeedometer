package com.apexspeed.hud.engine

import android.app.Application
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.apexspeed.hud.audio.EngineSoundSynthesizer
import com.apexspeed.hud.data.GpsLocationProvider
import com.apexspeed.hud.data.TelemetryRepository
import com.apexspeed.hud.media.MediaControlManager
import com.apexspeed.hud.model.DragTimerPhase
import com.apexspeed.hud.model.EngineSoundProfile
import com.apexspeed.hud.model.GaugeStyle
import com.apexspeed.hud.model.GpsSignalQuality
import com.apexspeed.hud.model.GpsTrackPoint
import com.apexspeed.hud.model.OnixColorScheme
import com.apexspeed.hud.model.OperatingMode
import com.apexspeed.hud.model.SpeedLimitOption
import com.apexspeed.hud.model.TelemetryUiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

class TelemetryViewModel(application: Application) : AndroidViewModel(application), SensorEventListener {

    private val repository = TelemetryRepository(application)
    private val gpsProvider = GpsLocationProvider(application)
    private val simulator = PhysicsSimulator()
    private val engineSynth = EngineSoundSynthesizer()

    private val sensorManager = application.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val linearAccelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)

    private var toneGenerator: ToneGenerator? = null
    private var gpsJob: Job? = null

    private val _uiState = MutableStateFlow(TelemetryUiState())
    val uiState: StateFlow<TelemetryUiState> = _uiState.asStateFlow()

    // Live GPS target values smoothed in the 60 Hz frame loop
    @Volatile private var latestGpsSpeedKmh = 0f
    @Volatile private var lastGpsTimestampMs = 0L
    @Volatile private var latestAccelLatG = 0f
    @Volatile private var latestAccelLonG = 0f

    private var lastFrameElapsedMs = SystemClock.elapsedRealtime()
    private var lastOdoPersistedKm = 0f
    private var lastLimitBeepMs = 0L
    private var dragStartElapsedMs = 0L
    private var prevSimGear = 1

    init {
        viewModelScope.launch {
            val saved = repository.settingsFlow.first()
            lastOdoPersistedKm = saved.odometerKm
            MediaControlManager.setDefaultPlayer(getApplication(), saved.defaultMusicPlayerPackage)
            _uiState.update {
                it.copy(
                    odometerKm = saved.odometerKm,
                    bestZeroToHundredSec = saved.bestZeroToHundredSec,
                    selectedGauge = saved.selectedGauge,
                    onixColorScheme = saved.onixColorScheme,
                    speedLimit = saved.speedLimit,
                    engineSoundProfile = saved.engineSoundProfile,
                    soundAlertEnabled = saved.soundAlertEnabled,
                    showMediaPlayer = saved.showMediaPlayer,
                    defaultMusicPlayerPackage = saved.defaultMusicPlayerPackage
                )
            }
        }

        linearAccelSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }

        startTelemetryLoop()
    }

    private fun startTelemetryLoop() {
        viewModelScope.launch {
            lastFrameElapsedMs = SystemClock.elapsedRealtime()
            while (isActive) {
                val now = SystemClock.elapsedRealtime()
                val dtSec = ((now - lastFrameElapsedMs) / 1000f).coerceIn(0.008f, 0.06f)
                lastFrameElapsedMs = now

                val state = _uiState.value

                val stepOutput: SimStepOutput = if (state.operatingMode == OperatingMode.SIMULATOR) {
                    simulator.step(
                        dtSec = dtSec,
                        throttlePressed = state.isThrottlePressed,
                        autoDemo = state.isAutoDemoActive
                    )
                } else {
                    // Interpolate GPS speed smoothly at 60 FPS
                    val gpsAgeMs = now - lastGpsTimestampMs
                    val targetSpeed = if (lastGpsTimestampMs > 0L && gpsAgeMs < 6000L) latestGpsSpeedKmh else 0f
                    val smoothedSpeed = state.speedKmh + (targetSpeed - state.speedKmh) * 0.22f
                    val finalSpeed = if (targetSpeed == 0f && smoothedSpeed < 0.8f) 0f else smoothedSpeed
                    simulator.deriveTelemetryFromRealSpeed(
                        realSpeedKmh = finalSpeed,
                        lonG = latestAccelLonG
                    )
                }

                // Trigger blow-off valve chirp on upshift
                if (stepOutput.upshifted && state.engineSoundEnabled) {
                    engineSynth.triggerBlowOffValve()
                }
                prevSimGear = stepOutput.gear

                // G-force blending (lateral from sensor or mild simulated curve in Auto Demo)
                val latG = if (state.operatingMode == OperatingMode.SIMULATOR) {
                    val simLat = if (state.isAutoDemoActive && stepOutput.speedKmh > 20f) {
                        (kotlin.math.sin(now / 1900.0) * (stepOutput.speedKmh / 240.0) * 0.65).toFloat()
                    } else 0f
                    state.gForceLat + (simLat - state.gForceLat) * 0.14f
                } else {
                    state.gForceLat + (latestAccelLatG - state.gForceLat) * 0.25f
                }
                val lonG = state.gForceLon + (stepOutput.gForceLon - state.gForceLon) * 0.28f

                // Update Trip & ODO (only simulated distance in SIM mode; GPS adds real distance directly)
                var tripKm = state.tripDistanceKm
                var odoKm = state.odometerKm
                if (state.operatingMode == OperatingMode.SIMULATOR && stepOutput.distanceDeltaKm > 0f) {
                    tripKm += stepOutput.distanceDeltaKm
                    odoKm += stepOutput.distanceDeltaKm
                }
                if (odoKm - lastOdoPersistedKm >= 0.1f) {
                    lastOdoPersistedKm = odoKm
                    val toSave = odoKm
                    viewModelScope.launch { repository.saveOdometer(toSave) }
                }

                val maxTripSpeed = maxOf(state.maxSpeedTripKmh, stepOutput.speedKmh)

                // 0-100 km/h Drag Timer state machine
                var dragPhase = state.dragPhase
                var dragCurrentSec = state.dragCurrentSec
                var dragLastSec = state.dragLastSec
                var bestSec = state.bestZeroToHundredSec

                when (dragPhase) {
                    DragTimerPhase.IDLE, DragTimerPhase.FINISHED -> {
                        if (stepOutput.speedKmh < 1.5f) {
                            dragPhase = DragTimerPhase.ARMED
                            dragCurrentSec = 0f
                        }
                    }
                    DragTimerPhase.ARMED -> {
                        if (stepOutput.speedKmh >= 2.2f) {
                            dragPhase = DragTimerPhase.RUNNING
                            dragStartElapsedMs = now
                            dragCurrentSec = 0f
                        }
                    }
                    DragTimerPhase.RUNNING -> {
                        if (stepOutput.speedKmh < 1.0f) {
                            // Aborted launch
                            dragPhase = DragTimerPhase.ARMED
                            dragCurrentSec = 0f
                        } else {
                            dragCurrentSec = (now - dragStartElapsedMs) / 1000f
                            if (stepOutput.speedKmh >= 100f) {
                                dragPhase = DragTimerPhase.FINISHED
                                dragLastSec = dragCurrentSec
                                if (bestSec == null || dragCurrentSec < bestSec) {
                                    bestSec = dragCurrentSec
                                    val saveBest = dragCurrentSec
                                    viewModelScope.launch { repository.saveBestZeroToHundred(saveBest) }
                                }
                            }
                        }
                    }
                }

                // Speed Limit Alert
                val isOverSpeed = state.speedLimit.kmh > 0 && stepOutput.speedKmh > state.speedLimit.kmh
                if (isOverSpeed && state.soundAlertEnabled && now - lastLimitBeepMs >= 1600L) {
                    lastLimitBeepMs = now
                    if (state.engineSoundEnabled) {
                        engineSynth.triggerSpeedLimitBeep()
                    } else {
                        playAlertBeep()
                    }
                }

                // Update engine synthesizer
                if (state.engineSoundEnabled) {
                    val throttle = when {
                        state.operatingMode == OperatingMode.SIMULATOR && state.isThrottlePressed -> 1f
                        state.operatingMode == OperatingMode.SIMULATOR && state.isAutoDemoActive -> stepOutput.powerRatio.coerceIn(0f, 1f)
                        else -> (stepOutput.powerRatio * 0.85f).coerceIn(0f, 1f)
                    }
                    engineSynth.setEngineParams(
                        rpm = stepOutput.rpm,
                        throttle = throttle,
                        boostBar = stepOutput.turboBoostBar,
                        soundProfile = state.engineSoundProfile
                    )
                }

                _uiState.update {
                    it.copy(
                        speedKmh = stepOutput.speedKmh,
                        rawTargetSpeedKmh = if (state.operatingMode == OperatingMode.GPS) latestGpsSpeedKmh else stepOutput.speedKmh,
                        rpm = stepOutput.rpm,
                        gear = stepOutput.gear,
                        turboBoostBar = stepOutput.turboBoostBar,
                        gForceLat = latG.coerceIn(-1.5f, 1.5f),
                        gForceLon = lonG.coerceIn(-1.5f, 1.5f),
                        powerRatio = stepOutput.powerRatio,
                        isShiftCut = stepOutput.isShiftCut,
                        tripDistanceKm = tripKm,
                        odometerKm = odoKm,
                        maxSpeedTripKmh = maxTripSpeed,
                        dragPhase = dragPhase,
                        dragCurrentSec = dragCurrentSec,
                        dragLastSec = dragLastSec,
                        bestZeroToHundredSec = bestSec,
                        isOverSpeed = isOverSpeed
                    )
                }

                delay(16L) // ~60 FPS
            }
        }
    }

    private fun playAlertBeep() {
        try {
            if (toneGenerator == null) {
                toneGenerator = ToneGenerator(AudioManager.STREAM_ALARM, 45)
            }
            toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP, 120)
        } catch (_: Exception) {
        }
    }

    fun onLocationPermissionResult(granted: Boolean) {
        _uiState.update {
            it.copy(
                hasLocationPermission = granted,
                gpsQuality = if (granted) GpsSignalQuality.SEARCHING else GpsSignalQuality.NO_PERMISSION
            )
        }
        if (granted) {
            if (_uiState.value.operatingMode == OperatingMode.GPS) {
                startGpsUpdates()
            }
        } else {
            // Stay in clean GPS mode (displaying NO_PERMISSION badge) — never force Simulator mode automatically
            stopGpsUpdates()
        }
    }

    fun setSimulationTestMode(enabled: Boolean) {
        setOperatingMode(if (enabled) OperatingMode.SIMULATOR else OperatingMode.GPS)
    }

    fun setOperatingMode(mode: OperatingMode) {
        if (_uiState.value.operatingMode == mode) return
        if (mode == OperatingMode.GPS) {
            _uiState.update {
                it.copy(
                    operatingMode = OperatingMode.GPS,
                    isThrottlePressed = false,
                    isAutoDemoActive = false,
                    gpsQuality = if (it.hasLocationPermission) GpsSignalQuality.SEARCHING else GpsSignalQuality.NO_PERMISSION
                )
            }
            if (_uiState.value.hasLocationPermission) {
                startGpsUpdates()
            }
        } else {
            stopGpsUpdates()
            simulator.reset()
            _uiState.update {
                it.copy(
                    operatingMode = OperatingMode.SIMULATOR,
                    isThrottlePressed = false,
                    isAutoDemoActive = false
                )
            }
        }
    }

    private fun startGpsUpdates() {
        gpsJob?.cancel()
        gpsJob = viewModelScope.launch {
            try {
                val distBuffer = FloatArray(1)
                gpsProvider.locationUpdates().collect { reading ->
                    latestGpsSpeedKmh = reading.speedKmh
                    lastGpsTimestampMs = SystemClock.elapsedRealtime()
                    _uiState.update { current ->
                        val newTrip = current.tripDistanceKm + reading.distanceDeltaKm
                        val newOdo = current.odometerKm + reading.distanceDeltaKm
                        val newBearing = reading.bearingDegrees ?: current.bearingDegrees

                        val updatedTrack = if (reading.accuracyMeters <= 35f) {
                            val last = current.trackPoints.lastOrNull()
                            val shouldAppend = if (last == null) {
                                true
                            } else {
                                Location.distanceBetween(
                                    last.latitude,
                                    last.longitude,
                                    reading.latitude,
                                    reading.longitude,
                                    distBuffer
                                )
                                distBuffer[0] >= 6f
                            }
                            if (shouldAppend) {
                                val nextList = current.trackPoints + GpsTrackPoint(
                                    latitude = reading.latitude,
                                    longitude = reading.longitude
                                )
                                if (nextList.size > 1500) nextList.drop(nextList.size - 1500) else nextList
                            } else {
                                current.trackPoints
                            }
                        } else {
                            current.trackPoints
                        }

                        current.copy(
                            gpsQuality = reading.quality,
                            gpsAccuracyMeters = reading.accuracyMeters,
                            tripDistanceKm = newTrip,
                            odometerKm = newOdo,
                            latitude = reading.latitude,
                            longitude = reading.longitude,
                            bearingDegrees = newBearing,
                            trackPoints = updatedTrack
                        )
                    }
                }
            } catch (_: SecurityException) {
                _uiState.update {
                    it.copy(
                        hasLocationPermission = false,
                        gpsQuality = GpsSignalQuality.NO_PERMISSION
                    )
                }
            }
        }
    }

    private fun stopGpsUpdates() {
        gpsJob?.cancel()
        gpsJob = null
    }

    fun setThrottlePressed(pressed: Boolean) {
        _uiState.update {
            it.copy(
                isThrottlePressed = pressed,
                isAutoDemoActive = if (pressed) false else it.isAutoDemoActive
            )
        }
    }

    fun toggleAutoDemo() {
        _uiState.update {
            it.copy(
                isAutoDemoActive = !it.isAutoDemoActive,
                isThrottlePressed = false
            )
        }
    }

    fun selectGauge(style: GaugeStyle) {
        if (_uiState.value.selectedGauge == style) return
        _uiState.update { it.copy(selectedGauge = style) }
        viewModelScope.launch { repository.saveSelectedGauge(style) }
    }

    fun toggleOnixColorScheme() {
        val next = if (_uiState.value.onixColorScheme == OnixColorScheme.ICE_BLUE) {
            OnixColorScheme.CLASSIC_AMBER
        } else {
            OnixColorScheme.ICE_BLUE
        }
        _uiState.update { it.copy(onixColorScheme = next) }
        viewModelScope.launch { repository.saveOnixColorScheme(next) }
    }

    fun toggleHudMirror() {
        _uiState.update { it.copy(isHudMirrored = !it.isHudMirrored) }
    }

    fun cycleSpeedLimit() {
        val next = _uiState.value.speedLimit.next()
        _uiState.update { it.copy(speedLimit = next) }
        viewModelScope.launch { repository.saveSpeedLimit(next) }
    }

    fun setSpeedLimit(limit: SpeedLimitOption) {
        _uiState.update { it.copy(speedLimit = limit) }
        viewModelScope.launch { repository.saveSpeedLimit(limit) }
    }

    fun toggleAlertSound() {
        val next = !_uiState.value.soundAlertEnabled
        _uiState.update { it.copy(soundAlertEnabled = next) }
        viewModelScope.launch { repository.saveAlertSoundEnabled(next) }
    }

    fun toggleEngineSound() {
        val next = !_uiState.value.engineSoundEnabled
        _uiState.update { it.copy(engineSoundEnabled = next) }
        if (next) {
            engineSynth.start()
        } else {
            engineSynth.stop()
        }
    }

    fun cycleEngineProfile() {
        val values = EngineSoundProfile.entries
        val next = values[(_uiState.value.engineSoundProfile.ordinal + 1) % values.size]
        _uiState.update { it.copy(engineSoundProfile = next) }
        viewModelScope.launch { repository.saveEngineSoundProfile(next) }
    }

    fun resetTrip() {
        _uiState.update {
            it.copy(
                tripDistanceKm = 0f,
                maxSpeedTripKmh = 0f,
                dragPhase = if (it.speedKmh < 1.5f) DragTimerPhase.ARMED else DragTimerPhase.IDLE,
                dragCurrentSec = 0f,
                dragLastSec = null,
                trackPoints = emptyList()
            )
        }
    }

    fun toggleShowMediaPlayer() {
        val next = !_uiState.value.showMediaPlayer
        _uiState.update { it.copy(showMediaPlayer = next) }
        viewModelScope.launch { repository.saveShowMediaPlayer(next) }
    }

    fun setDefaultMusicPlayerPackage(packageName: String?) {
        val cleanPkg = packageName?.takeIf { it.isNotBlank() }
        _uiState.update { it.copy(defaultMusicPlayerPackage = cleanPkg) }
        MediaControlManager.setDefaultPlayer(getApplication(), cleanPkg)
        viewModelScope.launch { repository.saveDefaultMusicPlayerPackage(cleanPkg) }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        event ?: return
        if (event.sensor.type == Sensor.TYPE_LINEAR_ACCELERATION) {
            // Convert m/s^2 to G; clamp noise floor
            val gx = (event.values[0] / 9.80665f).let { if (abs(it) < 0.04f) 0f else it }
            val gy = (event.values[1] / 9.80665f).let { if (abs(it) < 0.04f) 0f else it }
            val gz = (event.values[2] / 9.80665f).let { if (abs(it) < 0.04f) 0f else it }
            latestAccelLatG = gx.coerceIn(-1.5f, 1.5f)
            // Phone mounted upright or flat on dashboard
            latestAccelLonG = (-gz + gy * 0.3f).coerceIn(-1.5f, 1.5f)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    override fun onCleared() {
        super.onCleared()
        stopGpsUpdates()
        sensorManager.unregisterListener(this)
        engineSynth.stop()
        toneGenerator?.release()
        toneGenerator = null
        // Save final ODO safely
        val finalOdo = _uiState.value.odometerKm
        kotlinx.coroutines.runBlocking {
            try {
                repository.saveOdometer(finalOdo)
            } catch (_: Exception) {
            }
        }
    }
}
