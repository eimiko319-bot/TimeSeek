package com.timeseek.app.domain.search

import com.timeseek.app.domain.model.DurationValue
import com.timeseek.app.domain.model.SortOption
import com.timeseek.app.domain.model.Tolerance
import com.timeseek.app.domain.model.ToleranceUnit
import com.timeseek.app.domain.model.VideoItem
import com.timeseek.app.domain.parser.DurationFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoSearchEngineTest {

    private fun video(
        id: Long,
        durationMs: Long,
        dateMs: Long = 1_700_000_000_000L,
        name: String = "VID_$id.mp4"
    ) = VideoItem(
        id = id,
        contentUriString = "content://media/external/video/media/$id",
        displayName = name,
        durationMs = durationMs,
        dateEffectiveMs = dateMs,
        bucketName = "Camera",
        relativePath = "DCIM/Camera/",
        sizeBytes = 1024L * 1024L,
        mimeType = "video/mp4"
    )

    @Test
    fun exactSearch_matchesByUnifiedDisplaySecond_notRawMillisecondEquality() {
        val target = DurationValue(0, 7, 35) // 455_000 ms
        val videos = listOf(
            video(1, 454_499L), // displays 07:34 -> exclude
            video(2, 454_500L), // displays 07:35 -> include
            video(3, 455_000L), // displays 07:35 -> include
            video(4, 455_499L), // displays 07:35 -> include
            video(5, 455_500L)  // displays 07:36 -> exclude
        )

        val results = VideoSearchEngine.searchSingle(
            videos = videos,
            target = target,
            tolerance = Tolerance.Exact,
            sortOption = SortOption.CLOSEST_MATCH
        )

        assertEquals(listOf(3L, 4L, 2L), results.map { it.video.id })
        assertTrue(results.all { DurationFormatter.formatMillis(it.video.durationMs) == "07:35" })
    }

    @Test
    fun fuzzySearch_allPresetsAndMillisecondInclusiveBoundaries() {
        val target = DurationValue(0, 7, 35) // 455_000 ms
        val presets = listOf(
            Tolerance.PlusMinus1s to 1_000L,
            Tolerance.PlusMinus3s to 3_000L,
            Tolerance.PlusMinus5s to 5_000L,
            Tolerance.PlusMinus10s to 10_000L,
            Tolerance.PlusMinus20s to 20_000L,
            Tolerance.PlusMinus30s to 30_000L,
            Tolerance.PlusMinus1m to 60_000L
        )

        for ((tolerance, tolMs) in presets) {
            val minBoundary = target.totalMillis - tolMs
            val maxBoundary = target.totalMillis + tolMs
            val videos = listOf(
                video(1, minBoundary - 1L),
                video(2, minBoundary),
                video(3, target.totalMillis),
                video(4, maxBoundary),
                video(5, maxBoundary + 1L)
            )
            val results = VideoSearchEngine.searchSingle(
                videos = videos,
                target = target,
                tolerance = tolerance,
                sortOption = SortOption.DURATION_ASC
            )
            assertEquals("Boundary mismatch for $tolerance", listOf(2L, 3L, 4L), results.map { it.video.id })
        }
    }

    @Test
    fun customTolerance_secondsAndMinutes() {
        val target = DurationValue(0, 5, 0) // 300_000 ms
        val videos = listOf(
            video(1, 254_999L),
            video(2, 255_000L), // -45s
            video(3, 345_000L), // +45s
            video(4, 345_001L),
            video(5, 180_000L), // -2m
            video(6, 420_000L), // +2m
            video(7, 420_001L)
        )

        val secRes = VideoSearchEngine.searchSingle(
            videos = videos,
            target = target,
            tolerance = Tolerance.Custom(45L, ToleranceUnit.SECONDS),
            sortOption = SortOption.DURATION_ASC
        )
        assertEquals(listOf(2L, 3L), secRes.map { it.video.id })

        val minRes = VideoSearchEngine.searchSingle(
            videos = videos,
            target = target,
            tolerance = Tolerance.Custom(2L, ToleranceUnit.MINUTES),
            sortOption = SortOption.DURATION_ASC
        )
        assertEquals(listOf(5L, 1L, 2L, 3L, 4L, 6L), minRes.map { it.video.id })
    }

    @Test
    fun closestMatchSorting_matchesSpecificationOrder() {
        // Target 735 (07:35 = 455s), tolerance ±20s
        val target = DurationValue(0, 7, 35)
        val videos = listOf(
            video(1, 475_000L), // 07:55 (+20s)
            video(2, 440_000L), // 07:20 (-15s)
            video(3, 463_000L), // 07:43 (+8s)
            video(4, 450_000L), // 07:30 (-5s)
            video(5, 457_000L), // 07:37 (+2s)
            video(6, 454_000L), // 07:34 (-1s)
            video(7, 455_000L)  // 07:35 (0s)
        )

        val results = VideoSearchEngine.searchSingle(
            videos = videos,
            target = target,
            tolerance = Tolerance.PlusMinus20s,
            sortOption = SortOption.CLOSEST_MATCH
        )

        assertEquals(
            listOf("07:35", "07:34", "07:37", "07:30", "07:43", "07:20", "07:55"),
            results.map { DurationFormatter.formatMillis(it.video.durationMs) }
        )
    }

    @Test
    fun equalDiffTieBreaker_prefersNewerDateAndStableById() {
        val target = DurationValue(0, 1, 0) // 60_000 ms
        val videos = listOf(
            video(10, 59_000L, dateMs = 1000L), // diff 1s, older
            video(11, 61_000L, dateMs = 3000L), // diff 1s, newest
            video(12, 59_000L, dateMs = 2000L), // diff 1s, middle
            video(13, 61_000L, dateMs = 2000L)  // diff 1s, same date as id=12 -> higher id wins stably
        )

        val results = VideoSearchEngine.searchSingle(
            videos = videos,
            target = target,
            tolerance = Tolerance.PlusMinus5s,
            sortOption = SortOption.CLOSEST_MATCH
        )

        assertEquals(listOf(11L, 13L, 12L, 10L), results.map { it.video.id })
    }

    @Test
    fun lowerBound_neverNegative() {
        val target = DurationValue(0, 0, 2) // 00:02
        val bounds = VideoSearchEngine.computeSingleBounds(target, Tolerance.PlusMinus10s)
        assertEquals(0L, bounds.minMs)
        assertEquals(12_000L, bounds.maxMs)
        assertEquals(0L, bounds.minDisplaySeconds)
        assertEquals(12L, bounds.maxDisplaySeconds)

        val videos = listOf(
            video(1, 0L),
            video(2, 12_000L),
            video(3, 12_001L)
        )
        val results = VideoSearchEngine.searchSingle(
            videos = videos,
            target = target,
            tolerance = Tolerance.PlusMinus10s,
            sortOption = SortOption.DURATION_ASC
        )
        assertEquals(listOf(1L, 2L), results.map { it.video.id })
    }

    @Test
    fun rangeSearch_strictNoTolerance_defaultDurationAsc_noTargetDiff() {
        val minDur = DurationValue(0, 6, 50) // 410s = 410_000ms
        val maxDur = DurationValue(0, 7, 10) // 430s = 430_000ms
        val videos = listOf(
            video(1, 409_499L), // displays 06:49 -> excluded
            video(2, 409_500L), // displays 06:50 -> included
            video(3, 420_000L), // displays 07:00 -> included
            video(4, 430_499L), // displays 07:10 -> included
            video(5, 430_500L)  // displays 07:11 -> excluded
        )

        val outcome = VideoSearchEngine.searchRange(videos, minDur, maxDur)
        assertTrue(outcome is RangeSearchOutcome.Success)
        val success = outcome as RangeSearchOutcome.Success
        assertEquals(listOf(2L, 3L, 4L), success.results.map { it.video.id })
        assertTrue(success.results.all { it.signedDiffMs == null && it.absDiffMs == null })
    }

    @Test
    fun rangeSearch_reverseRange_returnsErrorOutcome() {
        val outcome = VideoSearchEngine.searchRange(
            videos = listOf(video(1, 420_000L)),
            minDuration = DurationValue(0, 7, 10),
            maxDuration = DurationValue(0, 6, 50)
        )
        assertTrue(outcome is RangeSearchOutcome.ReverseRange)
    }

    @Test
    fun allSortOptions_andNoMatch() {
        val target = DurationValue(0, 1, 0)
        val videos = listOf(
            video(1, 58_000L, dateMs = 3000L),
            video(2, 60_000L, dateMs = 1000L),
            video(3, 63_000L, dateMs = 2000L)
        )

        assertEquals(
            listOf(1L, 2L, 3L),
            VideoSearchEngine.searchSingle(videos, target, Tolerance.PlusMinus5s, SortOption.DURATION_ASC).map { it.video.id }
        )
        assertEquals(
            listOf(3L, 2L, 1L),
            VideoSearchEngine.searchSingle(videos, target, Tolerance.PlusMinus5s, SortOption.DURATION_DESC).map { it.video.id }
        )
        assertEquals(
            listOf(1L, 3L, 2L),
            VideoSearchEngine.searchSingle(videos, target, Tolerance.PlusMinus5s, SortOption.NEWEST_FIRST).map { it.video.id }
        )
        assertEquals(
            listOf(2L, 3L, 1L),
            VideoSearchEngine.searchSingle(videos, target, Tolerance.PlusMinus5s, SortOption.OLDEST_FIRST).map { it.video.id }
        )

        val noMatch = VideoSearchEngine.searchSingle(videos, DurationValue(0, 10, 0), Tolerance.PlusMinus5s, SortOption.CLOSEST_MATCH)
        assertTrue(noMatch.isEmpty())
    }

    @Test
    fun largeLibrary_10000Videos_searchesAccuratelyAndQuickly() {
        val largeList = (1L..10_000L).map { idx ->
            video(id = idx, durationMs = idx * 1_000L, dateMs = idx * 100L)
        }
        val results = VideoSearchEngine.searchSingle(
            videos = largeList,
            target = DurationValue(0, 7, 35), // 455s
            tolerance = Tolerance.PlusMinus5s,
            sortOption = SortOption.CLOSEST_MATCH
        )
        assertEquals(11, results.size) // 450s..460s inclusive
        assertEquals(455L, results.first().video.id)
    }
}
