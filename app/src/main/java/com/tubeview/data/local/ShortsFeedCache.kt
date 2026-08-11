package com.tubeview.data.local

import com.tubeview.model.VideoItem

/**
 * In-memory cache of the currently loaded Shorts feed, shared between
 * ShortsScreen (which loads it) and ShortsPlayerScreen (which swipes through it).
 * Avoids re-fetching the feed when opening a Short.
 */
object ShortsFeedCache {
    var videos: List<VideoItem> = emptyList()

    fun indexOf(videoId: String): Int {
        val idx = videos.indexOfFirst { it.videoId == videoId }
        return if (idx >= 0) idx else 0
    }
}
