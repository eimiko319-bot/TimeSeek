package com.timeseek.app.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.timeseek.app.data.media.VideoRepository
import com.timeseek.app.data.preferences.PreferencesRepository
import com.timeseek.app.data.preferences.UserPreferences
import com.timeseek.app.domain.model.AppLanguage
import com.timeseek.app.domain.model.DurationValue
import com.timeseek.app.domain.model.SearchMode
import com.timeseek.app.domain.model.SearchResultItem
import com.timeseek.app.domain.model.SortOption
import com.timeseek.app.domain.model.ThemeMode
import com.timeseek.app.domain.model.Tolerance
import com.timeseek.app.domain.model.VideoItem
import com.timeseek.app.domain.parser.DurationParseResult
import com.timeseek.app.domain.parser.DurationParser
import com.timeseek.app.domain.search.RangeSearchOutcome
import com.timeseek.app.domain.search.SearchBounds
import com.timeseek.app.domain.search.VideoSearchEngine
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class MediaAccessLevel {
    DENIED,
    PARTIAL,
    FULL
}

sealed class AppDestination {
    data object Search : AppDestination()
    data object Settings : AppDestination()
    data class Player(val video: VideoItem) : AppDestination()
}

data class MainUiState(
    val destination: AppDestination = AppDestination.Search,
    val accessLevel: MediaAccessLevel = MediaAccessLevel.DENIED,
    val isLoadingLibrary: Boolean = false,
    val totalIndexedVideos: Int = 0,
    val searchMode: SearchMode = SearchMode.SINGLE,
    val singleInput: String = "",
    val singleParseResult: DurationParseResult = DurationParseResult.Empty,
    val rangeMinInput: String = "",
    val rangeMinParseResult: DurationParseResult = DurationParseResult.Empty,
    val rangeMaxInput: String = "",
    val rangeMaxParseResult: DurationParseResult = DurationParseResult.Empty,
    val rangeReverseError: Pair<DurationValue, DurationValue>? = null,
    val tolerance: Tolerance = Tolerance.DEFAULT,
    val singleSortOption: SortOption = SortOption.CLOSEST_MATCH,
    val rangeSortOption: SortOption = SortOption.DURATION_ASC,
    val activeSingleBounds: SearchBounds? = null,
    val activeRangeBounds: Pair<Long, Long>? = null,
    val hasActiveQuery: Boolean = false,
    val results: List<SearchResultItem> = emptyList(),
    val preferences: UserPreferences = UserPreferences()
) {
    val activeSortOption: SortOption
        get() = if (searchMode == SearchMode.SINGLE) singleSortOption else rangeSortOption
}

@OptIn(FlowPreview::class)
class MainViewModel(
    private val videoRepository: VideoRepository,
    private val preferencesRepository: PreferencesRepository,
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val inputDebounceMs: Long = 140L
) : ViewModel() {

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var cachedVideos: List<VideoItem> = emptyList()
    private var hasInitializedPreferences = false
    private var searchJob: Job? = null
    private var refreshJob: Job? = null
    private var mediaObserverJob: Job? = null

    init {
        observePreferences()
    }

    private fun observePreferences() {
        viewModelScope.launch {
            preferencesRepository.preferencesFlow.collect { prefs ->
                _uiState.update { state ->
                    if (!hasInitializedPreferences) {
                        hasInitializedPreferences = true
                        state.copy(
                            preferences = prefs,
                            tolerance = prefs.lastSelectedTolerance,
                            singleSortOption = prefs.defaultSortOption
                        )
                    } else {
                        state.copy(preferences = prefs)
                    }
                }
                if (_uiState.value.hasActiveQuery) {
                    executeSearchImmediate()
                }
            }
        }
    }

    fun updateAccessLevel(level: MediaAccessLevel) {
        val previous = _uiState.value.accessLevel
        _uiState.update { it.copy(accessLevel = level) }
        if (level != MediaAccessLevel.DENIED) {
            startObservingMediaIfNeeded()
            if (previous == MediaAccessLevel.DENIED || previous != level || cachedVideos.isEmpty()) {
                refreshLibrary()
            }
        } else {
            mediaObserverJob?.cancel()
            mediaObserverJob = null
            cachedVideos = emptyList()
            _uiState.update {
                it.copy(
                    isLoadingLibrary = false,
                    totalIndexedVideos = 0,
                    results = emptyList()
                )
            }
        }
    }

    private fun startObservingMediaIfNeeded() {
        if (mediaObserverJob?.isActive == true) return
        mediaObserverJob = viewModelScope.launch {
            videoRepository.observeMediaChanges()
                .debounce(500L)
                .collect {
                    if (_uiState.value.accessLevel != MediaAccessLevel.DENIED) {
                        refreshLibrary()
                    }
                }
        }
    }

    fun refreshLibrary() {
        if (_uiState.value.accessLevel == MediaAccessLevel.DENIED) return
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingLibrary = true) }
            val loaded = runCatching { videoRepository.loadVideos() }.getOrDefault(emptyList())
            cachedVideos = loaded
            _uiState.update {
                it.copy(
                    isLoadingLibrary = false,
                    totalIndexedVideos = loaded.size
                )
            }
            executeSearchImmediate()
        }
    }

    fun onSingleInputChanged(raw: String) {
        val sanitized = DurationParser.sanitizeDigits(raw)
        val parsed = DurationParser.parse(sanitized)
        _uiState.update {
            it.copy(
                singleInput = sanitized,
                singleParseResult = parsed
            )
        }
        scheduleDebouncedSearch()
    }

    fun clearSingleInput() {
        searchJob?.cancel()
        _uiState.update {
            it.copy(
                singleInput = "",
                singleParseResult = DurationParseResult.Empty,
                activeSingleBounds = null,
                hasActiveQuery = false,
                results = emptyList()
            )
        }
    }

    fun onRangeMinChanged(raw: String) {
        val sanitized = DurationParser.sanitizeDigits(raw)
        val parsed = DurationParser.parse(sanitized)
        _uiState.update {
            it.copy(
                rangeMinInput = sanitized,
                rangeMinParseResult = parsed
            )
        }
        scheduleDebouncedSearch()
    }

    fun onRangeMaxChanged(raw: String) {
        val sanitized = DurationParser.sanitizeDigits(raw)
        val parsed = DurationParser.parse(sanitized)
        _uiState.update {
            it.copy(
                rangeMaxInput = sanitized,
                rangeMaxParseResult = parsed
            )
        }
        scheduleDebouncedSearch()
    }

    fun clearRangeInputs() {
        searchJob?.cancel()
        _uiState.update {
            it.copy(
                rangeMinInput = "",
                rangeMinParseResult = DurationParseResult.Empty,
                rangeMaxInput = "",
                rangeMaxParseResult = DurationParseResult.Empty,
                rangeReverseError = null,
                activeRangeBounds = null,
                hasActiveQuery = false,
                results = emptyList()
            )
        }
    }

    fun setSearchMode(mode: SearchMode) {
        if (_uiState.value.searchMode == mode) return
        searchJob?.cancel()
        _uiState.update { it.copy(searchMode = mode) }
        executeSearchImmediate()
    }

    fun setTolerance(tolerance: Tolerance) {
        _uiState.update { it.copy(tolerance = tolerance) }
        viewModelScope.launch {
            preferencesRepository.setLastSelectedTolerance(tolerance)
        }
        executeSearchImmediate()
    }

    fun widenTolerance() {
        val next = _uiState.value.tolerance.nextWiderPreset() ?: return
        setTolerance(next)
    }

    fun setSortOption(option: SortOption) {
        _uiState.update { state ->
            if (state.searchMode == SearchMode.SINGLE) {
                state.copy(singleSortOption = option)
            } else {
                val safeRangeSort = if (option == SortOption.CLOSEST_MATCH) {
                    SortOption.DURATION_ASC
                } else {
                    option
                }
                state.copy(rangeSortOption = safeRangeSort)
            }
        }
        executeSearchImmediate()
    }

    /**
     * Triggered only by explicit user submission (keyboard Search action).
     * Evaluates immediately and honors "auto-play single result" if enabled.
     */
    fun submitSearch() {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            val matched = computeAndPublishSearch()
            val state = _uiState.value
            if (
                state.preferences.autoPlaySingleResult &&
                state.hasActiveQuery &&
                state.destination == AppDestination.Search &&
                matched.size == 1
            ) {
                openPlayer(matched.first().video)
            }
        }
    }

    private fun scheduleDebouncedSearch() {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            if (inputDebounceMs > 0L) {
                delay(inputDebounceMs)
            }
            computeAndPublishSearch()
        }
    }

    private fun executeSearchImmediate() {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            computeAndPublishSearch()
        }
    }

    private suspend fun computeAndPublishSearch(): List<SearchResultItem> {
        val snapshot = _uiState.value
        val videosSnapshot = cachedVideos

        return when (snapshot.searchMode) {
            SearchMode.SINGLE -> {
                val parsed = snapshot.singleParseResult
                if (parsed !is DurationParseResult.Valid) {
                    _uiState.update {
                        it.copy(
                            activeSingleBounds = null,
                            activeRangeBounds = null,
                            rangeReverseError = null,
                            hasActiveQuery = false,
                            results = emptyList()
                        )
                    }
                    emptyList()
                } else {
                    val target = parsed.duration
                    val bounds = VideoSearchEngine.computeSingleBounds(target, snapshot.tolerance)
                    val matched = withContext(computeDispatcher) {
                        VideoSearchEngine.searchSingle(
                            videos = videosSnapshot,
                            target = target,
                            tolerance = snapshot.tolerance,
                            sortOption = snapshot.singleSortOption
                        )
                    }
                    _uiState.update {
                        it.copy(
                            activeSingleBounds = bounds,
                            activeRangeBounds = null,
                            rangeReverseError = null,
                            hasActiveQuery = true,
                            results = matched
                        )
                    }
                    matched
                }
            }

            SearchMode.RANGE -> {
                val minParsed = snapshot.rangeMinParseResult
                val maxParsed = snapshot.rangeMaxParseResult
                if (minParsed !is DurationParseResult.Valid || maxParsed !is DurationParseResult.Valid) {
                    _uiState.update {
                        it.copy(
                            activeSingleBounds = null,
                            activeRangeBounds = null,
                            rangeReverseError = null,
                            hasActiveQuery = false,
                            results = emptyList()
                        )
                    }
                    emptyList()
                } else {
                    val outcome = withContext(computeDispatcher) {
                        VideoSearchEngine.searchRange(
                            videos = videosSnapshot,
                            minDuration = minParsed.duration,
                            maxDuration = maxParsed.duration,
                            sortOption = snapshot.rangeSortOption
                        )
                    }
                    when (outcome) {
                        is RangeSearchOutcome.ReverseRange -> {
                            _uiState.update {
                                it.copy(
                                    activeSingleBounds = null,
                                    activeRangeBounds = null,
                                    rangeReverseError = outcome.minDuration to outcome.maxDuration,
                                    hasActiveQuery = false,
                                    results = emptyList()
                                )
                            }
                            emptyList()
                        }

                        is RangeSearchOutcome.Success -> {
                            _uiState.update {
                                it.copy(
                                    activeSingleBounds = null,
                                    activeRangeBounds = outcome.minDisplaySeconds to outcome.maxDisplaySeconds,
                                    rangeReverseError = null,
                                    hasActiveQuery = true,
                                    results = outcome.results
                                )
                            }
                            outcome.results
                        }
                    }
                }
            }
        }
    }

    // Navigation
    fun openSettings() {
        _uiState.update { it.copy(destination = AppDestination.Settings) }
    }

    fun openPlayer(video: VideoItem) {
        _uiState.update { it.copy(destination = AppDestination.Player(video)) }
    }

    fun navigateBackToSearch(refreshAfterError: Boolean = false) {
        _uiState.update { it.copy(destination = AppDestination.Search) }
        if (refreshAfterError) {
            refreshLibrary()
        }
    }

    // Settings updates
    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch { preferencesRepository.setAppLanguage(language) }
    }

    fun setDefaultTolerance(tolerance: Tolerance) {
        _uiState.update { it.copy(tolerance = tolerance) }
        viewModelScope.launch { preferencesRepository.setDefaultTolerance(tolerance) }
        executeSearchImmediate()
    }

    fun setDefaultSortOption(sortOption: SortOption) {
        _uiState.update { it.copy(singleSortOption = sortOption) }
        viewModelScope.launch { preferencesRepository.setDefaultSortOption(sortOption) }
        executeSearchImmediate()
    }

    fun setAutoPlaySingleResult(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAutoPlaySingleResult(enabled) }
    }

    class Factory(
        private val videoRepository: VideoRepository,
        private val preferencesRepository: PreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(videoRepository, preferencesRepository) as T
        }
    }
}
