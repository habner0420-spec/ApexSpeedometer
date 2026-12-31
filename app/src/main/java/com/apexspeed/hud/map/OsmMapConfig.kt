package com.apexspeed.hud.map

import android.content.Context
import org.osmdroid.config.Configuration
import java.io.File

/**
 * Mandatory OSMdroid configuration initialized before any MapView or CacheManager is created.
 * Stores all cached tiles inside context.filesDir/osmdroidTileCache so Android never purges
 * downloaded offline map regions as temporary cache.
 */
object OsmMapConfig {

    @Volatile
    private var initialized = false

    fun initialize(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val appCtx = context.applicationContext
            val config = Configuration.getInstance()
            config.userAgentValue = appCtx.packageName

            val baseDir = File(appCtx.filesDir, "osmdroid").apply { mkdirs() }
            val tileCacheDir = File(appCtx.filesDir, "osmdroidTileCache").apply { mkdirs() }

            config.osmdroidBasePath = baseDir
            config.osmdroidTileCache = tileCacheDir

            // Generous persistent cache limits + 180-day tile retention for offline regions
            config.tileFileSystemCacheMaxBytes = 512L * 1024L * 1024L
            config.tileFileSystemCacheTrimBytes = 420L * 1024L * 1024L
            config.expirationOverrideDuration = 1000L * 60L * 60L * 24L * 180L
            config.tileDownloadThreads = 2.toShort()
            config.tileDownloadMaxQueueSize = 40.toShort()

            initialized = true
        }
    }
}
