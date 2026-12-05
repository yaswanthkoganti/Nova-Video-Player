package com.nova.player.service

import android.app.Service
import android.content.Intent
import android.os.IBinder
import androidx.media3.session.MediaSessionService
import com.nova.player.engine.Media3Engine
import com.nova.player.engine.VlcEngine

/**
 * Background audio playback service
 *
 * Allows playback to continue when the app is in the background,
 * supports media buttons and notification controls.
 */
class PlaybackService : MediaSessionService() {

    private var media3Engine: Media3Engine? = null
    private var vlcEngine: VlcEngine? = null

    override fun onCreate() {
        super.onCreate()

        // Initialize engines if needed
        media3Engine = Media3Engine(applicationContext)
        vlcEngine = VlcEngine(applicationContext)

        media3Engine?.setBackgroundPlayService(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Keep service running for background playback
        return Service.START_STICKY
    }

    override fun onBind(intent: Intent): IBinder? {
        return super.onBind(intent)
    }

    override fun onDestroy() {
        // Cleanup engines
        media3Engine?.stop()
        vlcEngine?.stop()
        super.onDestroy()
    }
}
