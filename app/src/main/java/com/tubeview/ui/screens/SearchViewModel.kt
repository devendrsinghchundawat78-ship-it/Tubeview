package com.tubeview.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tubeview.data.repository.YouTubeRepository
import com.tubeview.model.VideoItem
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class SearchUiState(
    val results: List<VideoItem> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val continuation: String? = null
)

class SearchViewModel(private val repo: YouTubeRepository = YouTubeRepository()) : ViewModel() {
    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query
    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState
    private var job: Job? = null

    fun onQueryChange(q: String) { _query.value = q }

    fun search() {
        val q = _query.value.trim()
        if (q.isEmpty()) return
        job?.cancel()
        job = viewModelScope.launch {
            _uiState.value = SearchUiState(isLoading = true)
            val res = repo.search(q)
            res.onSuccess { (items, cont) -> _uiState.value = SearchUiState(results = items, continuation = cont) }
               .onFailure { e -> _uiState.value = SearchUiState(error = e.message ?: "Search failed") }
        }
    }

    fun loadMore() {
        val q = _query.value.trim()
        val token = _uiState.value.continuation ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            val res = repo.searchMore(q, token)
            res.onSuccess { (more, cont) -> _uiState.value = _uiState.value.copy(results = _uiState.value.results + more, continuation = cont, isLoading = false) }
               .onFailure { _uiState.value = _uiState.value.copy(isLoading = false) }
        }
    }
}
