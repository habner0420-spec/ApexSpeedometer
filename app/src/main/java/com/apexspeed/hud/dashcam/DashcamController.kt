package com.apexspeed.hud.dashcam

import android.content.Context
import android.content.Intent
import androidx.camera.core.Preview
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Lightweight bridge between Jetpack Compose UI and DashcamForegroundService.
 * CameraX Preview & VideoCapture live strictly inside DashcamForegroundService's Lifecycle;
 * the UI only registers/clears its SurfaceProvider without ever calling unbindAll().
 */
object DashcamController {

    const val ACTION_START_PREVIEW = "com.apexspeed.hud.dashcam.START_PREVIEW"
    const val ACTION_STOP_PREVIEW = "com.apexspeed.hud.dashcam.STOP_PREVIEW"
    const val ACTION_START_RECORDING = "com.apexspeed.hud.dashcam.START_RECORDING"
    const val ACTION_STOP_RECORDING = "com.apexspeed.hud.dashcam.STOP_RECORDING"
    const val ACTION_UPDATE_CONFIG = "com.apexspeed.hud.dashcam.UPDATE_CONFIG"

    private val _state = MutableStateFlow(DashcamUiState())
    val state: StateFlow<DashcamUiState> = _state.asStateFlow()

    @Volatile
    private var currentSurfaceProvider: Preview.SurfaceProvider? = null

    @Volatile
    private var onSurfaceProviderChanged: ((Preview.SurfaceProvider?) -> Unit)? = null

    internal fun registerSurfaceListener(listener: ((Preview.SurfaceProvider?) -> Unit)?) {
        onSurfaceProviderChanged = listener
        // Immediately push current surface provider if the UI mounted before the service finished starting
        if (listener != null && currentSurfaceProvider != null) {
            listener(currentSurfaceProvider)
        }
    }

    /**
     * Called by LiveCameraPreview when its PreviewView is created or updated.
     * Passing null detaches the preview surface without touching active recording.
     */
    fun setSurfaceProvider(provider: Preview.SurfaceProvider?) {
        if (currentSurfaceProvider === provider) return
        currentSurfaceProvider = provider
        onSurfaceProviderChanged?.invoke(provider)
    }

    /**
     * Safely detaches a SurfaceProvider ONLY if it is still the active provider.
     * Prevents an old layout's onDispose from blacking out a newly attached PreviewView.
     */
    fun clearSurfaceProvider(provider: Preview.SurfaceProvider) {
        if (currentSurfaceProvider === provider) {
            currentSurfaceProvider = null
            onSurfaceProviderChanged?.invoke(null)
        }
    }

    fun getCurrentSurfaceProvider(): Preview.SurfaceProvider? = currentSurfaceProvider

    fun startRecording(context: Context) {
        val intent = Intent(context.applicationContext, DashcamForegroundService::class.java).apply {
            action = ACTION_START_RECORDING
        }
        ContextCompat.startForegroundService(context.applicationContext, intent)
    }

    fun stopRecording(context: Context) {
        val intent = Intent(context.applicationContext, DashcamForegroundService::class.java).apply {
            action = ACTION_STOP_RECORDING
        }
        context.applicationContext.startService(intent)
    }

    fun ensurePreviewService(context: Context) {
        _state.update { it.copy(isPreviewRequested = true, errorMessage = null) }
        val intent = Intent(context.applicationContext, DashcamForegroundService::class.java).apply {
            action = ACTION_START_PREVIEW
        }
        ContextCompat.startForegroundService(context.applicationContext, intent)
    }

    fun releasePreviewIfIdle(context: Context) {
        _state.update { it.copy(isPreviewRequested = false) }
        if (!_state.value.isRecording && _state.value.isServiceRunning) {
            val intent = Intent(context.applicationContext, DashcamForegroundService::class.java).apply {
                action = ACTION_STOP_PREVIEW
            }
            context.applicationContext.startService(intent)
        }
    }

    fun setLayoutMode(mode: DashcamLayoutMode) {
        _state.update { it.copy(layoutMode = mode) }
    }

    fun cycleLayoutMode(): DashcamLayoutMode {
        val next = _state.value.layoutMode.next()
        _state.update { it.copy(layoutMode = next) }
        return next
    }

    fun swapPipMode() {
        _state.update { it.copy(layoutMode = it.layoutMode.swappedPipMode()) }
    }

    fun cycleFloatingSize() {
        _state.update { it.copy(floatingSize = it.floatingSize.next()) }
    }

    fun setSpeedoScale(scale: SpeedoScaleOption) {
        _state.update { it.copy(speedoScale = scale) }
    }

    fun setSettingsSheetVisible(visible: Boolean) {
        _state.update { it.copy(showSettingsSheet = visible) }
    }

    fun setResolution(context: Context, resolution: DashcamResolution) {
        _state.update { it.copy(resolution = resolution) }
        notifyConfigChanged(context)
    }

    fun setAudioEnabled(context: Context, enabled: Boolean) {
        _state.update { it.copy(audioEnabled = enabled) }
        notifyConfigChanged(context)
    }

    fun setSplitMode(context: Context, splitMode: DashcamSplitMode) {
        _state.update { it.copy(splitMode = splitMode) }
        notifyConfigChanged(context)
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    private fun notifyConfigChanged(context: Context) {
        if (_state.value.isServiceRunning) {
            val intent = Intent(context.applicationContext, DashcamForegroundService::class.java).apply {
                action = ACTION_UPDATE_CONFIG
            }
            context.applicationContext.startService(intent)
        }
    }

    internal fun updateState(transform: (DashcamUiState) -> DashcamUiState) {
        _state.update(transform)
    }
}
