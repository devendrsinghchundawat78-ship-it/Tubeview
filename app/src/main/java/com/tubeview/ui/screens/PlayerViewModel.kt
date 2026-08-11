package com.tubeview.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.media3.common.PlaybackException
import com.tubeview.data.extractor.StreamRefresher
import com.tubeview.data.repository.YouTubeRepository
import com.tubeview.model.StreamInfo
import com.tubeview.model.VideoItem
import com.tubeview.player.GlobalPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class PlayerUiState(
    val isLoading: Boolean = true,
    val isBuffering: Boolean = false,
    val streamInfo: StreamInfo? = null,
    val selectedQuality: String = "Auto",
    val error: String? = null
)

/**
 * Uses the app-wide [GlobalPlayer] so playback survives navigation:
 * back → mini player on Home, leaving the app → system PIP.
 */
class PlayerViewModel(
    private var videoId: String,
    private val repo: YouTubeRepository,
    private val refresher: StreamRefresher = StreamRefresher()
) : ViewModel() {

    val playerManager = GlobalPlayer.playerManager().apply {
        setRefresher(refresher)
        setErrorCallback { err ->
            viewModelScope.launch {
                val code = err.errorCode
                if (code == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS || code == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED || code == PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND) {
                    _uiState.value = _uiState.value.copy(isBuffering = true, error = "Stream expired, refreshing...")
                    val ok = handleExpiredAndRefresh()
                    _uiState.value = _uiState.value.copy(isBuffering = false, error = if (ok) null else err.message)
                } else {
                    _uiState.value = _uiState.value.copy(error = err.message)
                }
            }
        }
    }

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState

    init { resolve() }

    private fun resolve() {
        viewModelScope.launch {
            _uiState.value = PlayerUiState(isLoading = true)
            try {
                val res = refresher.refresh(videoId, force = true)
                // fallback directly via repo if refresher fails (keeps same logic)
                val final = if (res.isSuccess) res else repo.resolveStream(videoId)
                final.onSuccess { stream ->
                    _uiState.value = PlayerUiState(isLoading = false, streamInfo = stream, selectedQuality = "Auto")
                    val item = VideoItem(
                        videoId = videoId,
                        title = stream.title,
                        channelName = stream.author,
                        thumbnailUrl = "https://img.youtube.com/vi/$videoId/hqdefault.jpg"
                    )
                    GlobalPlayer.start(item, stream)
                }.onFailure { e ->
                    _uiState.value = PlayerUiState(isLoading = false, error = e.message ?: "Failed to resolve stream")
                }
            } catch (t: Throwable) {
                // Absolute safety: never crash on stream resolution, show the error instead
                _uiState.value = PlayerUiState(isLoading = false, error = "Unexpected error: ${t.message}")
            }
        }
    }

    /** Switch to a suggested/related video inside the same player. */
    fun playRelated(newId: String) {
        videoId = newId
        resolve()
    }

    fun selectQuality(q: String) {
        _uiState.value = _uiState.value.copy(selectedQuality = q)
        playerManager.switchQuality(q)
    }

    fun retry() = resolve()
    // NOTE: we intentionally do NOT release on cleared — playback continues
    // in the mini player / PIP. Close via the mini player's X button.
}

class PlayerViewModelFactory(private val videoId: String) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return PlayerViewModel(videoId, YouTubeRepository()) as T
    }
}
