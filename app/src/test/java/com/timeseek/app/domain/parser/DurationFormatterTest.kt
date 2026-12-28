package com.timeseek.app.domain.parser

import com.timeseek.app.domain.model.Tolerance
import com.timeseek.app.domain.model.ToleranceUnit
import org.junit.Assert.assertEquals
import org.junit.Test

class DurationFormatterTest {

    @Test
    fun toDisplaySeconds_halfUpRoundingBoundaries() {
        assertEquals(0L, DurationFormatter.toDisplaySeconds(-500L))
        assertEquals(0L, DurationFormatter.toDisplaySeconds(0L))
        assertEquals(0L, DurationFormatter.toDisplaySeconds(499L))
        assertEquals(1L, DurationFormatter.toDisplaySeconds(500L))
        assertEquals(454L, DurationFormatter.toDisplaySeconds(454_499L))
        assertEquals(455L, DurationFormatter.toDisplaySeconds(454_500L))
        assertEquals(455L, DurationFormatter.toDisplaySeconds(455_000L))
        assertEquals(455L, DurationFormatter.toDisplaySeconds(455_499L))
        assertEquals(456L, DurationFormatter.toDisplaySeconds(455_500L))
    }

    @Test
    fun formatMillis_usesUnifiedDisplaySeconds() {
        assertEquals("00:00", DurationFormatter.formatMillis(0L))
        assertEquals("00:07", DurationFormatter.formatMillis(7_200L))
        assertEquals("07:35", DurationFormatter.formatMillis(454_800L))
        assertEquals("01:02:30", DurationFormatter.formatMillis(3_750_000L))
    }

    @Test
    fun formatSignedDiff_formatsExactSubSecondSecondsAndMinutes() {
        assertEquals("Exact", DurationFormatter.formatSignedDiff(0L, "Exact"))
        assertEquals("Exact", DurationFormatter.formatSignedDiff(49L, "Exact"))
        assertEquals("Exact", DurationFormatter.formatSignedDiff(-49L, "Exact"))
        assertEquals("+0.5s", DurationFormatter.formatSignedDiff(500L, "Exact"))
        assertEquals("-1.2s", DurationFormatter.formatSignedDiff(-1_200L, "Exact"))
        assertEquals("+1s", DurationFormatter.formatSignedDiff(1_000L, "Exact"))
        assertEquals("-20s", DurationFormatter.formatSignedDiff(-20_000L, "Exact"))
        assertEquals("+1m", DurationFormatter.formatSignedDiff(60_000L, "Exact"))
        assertEquals("+1m 5s", DurationFormatter.formatSignedDiff(65_000L, "Exact"))
        assertEquals("-1h", DurationFormatter.formatSignedDiff(-3_600_000L, "Exact"))
    }

    @Test
    fun tolerance_serializationRoundTrip() {
        val all = Tolerance.ORDERED_PRESETS + listOf(
            Tolerance.Custom(45L, ToleranceUnit.SECONDS),
            Tolerance.Custom(3L, ToleranceUnit.MINUTES)
        )
        for (tol in all) {
            assertEquals(tol, Tolerance.deserialize(tol.serialize()))
        }
        assertEquals(Tolerance.DEFAULT, Tolerance.deserialize(null))
        assertEquals(Tolerance.DEFAULT, Tolerance.deserialize("INVALID"))
    }
}
