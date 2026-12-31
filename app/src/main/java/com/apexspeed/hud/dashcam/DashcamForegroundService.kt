package com.apexspeed.hud.dashcam

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Environment
import android.os.SystemClock
import android.provider.MediaStore
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.apexspeed.hud.MainActivity
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Dedicated foreground LifecycleService owning CameraX Preview + VideoCapture.
 *
 * ZERO-CUT GUARANTEE:
 * - Both Preview and VideoCapture are bound EXCLUSIVELY to this service's Lifecycle.
 * - Changing layout, resizing, hiding the camera preview, rotating, or turning off the screen
 *   only updates Preview.setSurfaceProvider(...) (or null) — never calling unbindAll()!
 * - Recording continues smoothly until explicitly stopped by the user or notification button.
 */
class DashcamForegroundService : LifecycleService() {

    companion object {
        private const val CHANNEL_ID = "apexspeed_dashcam_channel"
        private const val NOTIFICATION_ID = 4201
        private const val FOLDER_RELATIVE_PATH = "Movies/VelocimetroDashcam"
    }

    private var cameraProvider: ProcessCameraProvider? = null
    private var previewUseCase: Preview? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var boundResolution: DashcamResolution? = null
    private var activeRecording: Recording? = null

    private var timerJob: Job? = null
    private var recordingStartElapsedMs: Long = 0L
    private var currentSegmentStartElapsedMs: Long = 0L
    private var pendingRecordAfterBind = false
    private var isRestartingForSplit = false
    private var currentFileDisplayName: String? = null
    private var notificationManager: NotificationManager? = null
    private var lastAttachedSurfaceProvider: Preview.SurfaceProvider? = null

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        createNotificationChannel()

        DashcamController.updateState {
            it.copy(isServiceRunning = true, errorMessage = null)
        }

        // Attach/detach Preview SurfaceProvider dynamically without ever touching VideoCapture
        DashcamController.registerSurfaceListener { provider ->
            ContextCompat.getMainExecutor(this).execute {
                applySurfaceProvider(provider)
            }
        }
    }

    private fun applySurfaceProvider(provider: Preview.SurfaceProvider?) {
        val useCase = previewUseCase ?: return
        if (lastAttachedSurfaceProvider === provider) return
        lastAttachedSurfaceProvider = provider
        useCase.setSurfaceProvider(provider)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        val action = intent?.action ?: return START_STICKY

        when (action) {
            DashcamController.ACTION_START_PREVIEW -> {
                if (!hasCameraPermission()) {
                    DashcamController.updateState {
                        it.copy(errorMessage = "Permissão de câmera necessária.")
                    }
                    stopSelfSafely()
                    return START_NOT_STICKY
                }
                promoteToForeground(isRecording = DashcamController.state.value.isRecording)
                ensureCameraBound()
            }

            DashcamController.ACTION_START_RECORDING -> {
                if (!hasCameraPermission()) {
                    DashcamController.updateState {
                        it.copy(errorMessage = "Conceda permissão de câmera para gravar.")
                    }
                    stopSelfSafely()
                    return START_NOT_STICKY
                }
                promoteToForeground(isRecording = true)
                if (videoCapture != null && activeRecording == null) {
                    startNewRecordingSegment(resetTotalTimer = true)
                } else {
                    pendingRecordAfterBind = true
                    ensureCameraBound()
                }
            }

            DashcamController.ACTION_STOP_RECORDING -> {
                stopRecordingCompletely()
            }

            DashcamController.ACTION_STOP_PREVIEW -> {
                if (activeRecording == null) {
                    detachAndShutdown()
                }
            }

            DashcamController.ACTION_UPDATE_CONFIG -> {
                // Only rebind camera resolution when not actively recording to avoid cutting video
                val desired = DashcamController.state.value.resolution
                if (activeRecording == null && boundResolution != desired && cameraProvider != null) {
                    bindCameraUseCases(cameraProvider!!, desired)
                }
            }
        }

        return START_STICKY
    }

    private fun hasCameraPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun hasAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun promoteToForeground(isRecording: Boolean) {
        val state = DashcamController.state.value
        val notification = buildNotification(
            isRecording = isRecording,
            elapsed = state.formattedElapsed
        )

        val includeMic = isRecording && state.audioEnabled && hasAudioPermission()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            var serviceType = ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
            if (includeMic) {
                serviceType = serviceType or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            }
            startForeground(NOTIFICATION_ID, notification, serviceType)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun ensureCameraBound() {
        val desiredRes = DashcamController.state.value.resolution
        val existingProvider = cameraProvider
        if (existingProvider != null && videoCapture != null && boundResolution == desiredRes) {
            // Already bound: attach SurfaceProvider only if it actually changed
            applySurfaceProvider(DashcamController.getCurrentSurfaceProvider())
            DashcamController.updateState { it.copy(isCameraReady = true) }
            if (pendingRecordAfterBind && activeRecording == null) {
                pendingRecordAfterBind = false
                startNewRecordingSegment(resetTotalTimer = true)
            }
            return
        }

        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            try {
                val provider = future.get()
                cameraProvider = provider
                bindCameraUseCases(provider, desiredRes)
            } catch (e: Exception) {
                DashcamController.updateState {
                    it.copy(
                        isCameraReady = false,
                        errorMessage = "Erro ao iniciar câmera: ${e.localizedMessage ?: "desconhecido"}"
                    )
                }
                if (activeRecording == null) stopSelfSafely()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun bindCameraUseCases(provider: ProcessCameraProvider, resolution: DashcamResolution) {
        try {
            val quality = when (resolution) {
                DashcamResolution.HD_720P -> Quality.HD
                DashcamResolution.FHD_1080P -> Quality.FHD
            }
            val qualitySelector = QualitySelector.from(
                quality,
                FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)
            )

            val recorder = Recorder.Builder()
                .setQualitySelector(qualitySelector)
                .build()

            val currentProvider = DashcamController.getCurrentSurfaceProvider()
            val newPreview = Preview.Builder().build()
            val newVideoCapture = VideoCapture.withOutput(recorder)

            val selector = when {
                provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
                provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                else -> throw IllegalStateException("Nenhuma câmera disponível neste dispositivo.")
            }

            // Rebinding ONLY happens here inside Service when initially binding or changing idle resolution
            provider.unbindAll()
            provider.bindToLifecycle(this, selector, newPreview, newVideoCapture)

            previewUseCase = newPreview
            videoCapture = newVideoCapture
            boundResolution = resolution
            lastAttachedSurfaceProvider = null
            applySurfaceProvider(currentProvider ?: DashcamController.getCurrentSurfaceProvider())

            DashcamController.updateState {
                it.copy(isCameraReady = true, errorMessage = null)
            }

            if (pendingRecordAfterBind && activeRecording == null) {
                pendingRecordAfterBind = false
                startNewRecordingSegment(resetTotalTimer = true)
            }
        } catch (e: Exception) {
            pendingRecordAfterBind = false
            DashcamController.updateState {
                it.copy(
                    isCameraReady = false,
                    errorMessage = "Falha no bind da câmera: ${e.localizedMessage ?: "erro"}"
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun startNewRecordingSegment(resetTotalTimer: Boolean) {
        val capture = videoCapture ?: run {
            pendingRecordAfterBind = true
            ensureCameraBound()
            return
        }

        val state = DashcamController.state.value
        val timestamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(Date())
        val displayName = "REC_$timestamp.mp4"
        currentFileDisplayName = displayName

        val enableAudio = state.audioEnabled && hasAudioPermission()
        val mainExecutor = ContextCompat.getMainExecutor(this)

        val pendingRecording = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, FOLDER_RELATIVE_PATH)
            }
            val options = MediaStoreOutputOptions.Builder(
                contentResolver,
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            )
                .setContentValues(contentValues)
                .build()
            capture.output.prepareRecording(this, options)
        } else {
            val moviesDir = File(
                getExternalFilesDir(Environment.DIRECTORY_MOVIES),
                "VelocimetroDashcam"
            ).apply { mkdirs() }
            val file = File(moviesDir, displayName)
            val options = FileOutputOptions.Builder(file).build()
            capture.output.prepareRecording(this, options)
        }

        if (enableAudio) {
            pendingRecording.withAudioEnabled()
        }

        val now = SystemClock.elapsedRealtime()
        if (resetTotalTimer) {
            recordingStartElapsedMs = now
        }
        currentSegmentStartElapsedMs = now

        activeRecording = pendingRecording.start(mainExecutor) { event ->
            when (event) {
                is VideoRecordEvent.Start -> {
                    DashcamController.updateState {
                        it.copy(
                            isRecording = true,
                            errorMessage = null,
                            currentSegmentIndex = if (resetTotalTimer) 1 else it.currentSegmentIndex
                        )
                    }
                    startElapsedTimerLoop()
                    updateNotification(isRecording = true, elapsed = DashcamController.state.value.formattedElapsed)
                }

                is VideoRecordEvent.Finalize -> {
                    val savedName = currentFileDisplayName
                    activeRecording = null

                    if (event.hasError()) {
                        if (!isRestartingForSplit) {
                            DashcamController.updateState {
                                it.copy(
                                    isRecording = false,
                                    errorMessage = "Erro ao salvar vídeo (cód. ${event.error})"
                                )
                            }
                            stopTimer()
                            updateNotification(isRecording = false, elapsed = "00:00")
                        }
                    } else {
                        DashcamController.updateState {
                            it.copy(lastSavedFileName = savedName)
                        }
                    }

                    if (isRestartingForSplit) {
                        isRestartingForSplit = false
                        DashcamController.updateState {
                            it.copy(currentSegmentIndex = it.currentSegmentIndex + 1)
                        }
                        // Immediately launch next segment seamlessly
                        startNewRecordingSegment(resetTotalTimer = false)
                    } else {
                        DashcamController.updateState {
                            it.copy(isRecording = false, elapsedSeconds = 0L, currentSegmentIndex = 1)
                        }
                        stopTimer()
                        if (!DashcamController.state.value.isPreviewRequested) {
                            detachAndShutdown()
                        } else {
                            // Keep camera preview alive without microphone FGS type
                            promoteToForeground(isRecording = false)
                        }
                    }
                }
            }
        }
    }

    private fun startElapsedTimerLoop() {
        timerJob?.cancel()
        timerJob = lifecycleScope.launch {
            while (isActive) {
                val now = SystemClock.elapsedRealtime()
                val totalSec = ((now - recordingStartElapsedMs) / 1000L).coerceAtLeast(0L)
                DashcamController.updateState { it.copy(elapsedSeconds = totalSec) }

                val formatted = DashcamController.state.value.formattedElapsed
                updateNotification(isRecording = true, elapsed = formatted)

                // Check 5-minute auto-split threshold
                val splitMs = DashcamController.state.value.splitMode.durationMs
                if (splitMs != null && activeRecording != null && !isRestartingForSplit) {
                    if (now - currentSegmentStartElapsedMs >= splitMs) {
                        isRestartingForSplit = true
                        activeRecording?.stop()
                    }
                }
                delay(1000L)
            }
        }
    }

    private fun stopTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    private fun stopRecordingCompletely() {
        pendingRecordAfterBind = false
        isRestartingForSplit = false
        val rec = activeRecording
        if (rec != null) {
            rec.stop()
        } else {
            DashcamController.updateState {
                it.copy(isRecording = false, elapsedSeconds = 0L, currentSegmentIndex = 1)
            }
            stopTimer()
            if (!DashcamController.state.value.isPreviewRequested) {
                detachAndShutdown()
            } else {
                promoteToForeground(isRecording = false)
            }
        }
    }

    private fun detachAndShutdown() {
        stopTimer()
        previewUseCase?.setSurfaceProvider(null)
        lastAttachedSurfaceProvider = null
        try {
            cameraProvider?.unbindAll()
        } catch (_: Exception) {
        }
        previewUseCase = null
        videoCapture = null
        boundResolution = null
        DashcamController.updateState {
            it.copy(
                isCameraReady = false,
                isRecording = false,
                isServiceRunning = false,
                elapsedSeconds = 0L
            )
        }
        stopSelfSafely()
    }

    private fun stopSelfSafely() {
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Dashcam em Segundo Plano",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Mantém a gravação da dashcam ativa mesmo em segundo plano"
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
        }
        notificationManager?.createNotificationChannel(channel)
    }

    private fun buildNotification(isRecording: Boolean, elapsed: String): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, DashcamForegroundService::class.java).apply {
            action = DashcamController.ACTION_STOP_RECORDING
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isRecording) "● REC  $elapsed — ApexSpeed Dashcam" else "ApexSpeed Dashcam Pronta"
        val subtitle = if (isRecording) {
            "Gravando em Movies/VelocimetroDashcam (${DashcamController.state.value.resolution.label})"
        } else {
            "Câmera em espera para gravação instantânea"
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.presence_video_online)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setContentIntent(openPendingIntent)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        if (isRecording) {
            builder.addAction(
                android.R.drawable.ic_media_pause,
                "Parar Gravação",
                stopPendingIntent
            )
        }

        return builder.build()
    }

    private fun updateNotification(isRecording: Boolean, elapsed: String) {
        notificationManager?.notify(NOTIFICATION_ID, buildNotification(isRecording, elapsed))
    }

    override fun onDestroy() {
        DashcamController.registerSurfaceListener(null)
        stopTimer()
        try {
            activeRecording?.stop()
        } catch (_: Exception) {
        }
        activeRecording = null
        previewUseCase?.setSurfaceProvider(null)
        lastAttachedSurfaceProvider = null
        try {
            cameraProvider?.unbindAll()
        } catch (_: Exception) {
        }
        DashcamController.updateState {
            it.copy(
                isServiceRunning = false,
                isCameraReady = false,
                isRecording = false,
                elapsedSeconds = 0L
            )
        }
        super.onDestroy()
    }
}
