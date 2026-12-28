package com.timeseek.app.domain.parser

import java.util.Locale
import kotlin.math.abs

object DurationFormatter {

    /**
     * Unified integer-second conversion rule used across display, exact match, and range search.
     *
     * Uses half-up rounding to nearest second:
     * - [0ms, 499ms] -> 0s
     * - [S*1000 - 500ms, S*1000 + 499ms] -> S seconds (for S >= 1)
     */
    fun toDisplaySeconds(durationMs: Long): Long {
        val safeMs = durationMs.coerceAtLeast(0L)
        return (safeMs + 500L) / 1000L
    }

    fun formatSeconds(totalSeconds: Long): String {
        val safe = totalSeconds.coerceAtLeast(0L)
        val hours = safe / 3600L
        val minutes = (safe % 3600L) / 60L
        val seconds = safe % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatMillis(durationMs: Long): String {
        return formatSeconds(toDisplaySeconds(durationMs))
    }

    /**
     * Formats signed millisecond difference between a video's actual duration and the target duration.
     */
    fun formatSignedDiff(signedDiffMs: Long, exactLabel: String): String {
        val absMs = abs(signedDiffMs)
        val tenths = (absMs + 50L) / 100L
        if (tenths == 0L) {
            return exactLabel
        }
        val sign = if (signedDiffMs > 0L) "+" else "-"
        if (tenths < 600L) {
            val wholeSec = tenths / 10L
            val frac = tenths % 10L
            return if (frac == 0L) {
                "${sign}${wholeSec}s"
            } else {
                "${sign}${wholeSec}.${frac}s"
            }
        }
        val totalSec = (absMs + 500L) / 1000L
        val hours = totalSec / 3600L
        val minutes = (totalSec % 3600L) / 60L
        val seconds = totalSec % 60L
        return when {
            hours > 0L && seconds > 0L -> "${sign}${hours}h ${minutes}m ${seconds}s"
            hours > 0L && minutes > 0L -> "${sign}${hours}h ${minutes}m"
            hours > 0L -> "${sign}${hours}h"
            seconds > 0L -> "${sign}${minutes}m ${seconds}s"
            else -> "${sign}${minutes}m"
        }
    }
}
