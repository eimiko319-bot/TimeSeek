package com.timeseek.app.domain.model

import java.util.Locale

data class DurationValue(
    val hours: Int,
    val minutes: Int,
    val seconds: Int
) : Comparable<DurationValue> {
    init {
        require(hours in 0..99) { "Hours must be in 0..99, was $hours" }
        require(minutes in 0..59) { "Minutes must be in 0..59, was $minutes" }
        require(seconds in 0..59) { "Seconds must be in 0..59, was $seconds" }
    }

    val totalSeconds: Long
        get() = hours * 3600L + minutes * 60L + seconds

    val totalMillis: Long
        get() = totalSeconds * 1000L

    fun formatted(): String {
        return if (hours > 0) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    override fun compareTo(other: DurationValue): Int {
        return totalSeconds.compareTo(other.totalSeconds)
    }

    companion object {
        fun fromTotalSeconds(totalSeconds: Long): DurationValue {
            val safe = totalSeconds.coerceAtLeast(0L)
            val h = (safe / 3600L).coerceAtMost(99L).toInt()
            val rem = safe % 3600L
            val m = (rem / 60L).toInt()
            val s = (rem % 60L).toInt()
            return DurationValue(h, m, s)
        }
    }
}
