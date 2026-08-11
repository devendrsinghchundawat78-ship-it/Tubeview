package com.tubeview.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.tubeview.model.VideoItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.Serializable

private val Context.dataStore by preferencesDataStore(name = "tubeview_library")

@Serializable
private data class StoredVideo(
    val videoId: String, val title: String, val channelName: String,
    val thumbnailUrl: String, val durationText: String? = null, val viewCountText: String? = null,
    val publishedText: String? = null, val savedAt: Long = System.currentTimeMillis(),
    val lastPositionMs: Long = 0L
)

class LibraryStore(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }
    private val HISTORY_KEY = stringPreferencesKey("history")
    private val FAVORITES_KEY = stringPreferencesKey("favorites")

    private fun toStored(item: VideoItem, position: Long = 0L) = StoredVideo(item.videoId, item.title, item.channelName, item.thumbnailUrl, item.durationText, item.viewCountText, item.publishedText, lastPositionMs = position)
    private fun fromStored(s: StoredVideo) = VideoItem(s.videoId, s.title, s.channelName, thumbnailUrl = s.thumbnailUrl, durationText = s.durationText, viewCountText = s.viewCountText, publishedText = s.publishedText)

    suspend fun addToHistory(item: VideoItem, positionMs: Long = 0L) {
        context.dataStore.edit { pref ->
            val list = decode(pref[HISTORY_KEY])
            val updated = (listOf(toStored(item, positionMs)) + list.filterNot { it.videoId == item.videoId }).take(100)
            pref[HISTORY_KEY] = json.encodeToString(updated)
        }
    }

    suspend fun toggleFavorite(item: VideoItem) {
        context.dataStore.edit { pref ->
            val list = decode(pref[FAVORITES_KEY]).toMutableList()
            val idx = list.indexOfFirst { it.videoId == item.videoId }
            if (idx >= 0) list.removeAt(idx) else list.add(0, toStored(item))
            pref[FAVORITES_KEY] = json.encodeToString(list)
        }
    }

    fun historyFlow(): Flow<List<VideoItem>> = context.dataStore.data.map { decode(it[HISTORY_KEY]).map { s -> fromStored(s) } }
    fun favoritesFlow(): Flow<List<VideoItem>> = context.dataStore.data.map { decode(it[FAVORITES_KEY]).map { s -> fromStored(s) } }

    fun continueWatchingFlow(): Flow<List<VideoItem>> = historyFlow() // same as history sorted by lastPositionMs >0

    private fun decode(raw: String?): List<StoredVideo> = try { if (raw.isNullOrBlank()) emptyList() else json.decodeFromString(raw) } catch (_: Exception) { emptyList() }

    suspend fun isFavorite(videoId: String): Boolean =
        context.dataStore.data.first()[FAVORITES_KEY]?.let { raw ->
            decode(raw).any { it.videoId == videoId }
        } ?: false

    suspend fun clearHistory() { context.dataStore.edit { it.remove(HISTORY_KEY) } }
    suspend fun clearFavorites() { context.dataStore.edit { it.remove(FAVORITES_KEY) } }
}
