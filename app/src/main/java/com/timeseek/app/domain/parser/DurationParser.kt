package com.timeseek.app.domain.parser

import com.timeseek.app.domain.model.DurationValue

sealed class DurationParseResult {
    data object Empty : DurationParseResult()
    data class Valid(val duration: DurationValue) : DurationParseResult()
    data class InvalidSeconds(val seconds: Int) : DurationParseResult()
    data class InvalidMinutes(val minutes: Int) : DurationParseResult()
    data class InvalidMinutesAndSeconds(val minutes: Int, val seconds: Int) : DurationParseResult()
    data class TooLong(val length: Int) : DurationParseResult()
    data object InvalidCharacters : DurationParseResult()
}

object DurationParser {
    const val MAX_DIGITS: Int = 6

    /**
     * Filters raw text from keyboard or clipboard so the input field only accepts ASCII digits
     * up to [MAX_DIGITS].
     */
    fun sanitizeDigits(raw: String, maxDigits: Int = MAX_DIGITS): String {
        val sb = StringBuilder(minOf(raw.length, maxDigits))
        for (ch in raw) {
            if (ch in '0'..'9') {
                sb.append(ch)
                if (sb.length >= maxDigits) break
            }
        }
        return sb.toString()
    }

    /**
     * Parses a pure-digit duration string from right to left (HHMMSS):
     * - rightmost 2 digits -> seconds (00..59)
     * - middle 2 digits -> minutes (00..59)
     * - leftmost 2 digits -> hours (00..99)
     *
     * Shorter inputs are left-padded with zeros (e.g. "735" -> "000735" -> 07:35, never 735s).
     * Invalid minute or second fields (>= 60) are rejected explicitly without carrying over.
     */
    fun parse(rawInput: String): DurationParseResult {
        if (rawInput.isEmpty()) {
            return DurationParseResult.Empty
        }
        if (rawInput.any { it !in '0'..'9' }) {
            return DurationParseResult.InvalidCharacters
        }
        if (rawInput.length > MAX_DIGITS) {
            return DurationParseResult.TooLong(rawInput.length)
        }

        val padded = rawInput.padStart(MAX_DIGITS, '0')
        val hours = padded.substring(0, 2).toInt()
        val minutes = padded.substring(2, 4).toInt()
        val seconds = padded.substring(4, 6).toInt()

        val minutesInvalid = minutes > 59
        val secondsInvalid = seconds > 59

        return when {
            minutesInvalid && secondsInvalid ->
                DurationParseResult.InvalidMinutesAndSeconds(minutes, seconds)
            minutesInvalid ->
                DurationParseResult.InvalidMinutes(minutes)
            secondsInvalid ->
                DurationParseResult.InvalidSeconds(seconds)
            else ->
                DurationParseResult.Valid(DurationValue(hours, minutes, seconds))
        }
    }
}
