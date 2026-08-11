package com.tubeview.ui.screens

import android.app.Application
import androidx.lifecycle.*
import androidx.media3.common.PlaybackException
import com.tubeview.App
import com.tubeview.data.extractor.StreamRefresher
import com.tubeview.data.repository.YouTubeRepository
import com.tubeview.model.StreamInfo
import com.tubeview.player.PlayerManager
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

class PlayerViewModel(
    private val videoId: String,
    private val repo: YouTubeRepository,
    application: Application,
    private val refresher: StreamRefresher = StreamRefresher()
) : AndroidViewModel(application) {

    val playerManager = PlayerManager(application.applicationContext).apply {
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
                    playerManager.play(stream, "Auto")
                }.onFailure { e ->
                    _uiState.value = PlayerUiState(isLoading = false, error = e.message ?: "Failed to resolve stream")
                }
            } catch (t: Throwable) {
                // Absolute safety: never crash on stream resolution, show the error instead
                _uiState.value = PlayerUiState(isLoading = false, error = "Unexpected error: ${t.message}")
            }
        }
    }

    fun selectQuality(q: String) {
        _uiState.value = _uiState.value.copy(selectedQuality = q)
        playerManager.switchQuality(q)
    }

    fun retry() = resolve()
    fun release() { playerManager.release() }
    override fun onCleared() { release(); super.onCleared() }
}

class PlayerViewModelFactory(private val videoId: String) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return PlayerViewModel(videoId, YouTubeRepository(), App.instance) as T
    }
}
