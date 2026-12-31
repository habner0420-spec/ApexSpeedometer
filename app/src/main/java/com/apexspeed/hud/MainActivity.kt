package com.apexspeed.hud

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.apexspeed.hud.dashcam.DashcamController
import com.apexspeed.hud.engine.TelemetryViewModel
import com.apexspeed.hud.media.MediaControlManager
import com.apexspeed.hud.model.OperatingMode
import com.apexspeed.hud.ui.DashboardScreen
import com.apexspeed.hud.ui.theme.ApexSpeedTheme

class MainActivity : ComponentActivity() {

    private val viewModel: TelemetryViewModel by viewModels()

    private var pendingDashcamAction: (() -> Unit)? = null

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val fineGranted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarseGranted = results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        val granted = fineGranted || coarseGranted
        viewModel.onLocationPermissionResult(granted)
        if (granted) {
            viewModel.setOperatingMode(OperatingMode.GPS)
        }
    }

    private val dashcamPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val cameraGranted = results[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (cameraGranted) {
            pendingDashcamAction?.invoke()
        } else {
            DashcamController.updateState {
                it.copy(errorMessage = "Permissão de câmera negada.")
            }
        }
        pendingDashcamAction = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Keep screen permanently awake while driving
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge()
        enterImmersiveFullscreen()

        // Initialize Automotive Media / AURA controller
        MediaControlManager.initialize(this)

        // Sync existing location permission immediately (starts directly in GPS mode)
        syncLocationPermissionState()

        setContent {
            ApexSpeedTheme {
                val uiState by viewModel.uiState.collectAsState()
                val dashcamState by DashcamController.state.collectAsState()
                val mediaState by MediaControlManager.state.collectAsState()

                DashboardScreen(
                    state = uiState,
                    dashcamState = dashcamState,
                    mediaState = mediaState,
                    onRequestLocationPermission = { requestLocationPermissions() },
                    onToggleSimulationMode = { enabled -> viewModel.setSimulationTestMode(enabled) },
                    onThrottleChanged = { pressed -> viewModel.setThrottlePressed(pressed) },
                    onToggleAutoDemo = { viewModel.toggleAutoDemo() },
                    onSelectGauge = { style -> viewModel.selectGauge(style) },
                    onToggleOnixColor = { viewModel.toggleOnixColorScheme() },
                    onToggleHudMirror = { viewModel.toggleHudMirror() },
                    onCycleSpeedLimit = { viewModel.cycleSpeedLimit() },
                    onToggleAlertSound = { viewModel.toggleAlertSound() },
                    onToggleEngineSound = { viewModel.toggleEngineSound() },
                    onCycleEngineProfile = { viewModel.cycleEngineProfile() },
                    onResetTrip = { viewModel.resetTrip() },
                    onUpdateFuelConfig = { kmPerL, pricePerL ->
                        viewModel.updateFuelConfig(kmPerL, pricePerL)
                    },
                    onToggleShowMediaPlayer = { viewModel.toggleShowMediaPlayer() },
                    onMediaPrevious = { MediaControlManager.skipPrevious(this) },
                    onMediaPlayPause = { MediaControlManager.playPause(this) },
                    onMediaNext = { MediaControlManager.skipNext(this) },
                    onOpenMusicPlayer = { MediaControlManager.openCurrentOrDefaultPlayer(this) },
                    onSelectDefaultMusicPlayer = { pkg -> viewModel.setDefaultMusicPlayerPackage(pkg) },
                    onToggleRecord = { handleToggleRecord() },
                    onCycleLayout = { handleCycleLayout() },
                    onSwapPipMode = { handleSwapPipMode() },
                    onCycleFloatingSize = { DashcamController.cycleFloatingSize() },
                    onSelectSpeedoScale = { scale -> DashcamController.setSpeedoScale(scale) },
                    onOpenDashcamSettings = { DashcamController.setSettingsSheetVisible(true) },
                    onDismissDashcamSettings = { DashcamController.setSettingsSheetVisible(false) },
                    onSelectDashcamResolution = { res -> DashcamController.setResolution(this, res) },
                    onToggleDashcamAudio = {
                        val next = !DashcamController.state.value.audioEnabled
                        DashcamController.setAudioEnabled(this, next)
                    },
                    onSelectDashcamSplitMode = { split -> DashcamController.setSplitMode(this, split) },
                    onClearDashcamError = { DashcamController.clearError() }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // If user returned to app while a camera layout is active and permission exists, resume preview
        if (DashcamController.state.value.layoutMode.usesCameraPreview() &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        ) {
            DashcamController.ensurePreviewService(this)
        }
    }

    override fun onResume() {
        super.onResume()
        MediaControlManager.refreshState(this)
        syncLocationPermissionState()
    }

    override fun onStop() {
        super.onStop()
        // Persist accumulated trip distance and ODO reliably when backgrounding app
        viewModel.persistTripNow()
        // Release idle preview if not recording; if recording, keep ForegroundService running undisturbed!
        if (!DashcamController.state.value.isRecording) {
            DashcamController.releasePreviewIfIdle(this)
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            enterImmersiveFullscreen()
        }
    }

    private fun syncLocationPermissionState() {
        val hasFine = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.onLocationPermissionResult(hasFine || hasCoarse)
    }

    private fun handleToggleRecord() {
        val current = DashcamController.state.value
        if (current.isRecording) {
            DashcamController.stopRecording(this)
        } else {
            runWithDashcamPermissions(includeAudio = current.audioEnabled) {
                DashcamController.startRecording(this)
            }
        }
    }

    private fun handleCycleLayout() {
        val nextLayout = DashcamController.state.value.layoutMode.next()
        if (nextLayout.usesCameraPreview()) {
            runWithDashcamPermissions(includeAudio = DashcamController.state.value.audioEnabled) {
                DashcamController.ensurePreviewService(this)
                DashcamController.setLayoutMode(nextLayout)
            }
        } else {
            DashcamController.setLayoutMode(nextLayout)
            if (!DashcamController.state.value.isRecording) {
                DashcamController.releasePreviewIfIdle(this)
            }
        }
    }

    private fun handleSwapPipMode() {
        val targetLayout = DashcamController.state.value.layoutMode.swappedPipMode()
        runWithDashcamPermissions(includeAudio = DashcamController.state.value.audioEnabled) {
            DashcamController.ensurePreviewService(this)
            DashcamController.setLayoutMode(targetLayout)
        }
    }

    private fun runWithDashcamPermissions(includeAudio: Boolean, onGranted: () -> Unit) {
        val missing = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            missing += Manifest.permission.CAMERA
        }
        if (includeAudio &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED
        ) {
            missing += Manifest.permission.RECORD_AUDIO
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            missing += Manifest.permission.POST_NOTIFICATIONS
        }

        if (missing.isEmpty()) {
            onGranted()
        } else {
            pendingDashcamAction = onGranted
            dashcamPermissionLauncher.launch(missing.toTypedArray())
        }
    }

    private fun enterImmersiveFullscreen() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun requestLocationPermissions() {
        locationPermissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }
}
