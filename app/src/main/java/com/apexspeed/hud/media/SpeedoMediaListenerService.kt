package com.apexspeed.hud.media

import android.service.notification.NotificationListenerService

/**
 * NotificationListenerService required by Android's MediaSessionManager.getActiveSessions(...)
 * to read active playback metadata (title, artist, album art, package) and send direct
 * transport controls to any playing media app (AURA, Spotify, YouTube Music, etc.).
 */
class SpeedoMediaListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        MediaControlManager.onListenerConnected(applicationContext)
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        MediaControlManager.onListenerDisconnected(applicationContext)
    }
}
