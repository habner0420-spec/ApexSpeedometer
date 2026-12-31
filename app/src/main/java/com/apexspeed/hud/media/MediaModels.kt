package com.apexspeed.hud.media

data class InstalledPlayerApp(
    val packageName: String,
    val label: String,
    val isSuggestedMusicApp: Boolean = false
)

data class MediaPlayerUiState(
    val isPlaying: Boolean = false,
    val defaultPlayerPackage: String? = null,
    val defaultPlayerLabel: String? = null
) {
    val openButtonLabel: String
        get() = (defaultPlayerLabel ?: "AURA")
            .trim()
            .take(11)
            .uppercase()

    val displayTitle: String
        get() = if (isPlaying) "Reproduzindo áudio" else "Player Automotivo"

    val displaySubtitle: String
        get() = if (isPlaying) {
            "Controles ativos • $openButtonLabel"
        } else {
            "Toque em $openButtonLabel ou ▶"
        }
}
