package com.apexspeed.hud.media

import android.graphics.Bitmap

data class InstalledPlayerApp(
    val packageName: String,
    val label: String,
    val isSuggestedMusicApp: Boolean = false
)

data class MediaPlayerUiState(
    val title: String? = null,
    val artist: String? = null,
    val albumArt: Bitmap? = null,
    val isPlaying: Boolean = false,
    val hasActiveSession: Boolean = false,
    val activePackageName: String? = null,
    val activeAppLabel: String? = null,
    val hasNotificationListenerPermission: Boolean = false,
    val defaultPlayerPackage: String? = null,
    val defaultPlayerLabel: String? = null
) {
    val displayTitle: String
        get() = when {
            !title.isNullOrBlank() -> title
            hasActiveSession && !activeAppLabel.isNullOrBlank() -> activeAppLabel
            else -> "Sem mídia ativa"
        }

    val displayArtist: String
        get() = when {
            !artist.isNullOrBlank() -> artist
            hasActiveSession -> if (isPlaying) "Reproduzindo" else "Pausado"
            !hasNotificationListenerPermission -> "Toque para mostrar música e capa"
            else -> "Toque em $openButtonLabel para abrir"
        }

    val openButtonLabel: String
        get() {
            val raw = when {
                hasActiveSession && !activeAppLabel.isNullOrBlank() -> activeAppLabel
                !defaultPlayerLabel.isNullOrBlank() -> defaultPlayerLabel
                else -> "AURA"
            }
            return raw.trim().take(11).uppercase()
        }
}
