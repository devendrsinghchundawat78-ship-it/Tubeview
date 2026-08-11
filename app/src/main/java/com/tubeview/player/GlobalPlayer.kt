package com.tubeview.player

import com.tubeview.App
import com.tubeview.model.StreamInfo
import com.tubeview.model.VideoItem

/**
 * App-wide singleton owner of the playback session.
 * Survives navigation so that:
 *  - pressing back from the player keeps the video playing (mini player on Home)
 *  - leaving the app switches to system Picture-in-Picture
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

    /** Starts playback of a new video (creates a fresh player if needed). */
    fun start(item: VideoItem, stream: StreamInfo) {
        currentItem = item
        streamInfo = stream
        playerManager().play(stream, "Auto")
    }

    /** Stops playback and frees the player (mini player close / sign out). */
    fun stop() {
        pm?.release()
        pm = null
        currentItem = null
        streamInfo = null
    }
}
