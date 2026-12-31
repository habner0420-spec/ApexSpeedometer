package com.apexspeed.hud.dashcam

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class DashcamLayoutMode(val label: String, val shortLabel: String) {
    SPEEDOMETER_ONLY("Só Velocímetro", "VEL"),
    SPEEDOMETER_WITH_MINI_CAM("Velocímetro + Mini Câmera", "PiP"),
    SPLIT_SCREEN("Tela Dividida 50/50", "50/50"),
    CAMERA_WITH_MINI_SPEEDO("Câmera + Mini Velocímetro", "CAM");

    fun next(): DashcamLayoutMode {
        val values = entries
        return values[(ordinal + 1) % values.size]
    }

    fun usesCameraPreview(): Boolean = this != SPEEDOMETER_ONLY

    fun swappedPipMode(): DashcamLayoutMode = when (this) {
        SPEEDOMETER_WITH_MINI_CAM -> CAMERA_WITH_MINI_SPEEDO
        CAMERA_WITH_MINI_SPEEDO -> SPEEDOMETER_WITH_MINI_CAM
        else -> CAMERA_WITH_MINI_SPEEDO
    }
}

enum class FloatingWindowSize(
    val shortLabel: String,
    val width: Dp,
    val height: Dp
) {
    SMALL("P", 130.dp, 85.dp),
    MEDIUM("M", 190.dp, 120.dp),
    LARGE("G", 260.dp, 165.dp);

    fun next(): FloatingWindowSize {
        val values = entries
        return values[(ordinal + 1) % values.size]
    }
}

enum class DashcamResolution(val label: String) {
    HD_720P("720p"),
    FHD_1080P("1080p")
}

enum class DashcamSplitMode(val label: String, val durationMs: Long?) {
    CONTINUOUS("Contínuo", null),
    FIVE_MINUTES("A cada 5 min", 5L * 60L * 1000L)
}

enum class SpeedoScaleOption(val label: String, val scale: Float) {
    SCALE_100("100%", 1.00f),
    SCALE_85("85%", 0.85f),
    SCALE_70("70%", 0.70f);

    fun next(): SpeedoScaleOption {
        val values = entries
        return values[(ordinal + 1) % values.size]
    }
}

data class DashcamUiState(
    val isServiceRunning: Boolean = false,
    val isCameraReady: Boolean = false,
    val isRecording: Boolean = false,
    val isPreviewRequested: Boolean = false,
    val elapsedSeconds: Long = 0L,
    val currentSegmentIndex: Int = 1,
    val resolution: DashcamResolution = DashcamResolution.HD_720P,
    val audioEnabled: Boolean = true,
    val splitMode: DashcamSplitMode = DashcamSplitMode.FIVE_MINUTES,
    val layoutMode: DashcamLayoutMode = DashcamLayoutMode.SPEEDOMETER_ONLY,
    val floatingSize: FloatingWindowSize = FloatingWindowSize.MEDIUM,
    val speedoScale: SpeedoScaleOption = SpeedoScaleOption.SCALE_100,
    val lastSavedFileName: String? = null,
    val errorMessage: String? = null,
    val showSettingsSheet: Boolean = false
) {
    val formattedElapsed: String
        get() {
            val h = elapsedSeconds / 3600
            val m = (elapsedSeconds % 3600) / 60
            val s = elapsedSeconds % 60
            return if (h > 0) {
                String.format(java.util.Locale.US, "%d:%02d:%02d", h, m, s)
            } else {
                String.format(java.util.Locale.US, "%02d:%02d", m, s)
            }
        }
}
