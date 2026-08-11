package com.tubeview.data.repository

import com.tubeview.data.extractor.StreamResolver
import com.tubeview.data.network.InnerTubeClient
import com.tubeview.data.network.YouTubeParser
import com.tubeview.model.VideoCategory
import com.tubeview.model.VideoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class YouTubeRepository {

    suspend fun getHomeFeed(category: VideoCategory, pageToken: String? = null): Result<Pair<List<VideoItem>, String?>> = withContext(Dispatchers.IO) {
        try {
            val (items, cont) = when (category) {
                VideoCategory.Trending -> {
                    val j = InnerTubeClient.getTrending()
                    YouTubeParser.parseBrowseVideos(j) to YouTubeParser.parseContinuation(j)
                }
                VideoCategory.All -> {
                    val j = InnerTubeClient.getExplore()
                    val explore = YouTubeParser.parseBrowseVideos(j)
                    if (explore.isNotEmpty()) explore to YouTubeParser.parseContinuation(j)
                    else {
                        val s = InnerTubeClient.search("trending videos")
                        YouTubeParser.parseSearchVideos(s) to YouTubeParser.parseContinuation(s)
                    }
                }
                else -> {
                    val s = InnerTubeClient.search(category.query)
                    YouTubeParser.parseSearchVideos(s) to YouTubeParser.parseContinuation(s)
                }
            }
            Result.success(items.filter { it.thumbnailUrl.isNotBlank() } to cont)
        } catch (e: Exception) { Result.failure(e) }
    }

    suspend fun search(query: String, continuation: String? = null): Result<Pair<List<VideoItem>, String?>> = withContext(Dispatchers.IO) {
        try {
            val j = InnerTubeClient.search(query)
            Result.success(YouTubeParser.parseSearchVideos(j).filter { it.thumbnailUrl.isNotBlank() } to YouTubeParser.parseContinuation(j))
        } catch (e: Exception) { Result.failure(e) }
    }

    suspend fun searchMore(query: String, token: String): Result<Pair<List<VideoItem>, String?>> = withContext(Dispatchers.IO) {
        try {
            val j = InnerTubeClient.search(query, continuation = token)
            Result.success(YouTubeParser.parseSearchVideos(j) to YouTubeParser.parseContinuation(j))
        } catch (e: Exception) { Result.failure(e) }
    }

    suspend fun related(videoId: String): Result<List<VideoItem>> = withContext(Dispatchers.IO) {
        try {
            val j = InnerTubeClient.next(videoId)
            Result.success(YouTubeParser.parseBrowseVideos(j))
        } catch (e: Exception) { Result.failure(e) }
    }

    suspend fun resolveStream(videoId: String) = withContext(Dispatchers.IO) {
        StreamResolver.resolve(videoId)
    }

    /** Signed-in subscriptions feed (browseId FEsubscriptions). Requires login. */
    suspend fun getSubscriptions(): Result<List<VideoItem>> = withContext(Dispatchers.IO) {
        try {
            val j = InnerTubeClient.browse("FEsubscriptions")
            Result.success(YouTubeParser.parseBrowseVideos(j).filter { it.thumbnailUrl.isNotBlank() })
        } catch (e: Exception) { Result.failure(e) }
    }

    /** Next page of the home feed for a category (infinite scroll). */
    suspend fun getHomeFeedMore(category: VideoCategory, token: String): Result<Pair<List<VideoItem>, String?>> = withContext(Dispatchers.IO) {
        try {
            val (items, cont) = when (category) {
                VideoCategory.Trending -> {
                    val j = InnerTubeClient.browse("FEtrending", continuation = token)
                    YouTubeParser.parseBrowseVideos(j) to YouTubeParser.parseContinuation(j)
                }
                VideoCategory.All -> {
                    val j = InnerTubeClient.browse("FEexplore", continuation = token)
                    val explore = YouTubeParser.parseBrowseVideos(j)
                    if (explore.isNotEmpty()) explore to YouTubeParser.parseContinuation(j)
                    else {
                        val s = InnerTubeClient.search("trending videos", continuation = token)
                        YouTubeParser.parseSearchVideos(s) to YouTubeParser.parseContinuation(s)
                    }
                }
                else -> {
                    val s = InnerTubeClient.search(category.query, continuation = token)
                    YouTubeParser.parseSearchVideos(s) to YouTubeParser.parseContinuation(s)
                }
            }
            Result.success(items.filter { it.thumbnailUrl.isNotBlank() } to cont)
        } catch (e: Exception) { Result.failure(e) }
    }

    /** Shorts feed — searches with the Shorts filter, falls back to a plain shorts search. */
    suspend fun getShortsFeed(): Result<List<VideoItem>> = withContext(Dispatchers.IO) {
        try {
            val filtered = InnerTubeClient.search("shorts", params = "EgIYAQ%3D%3D")
            var items = YouTubeParser.parseSearchVideos(filtered).filter { it.thumbnailUrl.isNotBlank() }
            if (items.isEmpty()) {
                val plain = InnerTubeClient.search("shorts")
                items = YouTubeParser.parseSearchVideos(plain).filter { it.thumbnailUrl.isNotBlank() }
            }
            Result.success(items.take(50))
        } catch (e: Exception) { Result.failure(e) }
    }
}
