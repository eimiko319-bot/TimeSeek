package com.timeseek.app.ui.state

import com.timeseek.app.data.media.VideoRepository
import com.timeseek.app.data.preferences.PreferencesRepository
import com.timeseek.app.data.preferences.UserPreferences
import com.timeseek.app.domain.model.AppLanguage
import com.timeseek.app.domain.model.SearchMode
import com.timeseek.app.domain.model.SortOption
import com.timeseek.app.domain.model.ThemeMode
import com.timeseek.app.domain.model.Tolerance
import com.timeseek.app.domain.model.VideoItem
import com.timeseek.app.domain.parser.DurationParseResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private class FakeVideoRepository(
        var videos: List<VideoItem>
    ) : VideoRepository {
        val changes = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
        override suspend fun loadVideos(): List<VideoItem> = videos
        override fun observeMediaChanges(): Flow<Unit> = changes
    }

    private class FakePreferencesRepository(
        initial: UserPreferences = UserPreferences()
    ) : PreferencesRepository {
        private val state = MutableStateFlow(initial)
        override val preferencesFlow: Flow<UserPreferences> = state.asStateFlow()
        val current: UserPreferences get() = state.value

        override suspend fun setThemeMode(mode: ThemeMode) { state.update { it.copy(themeMode = mode) } }
        override suspend fun setAppLanguage(language: AppLanguage) { state.update { it.copy(appLanguage = language) } }
        override suspend fun setLastSelectedTolerance(tolerance: Tolerance) { state.update { it.copy(lastSelectedTolerance = tolerance) } }
        override suspend fun setDefaultTolerance(tolerance: Tolerance) {
            state.update { it.copy(defaultTolerance = tolerance, lastSelectedTolerance = tolerance) }
        }
        override suspend fun setDefaultSortOption(sortOption: SortOption) { state.update { it.copy(defaultSortOption = sortOption) } }
        override suspend fun setAutoPlaySingleResult(enabled: Boolean) { state.update { it.copy(autoPlaySingleResult = enabled) } }
    }

    private fun sampleVideo(id: Long, durationMs: Long) = VideoItem(
        id = id,
        contentUriString = "content://media/external/video/media/$id",
        displayName = "video_$id.mp4",
        durationMs = durationMs,
        dateEffectiveMs = 1_700_000_000_000L + id * 1000L,
        bucketName = "Camera",
        relativePath = "DCIM/Camera/",
        sizeBytes = 2048L,
        mimeType = "video/mp4"
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun rapidTyping_debouncesAndProducesFinalValidResults() = runTest {
        val repo = FakeVideoRepository(
            listOf(
                sampleVideo(1, 7_000L),
                sampleVideo(2, 455_000L),
                sampleVideo(3, 456_000L)
            )
        )
        val prefs = FakePreferencesRepository()
        val vm = MainViewModel(repo, prefs, testDispatcher, inputDebounceMs = 140L)
        vm.updateAccessLevel(MediaAccessLevel.FULL)
        advanceUntilIdle()

        vm.onSingleInputChanged("7")
        advanceTimeBy(50L)
        vm.onSingleInputChanged("73")
        advanceTimeBy(50L)
        vm.onSingleInputChanged("735")
        advanceTimeBy(200L)
        advanceUntilIdle()

        assertEquals("735", vm.uiState.value.singleInput)
        assertTrue(vm.uiState.value.singleParseResult is DurationParseResult.Valid)
        assertEquals(listOf(2L, 3L), vm.uiState.value.results.map { it.video.id })
    }

    @Test
    fun autoPlaySingleResult_onlyTriggersOnExplicitSubmit_neverWhileTyping() = runTest {
        val repo = FakeVideoRepository(listOf(sampleVideo(42, 455_000L)))
        val prefs = FakePreferencesRepository(UserPreferences(autoPlaySingleResult = true))
        val vm = MainViewModel(repo, prefs, testDispatcher, inputDebounceMs = 100L)
        vm.updateAccessLevel(MediaAccessLevel.FULL)
        advanceUntilIdle()

        // Typing should NOT auto-play even though 1 result matched
        vm.onSingleInputChanged("735")
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.results.size)
        assertEquals(AppDestination.Search, vm.uiState.value.destination)

        // Explicit submit SHOULD auto-play
        vm.submitSearch()
        advanceUntilIdle()
        assertEquals(AppDestination.Player(repo.videos.first()), vm.uiState.value.destination)

        // Returning from player preserves search query and results
        vm.navigateBackToSearch()
        advanceUntilIdle()
        assertEquals(AppDestination.Search, vm.uiState.value.destination)
        assertEquals("735", vm.uiState.value.singleInput)
        assertEquals(1, vm.uiState.value.results.size)
    }

    @Test
    fun toleranceChange_persistsAndImmediatelyRefreshesResults() = runTest {
        val repo = FakeVideoRepository(
            listOf(
                sampleVideo(1, 455_000L), // 07:35
                sampleVideo(2, 460_000L)  // 07:40
            )
        )
        val prefs = FakePreferencesRepository()
        val vm = MainViewModel(repo, prefs, testDispatcher, inputDebounceMs = 0L)
        vm.updateAccessLevel(MediaAccessLevel.FULL)
        advanceUntilIdle()

        vm.onSingleInputChanged("735")
        advanceUntilIdle()
        assertEquals(listOf(1L), vm.uiState.value.results.map { it.video.id })

        vm.setTolerance(Tolerance.PlusMinus5s)
        advanceUntilIdle()
        assertEquals(Tolerance.PlusMinus5s, prefs.current.lastSelectedTolerance)
        assertEquals(listOf(1L, 2L), vm.uiState.value.results.map { it.video.id })
    }

    @Test
    fun permissionDeniedAndRevoked_clearsLibraryAndRestoresOnGrant() = runTest {
        val repo = FakeVideoRepository(listOf(sampleVideo(1, 15_000L)))
        val prefs = FakePreferencesRepository()
        val vm = MainViewModel(repo, prefs, testDispatcher, inputDebounceMs = 0L)

        vm.updateAccessLevel(MediaAccessLevel.DENIED)
        advanceUntilIdle()
        assertEquals(0, vm.uiState.value.totalIndexedVideos)

        vm.updateAccessLevel(MediaAccessLevel.PARTIAL)
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.totalIndexedVideos)
        assertEquals(MediaAccessLevel.PARTIAL, vm.uiState.value.accessLevel)

        vm.onSingleInputChanged("15")
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.results.size)

        // Permission revoked in system settings
        vm.updateAccessLevel(MediaAccessLevel.DENIED)
        advanceUntilIdle()
        assertEquals(0, vm.uiState.value.totalIndexedVideos)
        assertTrue(vm.uiState.value.results.isEmpty())
    }

    @Test
    fun externalDeletion_refreshesOnMediaChangeAndErrorReturn() = runTest {
        val repo = FakeVideoRepository(listOf(sampleVideo(1, 15_000L)))
        val prefs = FakePreferencesRepository()
        val vm = MainViewModel(repo, prefs, testDispatcher, inputDebounceMs = 0L)
        vm.updateAccessLevel(MediaAccessLevel.FULL)
        advanceUntilIdle()

        vm.onSingleInputChanged("15")
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.results.size)

        // Simulate video deleted outside app
        repo.videos = emptyList()
        vm.navigateBackToSearch(refreshAfterError = true)
        advanceUntilIdle()
        assertEquals(0, vm.uiState.value.totalIndexedVideos)
        assertTrue(vm.uiState.value.results.isEmpty())
    }

    @Test
    fun emptyAndInvalidInput_neverTriggerFalsePositiveSearch() = runTest {
        val repo = FakeVideoRepository(listOf(sampleVideo(1, 0L), sampleVideo(2, 480_000L)))
        val prefs = FakePreferencesRepository()
        val vm = MainViewModel(repo, prefs, testDispatcher, inputDebounceMs = 0L)
        vm.updateAccessLevel(MediaAccessLevel.FULL)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.hasActiveQuery)
        assertTrue(vm.uiState.value.results.isEmpty())

        // 760 is invalid seconds -> must NOT convert to 08:00 (480_000L)
        vm.onSingleInputChanged("760")
        advanceUntilIdle()
        assertEquals(DurationParseResult.InvalidSeconds(60), vm.uiState.value.singleParseResult)
        assertFalse(vm.uiState.value.hasActiveQuery)
        assertTrue(vm.uiState.value.results.isEmpty())
    }

    @Test
    fun rangeMode_handlesReverseAndValidInterval() = runTest {
        val repo = FakeVideoRepository(
            listOf(
                sampleVideo(1, 410_000L), // 06:50
                sampleVideo(2, 420_000L), // 07:00
                sampleVideo(3, 430_000L)  // 07:10
            )
        )
        val prefs = FakePreferencesRepository()
        val vm = MainViewModel(repo, prefs, testDispatcher, inputDebounceMs = 0L)
        vm.updateAccessLevel(MediaAccessLevel.FULL)
        advanceUntilIdle()

        vm.setSearchMode(SearchMode.RANGE)
        vm.onRangeMinChanged("710")
        vm.onRangeMaxChanged("650")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.rangeReverseError != null)
        assertTrue(vm.uiState.value.results.isEmpty())

        vm.onRangeMinChanged("650")
        vm.onRangeMaxChanged("710")
        advanceUntilIdle()
        assertEquals(null, vm.uiState.value.rangeReverseError)
        assertEquals(listOf(1L, 2L, 3L), vm.uiState.value.results.map { it.video.id })
    }
}
