package com.tubeview.data.extractor

import com.tubeview.model.StreamInfo

/**
 * StreamRefresher - handles expired/invalid stream URLs.
 * Never caches temporary URLs as permanent data.
 * Flow: Player error -> StreamRefresher.refresh(videoId) -> StreamResolver -> fresh StreamInfo
 */
class StreamRefresher(
    private val resolver: StreamResolver = StreamResolver
) {
    // in-memory cache only for expiry check, not persistence
    private val cache = mutableMapOf<String, StreamInfo>()

    suspend fun refresh(videoId: String, force: Boolean = true): Result<StreamInfo> {
        val cached = cache[videoId]
        if (!force && cached != null && !cached.isExpired) {
            return Result.success(cached)
        }
        val result = resolver.resolve(videoId)
        result.onSuccess { cache[videoId] = it }
        return result
    }

    fun getCached(videoId: String): StreamInfo? = cache[videoId]

    fun isExpired(info: StreamInfo): Boolean = info.isExpired

    fun invalidate(videoId: String) { cache.remove(videoId) }

    fun clear() { cache.clear() }
}
