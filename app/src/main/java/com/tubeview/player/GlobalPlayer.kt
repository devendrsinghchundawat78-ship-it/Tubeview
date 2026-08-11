package com.tubeview.player

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.tubeview.App
import com.tubeview.model.StreamInfo
import com.tubeview.model.VideoItem
import com.tubeview.service.MusicService

/**
 * App-wide singleton owner of the playback session.
 * Survives navigation so that:
 *  - pressing back from the player keeps the video playing (mini player on Home)
 *  - leaving the app switches to system Picture-in-Picture
 *  - audio keeps playing in the background via [MusicService]
 *    (YouTube-style background play with media notification)
 *  - the music player and video player share the same ExoPlayer
 *
 * The PlayerManager instance is recreated after [stop], because a released
 * ExoPlayer cannot be reused.
 */
object GlobalPlayer {
    @Volatile
    private var pm: PlayerManager? = null

    @Volatile
    var currentItem: VideoItem? = null
        private set

    @Volatile
    var streamInfo: StreamInfo? = null
        private set

    val isActive: Boolean get() = currentItem != null

    fun playerManager(): PlayerManager {
        val existing = pm
        if (existing != null) return existing
        return synchronized(this) {
            pm ?: PlayerManager(App.instance).also { pm = it }
        }
    }

    /** Starts playback of a new video and enables background play. */
    fun start(item: VideoItem, stream: StreamInfo) {
        currentItem = item
        streamInfo = stream
        playerManager().play(stream, "Auto")
        startBackgroundService()
    }

    /** Stops playback, frees the player and stops the background service. */
    fun stop() {
        stopBackgroundService()
        pm?.release()
        pm = null
        currentItem = null
        streamInfo = null
    }

    private fun startBackgroundService() {
        try {
            val intent = Intent(App.instance, MusicService::class.java)
            ContextCompat.startForegroundService(App.instance, intent)
        } catch (_: Exception) {}
    }

    private fun stopBackgroundService() {
        try {
            App.instance.stopService(Intent(App.instance, MusicService::class.java))
        } catch (_: Exception) {}
    }
}
