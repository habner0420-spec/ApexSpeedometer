package com.apexspeed.hud.media

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Play-Protect-friendly automotive media controller powered by AudioManager:
 * - Dispatches standard hardware media key events (Play/Pause, Next, Previous) to whichever
 *   music player is active on the device (AURA, Spotify, YouTube Music, etc.)
 * - Monitors real-time media playback state via AudioManager.AudioPlaybackCallback (API 26+)
 * - Auto-discovers and launches AURA (or user's chosen default player) with 1 tap.
 */
object MediaControlManager {

    private val mainHandler = Handler(Looper.getMainLooper())

    private val _state = MutableStateFlow(MediaPlayerUiState())
    val state: StateFlow<MediaPlayerUiState> = _state.asStateFlow()

    private var audioManager: AudioManager? = null
    private var isPlaybackCallbackRegistered = false

    private val knownMusicKeywords = listOf(
        "aura", "spotify", "music", "deezer", "tidal", "soundcloud",
        "poweramp", "musicolet", "pandora", "audiomack", "amazon.mp3",
        "apple.android.music", "vlc", "aimp", "pulsar", "retro", "oto",
        "neutron", "blackplayer", "foobar", "ytmusic", "youtube.music", "radio"
    )

    private val playbackCallback = object : AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>?) {
            val manager = audioManager
            val hasMediaPlayback = configs.orEmpty().any { cfg ->
                val usage = cfg.audioAttributes.usage
                usage == AudioAttributes.USAGE_MEDIA || usage == AudioAttributes.USAGE_UNKNOWN
            }
            val playing = hasMediaPlayback || (manager?.isMusicActive == true)
            _state.update { it.copy(isPlaying = playing) }
        }
    }

    fun initialize(context: Context) {
        val ctx = context.applicationContext
        if (audioManager == null) {
            audioManager = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        }
        registerPlaybackCallbackIfNeeded()
        refreshState(ctx)
    }

    fun refreshState(context: Context) {
        val ctx = context.applicationContext
        val manager = audioManager ?: (ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager).also {
            audioManager = it
        }
        registerPlaybackCallbackIfNeeded()

        val savedPkg = _state.value.defaultPlayerPackage
        val resolvedLabel = when {
            !savedPkg.isNullOrBlank() -> resolveShortAppLabel(ctx, savedPkg)
            !_state.value.defaultPlayerLabel.isNullOrBlank() -> _state.value.defaultPlayerLabel
            else -> findAuraApp(ctx)?.let { formatShortLabel(it.label) } ?: "AURA"
        }

        val playingNow = manager?.isMusicActive == true
        _state.update {
            it.copy(
                isPlaying = playingNow,
                defaultPlayerLabel = resolvedLabel
            )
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

    fun playPause(context: Context) {
        dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        // Optimistic toggle followed by real AudioManager.isMusicActive sync
        _state.update { it.copy(isPlaying = !it.isPlaying) }
        schedulePlaybackStateSync(context.applicationContext)
    }

    fun skipNext(context: Context) {
        dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_NEXT)
        schedulePlaybackStateSync(context.applicationContext)
    }

    fun skipPrevious(context: Context) {
        dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        schedulePlaybackStateSync(context.applicationContext)
    }

    /**
     * Opens the user's configured default player, or automatically locates and opens
     * any installed app whose name/package contains "AURA" (case-insensitive),
     * falling back to common installed music players or Android's APP_MUSIC selector.
     */
    fun openCurrentOrDefaultPlayer(context: Context): Boolean {
        val savedDefault = _state.value.defaultPlayerPackage
        if (!savedDefault.isNullOrBlank() && launchPackage(context, savedDefault)) {
            return true
        }

        val auraApp = findAuraApp(context)
        if (auraApp != null && launchPackage(context, auraApp.packageName)) {
            return true
        }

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
            compareByDescending<InstalledPlayerApp> {
                it.label.contains("aura", ignoreCase = true) || it.packageName.contains("aura", ignoreCase = true)
            }
                .thenByDescending { it.isSuggestedMusicApp }
                .thenBy { it.label.lowercase() }
        )
    }

    private fun registerPlaybackCallbackIfNeeded() {
        val manager = audioManager ?: return
        if (!isPlaybackCallbackRegistered) {
            try {
                manager.registerAudioPlaybackCallback(playbackCallback, mainHandler)
                isPlaybackCallbackRegistered = true
            } catch (_: Exception) {
            }
        }
    }

    private fun schedulePlaybackStateSync(appContext: Context) {
        mainHandler.postDelayed({
            val manager = audioManager ?: (appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager)
            if (manager != null) {
                _state.update { it.copy(isPlaying = manager.isMusicActive) }
            }
        }, 350L)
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
            val manager = audioManager ?: (context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager) ?: return
            val now = SystemClock.uptimeMillis()
            manager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
            manager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
        } catch (_: Exception) {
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
