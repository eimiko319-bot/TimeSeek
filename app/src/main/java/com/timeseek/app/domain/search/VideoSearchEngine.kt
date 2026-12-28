package com.timeseek.app.domain.search

import com.timeseek.app.domain.model.DurationValue
import com.timeseek.app.domain.model.SearchResultItem
import com.timeseek.app.domain.model.SortOption
import com.timeseek.app.domain.model.Tolerance
import com.timeseek.app.domain.model.VideoItem
import com.timeseek.app.domain.parser.DurationFormatter
import kotlin.math.abs

data class SearchBounds(
    val minMs: Long,
    val maxMs: Long,
    val minDisplaySeconds: Long,
    val maxDisplaySeconds: Long,
    val isExactDisplayMatch: Boolean
)

sealed class RangeSearchOutcome {
    data class ReverseRange(
        val minDuration: DurationValue,
        val maxDuration: DurationValue
    ) : RangeSearchOutcome()

    data class Success(
        val results: List<SearchResultItem>,
        val minDisplaySeconds: Long,
        val maxDisplaySeconds: Long
    ) : RangeSearchOutcome()
}

object VideoSearchEngine {

    /**
     * Computes the effective search boundaries for single-duration search:
     * - Exact: matches videos whose unified displayed integer seconds equal [target.totalSeconds],
     *   corresponding to millisecond range [(targetMs - 500).coerceAtLeast(0), targetMs + 499].
     * - Fuzzy / Custom: matches videos whose raw MediaStore millisecond duration satisfies
     *   |durationMs - targetMs| <= toleranceMs with lower bound clamped to 0 (inclusive).
     */
    fun computeSingleBounds(target: DurationValue, tolerance: Tolerance): SearchBounds {
        return when (tolerance) {
            is Tolerance.Exact -> {
                val minMs = (target.totalMillis - 500L).coerceAtLeast(0L)
                val maxMs = target.totalMillis + 499L
                SearchBounds(
                    minMs = minMs,
                    maxMs = maxMs,
                    minDisplaySeconds = target.totalSeconds,
                    maxDisplaySeconds = target.totalSeconds,
                    isExactDisplayMatch = true
                )
            }
            else -> {
                val tolMs = tolerance.toleranceMillis
                val minMs = (target.totalMillis - tolMs).coerceAtLeast(0L)
                val maxMs = target.totalMillis + tolMs
                val minSec = (target.totalSeconds - tolerance.toleranceSeconds).coerceAtLeast(0L)
                val maxSec = target.totalSeconds + tolerance.toleranceSeconds
                SearchBounds(
                    minMs = minMs,
                    maxMs = maxMs,
                    minDisplaySeconds = minSec,
                    maxDisplaySeconds = maxSec,
                    isExactDisplayMatch = false
                )
            }
        }
    }

    /**
     * Executes single-duration search against [videos].
     */
    fun searchSingle(
        videos: List<VideoItem>,
        target: DurationValue,
        tolerance: Tolerance,
        sortOption: SortOption
    ): List<SearchResultItem> {
        val targetMs = target.totalMillis
        val bounds = computeSingleBounds(target, tolerance)

        val matched = videos.asSequence()
            .filter { video ->
                val durationMs = video.durationMs.coerceAtLeast(0L)
                if (bounds.isExactDisplayMatch) {
                    DurationFormatter.toDisplaySeconds(durationMs) == target.totalSeconds
                } else {
                    durationMs in bounds.minMs..bounds.maxMs
                }
            }
            .map { video ->
                val signedDiff = video.durationMs - targetMs
                SearchResultItem(
                    video = video,
                    signedDiffMs = signedDiff,
                    absDiffMs = abs(signedDiff)
                )
            }
            .toList()

        return sortResults(matched, sortOption)
    }

    /**
     * Executes interval/range search strictly between [minDuration] and [maxDuration] inclusive,
     * with NO additional tolerance applied.
     *
     * Boundary rule: uses the unified integer-second display rule [DurationFormatter.toDisplaySeconds],
     * matching every video whose displayed duration is in [minDuration.totalSeconds..maxDuration.totalSeconds]
     * (equivalently raw duration in [(minMs - 500).coerceAtLeast(0)..maxMs + 499]).
     * This ensures exact consistency with single-duration Exact Match when min == max.
     */
    fun searchRange(
        videos: List<VideoItem>,
        minDuration: DurationValue,
        maxDuration: DurationValue,
        sortOption: SortOption = SortOption.DURATION_ASC
    ): RangeSearchOutcome {
        if (minDuration.totalSeconds > maxDuration.totalSeconds) {
            return RangeSearchOutcome.ReverseRange(minDuration, maxDuration)
        }

        val minSec = minDuration.totalSeconds
        val maxSec = maxDuration.totalSeconds
        val effectiveSort = if (sortOption == SortOption.CLOSEST_MATCH) {
            SortOption.DURATION_ASC
        } else {
            sortOption
        }

        val matched = videos.asSequence()
            .filter { video ->
                val displaySec = DurationFormatter.toDisplaySeconds(video.durationMs)
                displaySec in minSec..maxSec
            }
            .map { video ->
                SearchResultItem(
                    video = video,
                    signedDiffMs = null,
                    absDiffMs = null
                )
            }
            .toList()

        return RangeSearchOutcome.Success(
            results = sortResults(matched, effectiveSort),
            minDisplaySeconds = minSec,
            maxDisplaySeconds = maxSec
        )
    }

    fun sortResults(
        items: List<SearchResultItem>,
        sortOption: SortOption
    ): List<SearchResultItem> {
        val comparator = when (sortOption) {
            SortOption.CLOSEST_MATCH -> compareBy<SearchResultItem>(
                { it.absDiffMs ?: Long.MAX_VALUE },
                { -it.video.dateEffectiveMs },
                { -it.video.id }
            )
            SortOption.DURATION_ASC -> compareBy<SearchResultItem>(
                { it.video.durationMs },
                { -it.video.dateEffectiveMs },
                { -it.video.id }
            )
            SortOption.DURATION_DESC -> compareBy<SearchResultItem>(
                { -it.video.durationMs },
                { -it.video.dateEffectiveMs },
                { -it.video.id }
            )
            SortOption.NEWEST_FIRST -> compareBy<SearchResultItem>(
                { -it.video.dateEffectiveMs },
                { it.absDiffMs ?: Long.MAX_VALUE },
                { -it.video.id }
            )
            SortOption.OLDEST_FIRST -> compareBy<SearchResultItem>(
                { it.video.dateEffectiveMs },
                { it.absDiffMs ?: Long.MAX_VALUE },
                { -it.video.id }
            )
        }
        return items.sortedWith(comparator)
    }
}
