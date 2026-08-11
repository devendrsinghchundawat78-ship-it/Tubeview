package com.tubeview.service

import android.content.Intent
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.tubeview.player.GlobalPlayer

/**
 * Foreground media service for background playback (YouTube-style).
 *
 * It does NOT own a player — it wraps the app-wide [GlobalPlayer] ExoPlayer,
 * so audio keeps playing when the app is backgrounded or the screen is off,
 * with a media notification and lock-screen controls (handled automatically
 * by Media3's MediaSessionService).
 *
 * Lifecycle:
 *  - Started by [GlobalPlayer.start] when a video begins playing
 *  - Media3 auto-shows the notification and keeps the service foreground
 *  - Stopped by [GlobalPlayer.stop] when the user closes the mini player
 */
class MusicService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var player: ExoPlayer? = null

    override fun onCreate() {
        super.onCreate()
        // Use the shared app-wide player (single ExoPlayer owner).
        player = GlobalPlayer.playerManager().exoPlayer
        mediaSession = MediaSession.Builder(this, player!!).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Keep playing in background like YouTube Premium
        // (don't stop when the app is swiped away)
    }

    override fun onDestroy() {
        mediaSession?.run { release() }
        mediaSession = null
        player = null
        super.onDestroy()
    }
}
