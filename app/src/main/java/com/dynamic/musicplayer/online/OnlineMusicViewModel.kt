package com.dynamic.musicplayer.online

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class OnlineMusicUiState(
    val query: String = "",
    val heading: String = "Trending on YouTube Music",
    val results: List<OnlineTrack> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    val loaded: Boolean = false,
)

class OnlineMusicViewModel : ViewModel() {

    private val _state = MutableStateFlow(OnlineMusicUiState())
    val state: StateFlow<OnlineMusicUiState> = _state.asStateFlow()

    private var loadJob: Job? = null

    init {
        loadTrending()
    }

    fun onQueryChange(value: String) {
        _state.update { it.copy(query = value) }
    }

    fun submit() {
        val query = _state.value.query.trim()
        if (query.isEmpty()) {
            loadTrending()
        } else {
            load("Results for \"$query\"") { YouTubeMusicClient.search(query) }
        }
    }

    fun loadTrending() {
        load("Trending on YouTube Music") { YouTubeMusicClient.home() }
    }

    fun refresh() {
        val query = _state.value.query.trim()
        if (query.isEmpty()) {
            loadTrending()
        } else {
            load("Results for \"$query\"") { YouTubeMusicClient.search(query) }
        }
    }

    private fun load(
        heading: String,
        fetch: suspend () -> List<OnlineTrack>,
    ) {
        loadJob?.cancel()
        _state.update {
            it.copy(
                heading = heading,
                loading = true,
                error = null,
            )
        }
        loadJob = viewModelScope.launch {
            val result = runCatching { fetch() }
            if (!isActive) return@launch
            result.fold(
                onSuccess = { tracks ->
                    _state.update {
                        it.copy(
                            loading = false,
                            results = tracks,
                            loaded = true,
                            error = if (tracks.isEmpty()) {
                                "No tracks found. Try a different search."
                            } else {
                                null
                            },
                        )
                    }
                },
                onFailure = {
                    _state.update {
                        it.copy(
                            loading = false,
                            error = "Could not reach YouTube Music. " +
                                "Check your connection and try again.",
                        )
                    }
                },
            )
        }
    }
}
