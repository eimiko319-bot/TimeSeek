package com.timeseek.app.domain.parser

import com.timeseek.app.domain.model.DurationValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DurationParserTest {

    @Test
    fun parse_allSpecificationExamples_matchExactly() {
        val expected = listOf(
            "7" to "00:07",
            "35" to "00:35",
            "59" to "00:59",
            "100" to "01:00",
            "120" to "01:20",
            "700" to "07:00",
            "735" to "07:35",
            "1234" to "12:34",
            "5959" to "59:59",
            "10000" to "01:00:00",
            "10230" to "01:02:30",
            "123456" to "12:34:56"
        )

        for ((input, formatted) in expected) {
            val result = DurationParser.parse(input)
            assertTrue("Expected Valid for '$input', got $result", result is DurationParseResult.Valid)
            val duration = (result as DurationParseResult.Valid).duration
            assertEquals("Mismatch for '$input'", formatted, duration.formatted())
        }
    }

    @Test
    fun parse_735_isSevenMinutesThirtyFiveSeconds_not735Seconds() {
        val result = DurationParser.parse("735") as DurationParseResult.Valid
        assertEquals(DurationValue(hours = 0, minutes = 7, seconds = 35), result.duration)
        assertEquals(455L, result.duration.totalSeconds)
        assertNotEquals(735L, result.duration.totalSeconds)
    }

    @Test
    fun parse_invalidSeconds_rejectedWithoutCarryOver() {
        val cases = listOf(
            "60" to 60,
            "99" to 99,
            "760" to 60,
            "199" to 99,
            "10060" to 60
        )
        for ((input, invalidSec) in cases) {
            val result = DurationParser.parse(input)
            assertEquals("Expected InvalidSeconds for '$input'", DurationParseResult.InvalidSeconds(invalidSec), result)
        }
    }

    @Test
    fun parse_invalidMinutes_rejectedWithoutCarryOver() {
        val cases = listOf(
            "6000" to 60,
            "9959" to 99,
            "16000" to 60,
            "126030" to 60
        )
        for ((input, invalidMin) in cases) {
            val result = DurationParser.parse(input)
            assertEquals("Expected InvalidMinutes for '$input'", DurationParseResult.InvalidMinutes(invalidMin), result)
        }
    }

    @Test
    fun parse_invalidMinutesAndSeconds_rejectedExplicitly() {
        val result = DurationParser.parse("16075")
        assertEquals(DurationParseResult.InvalidMinutesAndSeconds(60, 75), result)
    }

    @Test
    fun parse_emptyInput_returnsEmpty() {
        assertEquals(DurationParseResult.Empty, DurationParser.parse(""))
    }

    @Test
    fun parse_overlongInput_returnsTooLong() {
        assertEquals(DurationParseResult.TooLong(7), DurationParser.parse("1234567"))
        assertEquals(DurationParseResult.TooLong(8), DurationParser.parse("00000000"))
    }

    @Test
    fun parse_invalidCharacters_returnsInvalidCharacters() {
        val invalid = listOf("1:20", "7.35", "7 35", "abc", "-15", "+30")
        for (input in invalid) {
            assertEquals("Expected InvalidCharacters for '$input'", DurationParseResult.InvalidCharacters, DurationParser.parse(input))
        }
    }

    @Test
    fun parse_leadingZerosAndNumericBoundaries() {
        assertEquals(DurationValue(0, 0, 0), (DurationParser.parse("0") as DurationParseResult.Valid).duration)
        assertEquals(DurationValue(0, 0, 0), (DurationParser.parse("00") as DurationParseResult.Valid).duration)
        assertEquals(DurationValue(0, 0, 0), (DurationParser.parse("000000") as DurationParseResult.Valid).duration)
        assertEquals(DurationValue(0, 0, 7), (DurationParser.parse("007") as DurationParseResult.Valid).duration)
        assertEquals(DurationValue(0, 7, 35), (DurationParser.parse("000735") as DurationParseResult.Valid).duration)
        assertEquals(DurationValue(99, 59, 59), (DurationParser.parse("995959") as DurationParseResult.Valid).duration)
        assertEquals("99:59:59", (DurationParser.parse("995959") as DurationParseResult.Valid).duration.formatted())
    }

    @Test
    fun sanitizeDigits_stripsNonDigitsAndCapsAtSix() {
        assertEquals("735", DurationParser.sanitizeDigits("7:35"))
        assertEquals("123456", DurationParser.sanitizeDigits("12:34:56:78"))
        assertEquals("", DurationParser.sanitizeDigits("abc:--"))
        assertEquals("007", DurationParser.sanitizeDigits(" 007s "))
    }
}
