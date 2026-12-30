package com.apexspeed.hud

import android.Manifest
import android.content.pm.PackageManager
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
import com.apexspeed.hud.engine.TelemetryViewModel
import com.apexspeed.hud.model.OperatingMode
import com.apexspeed.hud.ui.DashboardScreen
import com.apexspeed.hud.ui.theme.ApexSpeedTheme

class MainActivity : ComponentActivity() {

    private val viewModel: TelemetryViewModel by viewModels()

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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Keep screen permanently awake while driving
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge()
        enterImmersiveFullscreen()

        // Check existing location permission state immediately
        val hasFine = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.onLocationPermissionResult(hasFine || hasCoarse)

        setContent {
            ApexSpeedTheme {
                val uiState by viewModel.uiState.collectAsState()
                DashboardScreen(
                    state = uiState,
                    onRequestLocationPermission = { requestLocationPermissions() },
                    onSelectMode = { mode -> viewModel.setOperatingMode(mode) },
                    onThrottleChanged = { pressed -> viewModel.setThrottlePressed(pressed) },
                    onToggleAutoDemo = { viewModel.toggleAutoDemo() },
                    onSelectGauge = { style -> viewModel.selectGauge(style) },
                    onToggleOnixColor = { viewModel.toggleOnixColorScheme() },
                    onToggleHudMirror = { viewModel.toggleHudMirror() },
                    onCycleSpeedLimit = { viewModel.cycleSpeedLimit() },
                    onToggleAlertSound = { viewModel.toggleAlertSound() },
                    onToggleEngineSound = { viewModel.toggleEngineSound() },
                    onCycleEngineProfile = { viewModel.cycleEngineProfile() },
                    onResetTrip = { viewModel.resetTrip() }
                )
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            enterImmersiveFullscreen()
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
