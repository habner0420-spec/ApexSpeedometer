package com.apexspeed.hud.media

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Central real-time media controller backed by MediaSessionManager + SpeedoMediaListenerService,
 * with automatic fallback to AudioManager.dispatchMediaKeyEvent when notification listener
 * permission has not been granted yet.
 */
object MediaControlManager {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(MediaPlayerUiState())
    val state: StateFlow<MediaPlayerUiState> = _state.asStateFlow()

    private var appContext: Context? = null
    private var mediaSessionManager: MediaSessionManager? = null
    private var isSessionListenerRegistered = false

    private var trackedControllers: List<MediaController> = emptyList()
    private val controllerCallbacks = mutableMapOf<MediaController, MediaController.Callback>()
    private var activeController: MediaController? = null
    private var artLoadJob: Job? = null

    private val knownMusicKeywords = listOf(
        "aura", "spotify", "music", "deezer", "tidal", "soundcloud",
        "poweramp", "musicolet", "pandora", "audiomack", "amazon.mp3",
        "apple.android.music", "vlc", "aimp", "pulsar", "retro", "oto",
        "neutron", "blackplayer", "foobar", "ytmusic", "youtube.music", "radio"
    )

    private val activeSessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        val ctx = appContext ?: return@OnActiveSessionsChangedListener
        handleControllersChanged(ctx, controllers.orEmpty())
    }

    fun initialize(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        mediaSessionManager = ctx.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
        refreshState(ctx)
    }

    fun onListenerConnected(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        mediaSessionManager = ctx.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
        mainHandler.post { refreshState(ctx) }
    }

    fun onListenerDisconnected(context: Context) {
        val ctx = context.applicationContext
        mainHandler.post {
            unregisterSessionListener()
            clearTrackedControllers()
            val granted = isNotificationListenerEnabled(ctx)
            _state.update {
                it.copy(
                    hasNotificationListenerPermission = granted,
                    hasActiveSession = false,
                    isPlaying = false,
                    title = null,
                    artist = null,
                    albumArt = null,
                    activePackageName = null,
                    activeAppLabel = null
                )
            }
        }
    }

    fun setDefaultPlayer(context: Context, packageName: String?) {
        val ctx = context.applicationContext
        val cleanPkg = packageName?.takeIf { it.isNotBlank() }
        val label = if (cleanPkg != null) {
            resolveShortAppLabel(ctx, cleanPkg)
        } else {
            findAuraApp(ctx)?.let { formatShortLabel(it.label) } ?: "AURA"
        }
        _state.update {
            it.copy(
                defaultPlayerPackage = cleanPkg,
                defaultPlayerLabel = label
            )
        }
    }

    fun refreshState(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        if (mediaSessionManager == null) {
            mediaSessionManager = ctx.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
        }

        val granted = isNotificationListenerEnabled(ctx)
        val currentDefaultLabel = _state.value.defaultPlayerLabel
        val resolvedDefaultLabel = if (currentDefaultLabel.isNullOrBlank()) {
            val savedPkg = _state.value.defaultPlayerPackage
            if (!savedPkg.isNullOrBlank()) {
                resolveShortAppLabel(ctx, savedPkg)
            } else {
                findAuraApp(ctx)?.let { formatShortLabel(it.label) } ?: "AURA"
            }
        } else {
            currentDefaultLabel
        }

        _state.update {
            it.copy(
                hasNotificationListenerPermission = granted,
                defaultPlayerLabel = resolvedDefaultLabel
            )
        }

        if (!granted) {
            unregisterSessionListener()
            clearTrackedControllers()
            _state.update {
                it.copy(
                    hasActiveSession = false,
                    activePackageName = null,
                    activeAppLabel = null,
                    title = null,
                    artist = null,
                    albumArt = null,
                    isPlaying = false
                )
            }
            return
        }

        val manager = mediaSessionManager ?: return
        val component = ComponentName(ctx, SpeedoMediaListenerService::class.java)

        try {
            if (!isSessionListenerRegistered) {
                manager.addOnActiveSessionsChangedListener(activeSessionsListener, component, mainHandler)
                isSessionListenerRegistered = true
            }
            val controllers = manager.getActiveSessions(component)
            handleControllersChanged(ctx, controllers)
        } catch (_: SecurityException) {
            isSessionListenerRegistered = false
            clearTrackedControllers()
            _state.update { it.copy(hasNotificationListenerPermission = false) }
        } catch (_: Exception) {
        }
    }

    fun isNotificationListenerEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false

        val expectedFlat = ComponentName(context, SpeedoMediaListenerService::class.java).flattenToString()
        val expectedShort = ComponentName(context, SpeedoMediaListenerService::class.java).flattenToShortString()
        return enabled.split(':').any { entry ->
            entry.equals(expectedFlat, ignoreCase = true) ||
                entry.equals(expectedShort, ignoreCase = true) ||
                (entry.contains(context.packageName, ignoreCase = true) &&
                    entry.contains(SpeedoMediaListenerService::class.java.simpleName, ignoreCase = true))
        }
    }

    fun openNotificationListenerSettings(context: Context) {
        try {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }

    fun playPause(context: Context) {
        val controller = activeController
        if (controller != null) {
            try {
                val pbState = controller.playbackState?.state
                val playingNow = pbState == PlaybackState.STATE_PLAYING || pbState == PlaybackState.STATE_BUFFERING
                if (playingNow) {
                    controller.transportControls.pause()
                } else {
                    controller.transportControls.play()
                }
                return
            } catch (_: Exception) {
            }
        }
        dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        // Optimistic toggle in fallback mode so UI stays responsive
        if (!_state.value.hasActiveSession) {
            _state.update { it.copy(isPlaying = !it.isPlaying) }
        }
    }

    fun skipNext(context: Context) {
        val controller = activeController
        if (controller != null) {
            try {
                controller.transportControls.skipToNext()
                return
            } catch (_: Exception) {
            }
        }
        dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_NEXT)
    }

    fun skipPrevious(context: Context) {
        val controller = activeController
        if (controller != null) {
            try {
                controller.transportControls.skipToPrevious()
                return
            } catch (_: Exception) {
            }
        }
        dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
    }

    /**
     * Opens the currently active media player (via sessionActivity with launch intent fallback),
     * or if no media session is active, opens the user's saved default player or auto-discovers
     * any installed app whose name contains "AURA" (case-insensitive).
     */
    fun openCurrentOrDefaultPlayer(context: Context): Boolean {
        val controller = activeController
        if (controller != null) {
            // 1. Prefer official MediaSession sessionActivity PendingIntent
            val sessionPendingIntent = controller.sessionActivity
            if (sessionPendingIntent != null) {
                try {
                    sessionPendingIntent.send()
                    return true
                } catch (_: PendingIntent.CanceledException) {
                } catch (_: Exception) {
                }
            }
            // 2. Fallback to PackageManager launch intent for controller.packageName
            if (launchPackage(context, controller.packageName)) {
                return true
            }
        }

        // 3. If user configured a specific default player, open it
        val savedDefault = _state.value.defaultPlayerPackage
        if (!savedDefault.isNullOrBlank() && launchPackage(context, savedDefault)) {
            return true
        }

        // 4. Auto-locate installed app whose name (or package) contains "AURA" (case-insensitive)
        val auraApp = findAuraApp(context)
        if (auraApp != null && launchPackage(context, auraApp.packageName)) {
            return true
        }

        // 5. Fallback to any installed common music player or Android's APP_MUSIC selector
        val suggested = listInstalledPlayerApps(context).firstOrNull { it.isSuggestedMusicApp }
        if (suggested != null && launchPackage(context, suggested.packageName)) {
            return true
        }

        return try {
            val musicIntent = Intent.makeMainSelectorActivity(
                Intent.ACTION_MAIN,
                Intent.CATEGORY_APP_MUSIC
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(musicIntent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun listInstalledPlayerApps(context: Context): List<InstalledPlayerApp> {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = queryActivitiesCompat(pm, mainIntent)
        val ownPackage = context.packageName

        val seen = HashSet<String>()
        val apps = mutableListOf<InstalledPlayerApp>()

        for (info in resolved) {
            val pkg = info.activityInfo?.packageName ?: continue
            if (pkg == ownPackage || !seen.add(pkg)) continue
            val label = info.loadLabel(pm)?.toString()?.trim().takeUnless { it.isNullOrBlank() } ?: pkg
            val lowerLabel = label.lowercase()
            val lowerPkg = pkg.lowercase()
            val isMusic = knownMusicKeywords.any { kw ->
                lowerLabel.contains(kw) || lowerPkg.contains(kw)
            }
            apps += InstalledPlayerApp(
                packageName = pkg,
                label = label,
                isSuggestedMusicApp = isMusic
            )
        }

        return apps.sortedWith(
            compareByDescending<InstalledPlayerApp> { it.label.contains("aura", ignoreCase = true) || it.packageName.contains("aura", ignoreCase = true) }
                .thenByDescending { it.isSuggestedMusicApp }
                .thenBy { it.label.lowercase() }
        )
    }

    private fun findAuraApp(context: Context): InstalledPlayerApp? {
        val all = listInstalledPlayerApps(context)
        return all.firstOrNull { it.label.equals("aura", ignoreCase = true) }
            ?: all.firstOrNull { it.label.contains("aura", ignoreCase = true) }
            ?: all.firstOrNull { it.packageName.contains("aura", ignoreCase = true) }
    }

    private fun launchPackage(context: Context, packageName: String): Boolean {
        return try {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                context.startActivity(launchIntent)
                true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun dispatchMediaKey(context: Context, keyCode: Int) {
        try {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            val now = SystemClock.uptimeMillis()
            audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
            audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
        } catch (_: Exception) {
        }
    }

    private fun unregisterSessionListener() {
        if (isSessionListenerRegistered) {
            try {
                mediaSessionManager?.removeOnActiveSessionsChangedListener(activeSessionsListener)
            } catch (_: Exception) {
            }
            isSessionListenerRegistered = false
        }
    }

    private fun clearTrackedControllers() {
        controllerCallbacks.forEach { (controller, callback) ->
            try {
                controller.unregisterCallback(callback)
            } catch (_: Exception) {
            }
        }
        controllerCallbacks.clear()
        trackedControllers = emptyList()
        activeController = null
    }

    private fun handleControllersChanged(context: Context, controllers: List<MediaController>) {
        clearTrackedControllers()
        val filtered = controllers.filter { it.packageName != context.packageName }
        trackedControllers = filtered

        for (controller in filtered) {
            val cb = object : MediaController.Callback() {
                override fun onMetadataChanged(metadata: MediaMetadata?) {
                    if (controller == activeController || activeController == null) {
                        activeController = controller
                        publishControllerState(context, controller)
                    }
                }

                override fun onPlaybackStateChanged(state: PlaybackState?) {
                    val isNowPlaying = state?.state == PlaybackState.STATE_PLAYING ||
                        state?.state == PlaybackState.STATE_BUFFERING
                    if (isNowPlaying || controller == activeController) {
                        activeController = controller
                        publishControllerState(context, controller)
                    }
                }

                override fun onSessionDestroyed() {
                    val remaining = trackedControllers.filter { it != controller }
                    handleControllersChanged(context, remaining)
                }
            }
            try {
                controller.registerCallback(cb, mainHandler)
                controllerCallbacks[controller] = cb
            } catch (_: Exception) {
            }
        }

        val chosen = pickPrimaryController(filtered)
        activeController = chosen
        publishControllerState(context, chosen)
    }

    private fun pickPrimaryController(controllers: List<MediaController>): MediaController? {
        if (controllers.isEmpty()) return null
        return controllers.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: controllers.firstOrNull {
                val st = it.playbackState?.state
                st == PlaybackState.STATE_BUFFERING || st == PlaybackState.STATE_CONNECTING
            }
            ?: controllers.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PAUSED }
            ?: controllers.firstOrNull {
                !it.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE).isNullOrBlank()
            }
            ?: controllers.first()
    }

    private fun publishControllerState(context: Context, controller: MediaController?) {
        artLoadJob?.cancel()
        if (controller == null) {
            _state.update {
                it.copy(
                    hasActiveSession = false,
                    isPlaying = false,
                    title = null,
                    artist = null,
                    albumArt = null,
                    activePackageName = null,
                    activeAppLabel = null
                )
            }
            return
        }

        val metadata = controller.metadata
        val playbackState = controller.playbackState
        val isPlaying = playbackState?.state == PlaybackState.STATE_PLAYING ||
            playbackState?.state == PlaybackState.STATE_BUFFERING

        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?.takeIf { it.isNotBlank() }
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)?.takeIf { it.isNotBlank() }

        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?.takeIf { it.isNotBlank() }
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)?.takeIf { it.isNotBlank() }
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)?.takeIf { it.isNotBlank() }

        val inlineBitmap = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)

        val pkg = controller.packageName
        val appLabel = resolveShortAppLabel(context, pkg)

        _state.update {
            it.copy(
                hasActiveSession = true,
                isPlaying = isPlaying,
                title = title,
                artist = artist,
                albumArt = inlineBitmap,
                activePackageName = pkg,
                activeAppLabel = appLabel
            )
        }

        // If player supplied a local content:// URI for album art instead of an inline Bitmap
        if (inlineBitmap == null && metadata != null) {
            val artUriStr = metadata.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
                ?: metadata.getString(MediaMetadata.METADATA_KEY_ART_URI)
                ?: metadata.getString(MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI)
            if (!artUriStr.isNullOrBlank()) {
                val trackSignature = "$pkg|$title|$artUriStr"
                artLoadJob = ioScope.launch {
                    val decoded = decodeLocalArtUri(context, artUriStr)
                    if (decoded != null) {
                        mainHandler.post {
                            val current = _state.value
                            if ("${current.activePackageName}|${current.title}|$artUriStr" == trackSignature) {
                                _state.update { it.copy(albumArt = decoded) }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun decodeLocalArtUri(context: Context, uriString: String): Bitmap? {
        return try {
            val uri = Uri.parse(uriString)
            val scheme = uri.scheme?.lowercase()
            if (scheme != "content" && scheme != "file" && scheme != "android.resource") {
                return null
            }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            var sampleSize = 1
            while (bounds.outWidth / sampleSize > 256 || bounds.outHeight / sampleSize > 256) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun resolveShortAppLabel(context: Context, packageName: String): String {
        val rawLabel = try {
            val pm = context.packageManager
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            pm.getApplicationLabel(appInfo)?.toString()?.trim()
        } catch (_: Exception) {
            null
        }

        if (!rawLabel.isNullOrBlank()) {
            return formatShortLabel(rawLabel)
        }
        return packageName.substringAfterLast('.').take(10).uppercase()
    }

    private fun formatShortLabel(rawLabel: String): String {
        val lower = rawLabel.lowercase()
        return when {
            lower.contains("aura") -> "AURA"
            lower.contains("youtube music") || lower.contains("yt music") -> "YT MUSIC"
            lower.contains("spotify") -> "SPOTIFY"
            lower.contains("deezer") -> "DEEZER"
            lower.contains("apple music") -> "APPLE"
            lower.contains("amazon music") -> "AMAZON"
            lower.contains("soundcloud") -> "SOUNDCLOUD"
            lower.contains("poweramp") -> "POWERAMP"
            lower.contains("musicolet") -> "MUSICOLET"
            else -> rawLabel.trim().take(11).uppercase()
        }
    }

    private fun queryActivitiesCompat(pm: PackageManager, intent: Intent) =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
}
