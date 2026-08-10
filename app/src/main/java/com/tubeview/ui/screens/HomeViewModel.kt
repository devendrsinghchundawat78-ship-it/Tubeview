package com.tubeview.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tubeview.data.repository.YouTubeRepository
import com.tubeview.model.VideoCategory
import com.tubeview.model.VideoItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class HomeUiState(
    val videos: List<VideoItem> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val continuation: String? = null
)

class HomeViewModel(
    private val repo: YouTubeRepository = YouTubeRepository()
) : ViewModel() {
    private val _selectedCategory = MutableStateFlow(VideoCategory.All)
    val selectedCategory: StateFlow<VideoCategory> = _selectedCategory

    private val _uiState = MutableStateFlow(HomeUiState(isLoading = true))
    val uiState: StateFlow<HomeUiState> = _uiState

    init { loadFeed(VideoCategory.All) }

    fun selectCategory(cat: VideoCategory) {
        _selectedCategory.value = cat
        loadFeed(cat)
    }

    fun selectMusicMood(query: String) {
        viewModelScope.launch {
            _uiState.value = HomeUiState(isLoading = true, videos = emptyList())
            val res = repo.search(query)
            res.onSuccess { (videos, cont) -> _uiState.value = HomeUiState(videos = videos, continuation = cont, isLoading = false) }
                .onFailure { e -> _uiState.value = HomeUiState(error = e.message ?: "Unknown error", isLoading = false) }
        }
    }

    fun refresh() = loadFeed(_selectedCategory.value)

    private fun loadFeed(category: VideoCategory) {
        viewModelScope.launch {
            _uiState.value = HomeUiState(isLoading = true, videos = emptyList())
            val res = repo.getHomeFeed(category)
            res.onSuccess { (videos, cont) ->
                _uiState.value = HomeUiState(videos = videos, continuation = cont, isLoading = false)
            }.onFailure { e ->
                _uiState.value = HomeUiState(error = e.message ?: "Unknown error", isLoading = false)
            }
        }
    }
}
