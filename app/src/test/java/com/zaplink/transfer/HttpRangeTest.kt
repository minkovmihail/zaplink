package com.zaplink.transfer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HttpRangeTest {

    @Test
    fun absentHeaderServesWholeFile() {
        assertEquals(HttpRange.NoRange, parseHttpRange(null, 100))
        assertEquals(HttpRange.NoRange, parseHttpRange("", 100))
        assertEquals(HttpRange.NoRange, parseHttpRange("   ", 100))
    }

    @Test
    fun explicitStartAndEnd() {
        assertEquals(HttpRange.Satisfiable(0, 9), parseHttpRange("bytes=0-9", 100))
        assertEquals(HttpRange.Satisfiable(10, 19), parseHttpRange("bytes=10-19", 100))
        assertEquals(HttpRange.Satisfiable(99, 99), parseHttpRange("bytes=99-99", 100))
    }

    @Test
    fun openEndedRangeRunsToLastByte() {
        assertEquals(HttpRange.Satisfiable(50, 99), parseHttpRange("bytes=50-", 100))
        assertEquals(HttpRange.Satisfiable(0, 99), parseHttpRange("bytes=0-", 100))
    }

    @Test
    fun endBeyondFileIsClamped() {
        assertEquals(HttpRange.Satisfiable(90, 99), parseHttpRange("bytes=90-9999", 100))
    }

    @Test
    fun suffixRangeTakesLastBytes() {
        assertEquals(HttpRange.Satisfiable(90, 99), parseHttpRange("bytes=-10", 100))
        // Suffix longer than the file serves the whole file.
        assertEquals(HttpRange.Satisfiable(0, 99), parseHttpRange("bytes=-1000", 100))
    }

    @Test
    fun startAtOrBeyondFileSizeIsUnsatisfiable() {
        assertTrue(parseHttpRange("bytes=100-", 100) is HttpRange.Unsatisfiable)
        assertTrue(parseHttpRange("bytes=100-101", 100) is HttpRange.Unsatisfiable)
        assertTrue(parseHttpRange("bytes=9999-", 100) is HttpRange.Unsatisfiable)
    }

    @Test
    fun startAfterEndIsUnsatisfiable() {
        assertTrue(parseHttpRange("bytes=20-10", 100) is HttpRange.Unsatisfiable)
    }

    @Test
    fun malformedHeadersAreUnsatisfiable() {
        for (header in listOf(
            "bytes=", "bytes=-", "bytes=abc-def", "bytes=10", "bytes=10-20-30",
            "items=0-10", "bytes=0-10,20-30", "bytes=-0", "bytes= 10-20",
            "bytes=10 -20", "bytes=+10-20", "bytes=99999999999999999999-",
        )) {
            assertTrue(
                "expected Unsatisfiable for '$header'",
                parseHttpRange(header, 100) is HttpRange.Unsatisfiable,
            )
        }
    }

    @Test
    fun emptyFileHasNoSatisfiableRange() {
        assertTrue(parseHttpRange("bytes=0-", 0) is HttpRange.Unsatisfiable)
        assertTrue(parseHttpRange("bytes=-1", 0) is HttpRange.Unsatisfiable)
    }

    @Test
    fun satisfiableLengthIsEndMinusStartPlusOne() {
        assertEquals(10L, HttpRange.Satisfiable(10, 19).length)
        assertEquals(1L, HttpRange.Satisfiable(5, 5).length)
    }
}
