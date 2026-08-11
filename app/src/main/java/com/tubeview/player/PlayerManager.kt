package com.tubeview.player

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.tubeview.data.extractor.StreamRefresher
import com.tubeview.model.StreamInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import okhttp3.OkHttpClient

/**
 * PlayerManager - single owner of ExoPlayer. No recreation on recomposition.
 * Supports play/pause/seek/stop/release, state, buffering, position/duration,
 * quality switching (muxing separate audio), HLS, error callbacks.
 */
class PlayerManager(private val context: Context) {

    private val okHttpClient = OkHttpClient.Builder().build()
    private val dataSourceFactory = OkHttpDataSource.Factory(okHttpClient)

    val exoPlayer: ExoPlayer = ExoPlayer.Builder(context).apply {
        setAudioAttributes(androidx.media3.common.AudioAttributes.Builder().setUsage(androidx.media3.common.C.USAGE_MEDIA).setContentType(androidx.media3.common.C.AUDIO_CONTENT_TYPE_MUSIC).build(), true)
        setHandleAudioBecomingNoisy(true)
        setWakeMode(androidx.media3.common.C.WAKE_MODE_LOCAL)
    }.build().apply {
        addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                _error.value = error.message ?: "Playback error"
                errorCallback?.invoke(error)
            }
            override fun onPlaybackStateChanged(state: Int) {
                _isBuffering.value = state == Player.STATE_BUFFERING
                _playbackState.value = state
                _isPlaying.value = isPlaying
            }
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _isPlaying.value = isPlaying
            }
            override fun onEvents(player: Player, events: Player.Events) {
                _currentPosition.value = player.currentPosition
                _duration.value = if (player.duration > 0) player.duration else 0L
            }
        })
    }

    private var currentStream: StreamInfo? = null
    private var currentQuality: String = "Auto"
    private var refresher: StreamRefresher? = null
    private var errorCallback: ((PlaybackException) -> Unit)? = null

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error
    private val _isBuffering = MutableStateFlow(false)
    val isBuffering: StateFlow<Boolean> = _isBuffering
    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying
    private val _playbackState = MutableStateFlow(Player.STATE_IDLE)
    val playbackState: StateFlow<Int> = _playbackState
    private val _currentPosition = MutableStateFlow(0L)
    val currentPosition: StateFlow<Long> = _currentPosition
    private val _duration = MutableStateFlow(0L)
    val duration: StateFlow<Long> = _duration

    fun setRefresher(r: StreamRefresher) { refresher = r }
    fun setErrorCallback(cb: (PlaybackException) -> Unit) { errorCallback = cb }

    fun play(stream: StreamInfo, quality: String = "Auto") {
        // Safety: never try to build a media source with zero playable formats
        if (stream.formats.isEmpty() && stream.hlsUrl == null && stream.dashUrl == null) {
            _error.value = "No playable formats found for this video"
            return
        }
        currentStream = stream
        currentQuality = quality
        _error.value = null
        val ms = buildMediaSource(stream, quality)
        exoPlayer.setMediaSource(ms)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    fun pause() { exoPlayer.pause() }
    fun resume() { exoPlayer.play() }
    fun stop() { exoPlayer.stop() }
    fun seekTo(ms: Long) { exoPlayer.seekTo(ms) }
    fun seekForward(ms: Long = 10000L) { exoPlayer.seekTo((exoPlayer.currentPosition + ms).coerceAtMost(exoPlayer.duration.coerceAtLeast(0))) }
    fun seekBack(ms: Long = 10000L) { exoPlayer.seekTo((exoPlayer.currentPosition - ms).coerceAtLeast(0)) }

    fun switchQuality(quality: String) {
        val stream = currentStream ?: return
        if (stream.formats.isEmpty() && stream.hlsUrl == null) return
        val pos = exoPlayer.currentPosition
        val wasPlaying = exoPlayer.isPlaying
        currentQuality = quality
        val ms = buildMediaSource(stream, quality)
        exoPlayer.setMediaSource(ms, pos)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = wasPlaying
    }

    suspend fun handleExpiredAndRefresh(): Boolean {
        val stream = currentStream ?: return false
        val r = refresher ?: return false
        return try {
            _error.value = "Refreshing stream..."
            val fresh = r.refresh(stream.videoId, force = true).getOrNull() ?: return false
            currentStream = fresh
            val pos = exoPlayer.currentPosition
            val wasPlaying = exoPlayer.isPlaying
            val ms = buildMediaSource(fresh, currentQuality)
            exoPlayer.setMediaSource(ms, pos)
            exoPlayer.prepare()
            exoPlayer.playWhenReady = wasPlaying
            _error.value = null
            true
        } catch (e: Exception) {
            _error.value = e.message
            false
        }
    }

    private fun buildMediaSource(stream: StreamInfo, quality: String): MediaSource {
        // Auto -> prefer HLS adaptive if available
        if (quality == "Auto") {
            stream.hlsUrl?.let { hls ->
                return HlsMediaSource.Factory(dataSourceFactory).createMediaSource(MediaItem.fromUri(hls))
            }
            // pick best muxed progressive if exists
            val progressive = stream.progressiveFormats().maxByOrNull { it.height ?: 0 }
            if (progressive != null) {
                return ProgressiveMediaSource.Factory(dataSourceFactory).createMediaSource(MediaItem.fromUri(progressive.url))
            }
            // otherwise mux best video+best audio
            val bestVideo = stream.videoOnlyFormats().maxByOrNull { it.height ?: 0 }
            val bestAudio = stream.bestAudio()
            if (bestVideo != null && bestAudio != null) {
                val v = ProgressiveMediaSource.Factory(dataSourceFactory).createMediaSource(MediaItem.fromUri(bestVideo.url))
                val a = ProgressiveMediaSource.Factory(dataSourceFactory).createMediaSource(MediaItem.fromUri(bestAudio.url))
                return MergingMediaSource(v, a)
            }
            // fallback first
            val first = stream.formats.firstOrNull() ?: return HlsMediaSource.Factory(dataSourceFactory)
                .createMediaSource(MediaItem.fromUri("https://www.youtube.com"))
            return if (first.isHls) HlsMediaSource.Factory(dataSourceFactory).createMediaSource(MediaItem.fromUri(first.url))
            else ProgressiveMediaSource.Factory(dataSourceFactory).createMediaSource(MediaItem.fromUri(first.url))
        } else {
            val fmt = stream.formats.find { it.qualityLabel == quality } ?: stream.formats.firstOrNull()
                ?: return HlsMediaSource.Factory(dataSourceFactory)
                    .createMediaSource(MediaItem.fromUri("https://www.youtube.com"))
            if (fmt.isHls) {
                return HlsMediaSource.Factory(dataSourceFactory).createMediaSource(MediaItem.fromUri(fmt.url))
            }
            // if video-only need audio mux
            val needsAudio = fmt.isVideo && !fmt.isAudio
            if (needsAudio) {
                val audio = stream.bestAudio()
                if (audio != null && audio.url != fmt.url) {
                    val v = ProgressiveMediaSource.Factory(dataSourceFactory).createMediaSource(MediaItem.fromUri(fmt.url))
                    val a = ProgressiveMediaSource.Factory(dataSourceFactory).createMediaSource(MediaItem.fromUri(audio.url))
                    return MergingMediaSource(v, a)
                }
            }
            return ProgressiveMediaSource.Factory(dataSourceFactory).createMediaSource(MediaItem.fromUri(fmt.url))
        }
    }

    fun release() {
        exoPlayer.release()
    }
}
