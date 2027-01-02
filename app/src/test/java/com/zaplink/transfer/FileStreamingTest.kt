package com.zaplink.transfer

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream

class FileStreamingTest {

    private fun patternedBytes(size: Int): ByteArray =
        ByteArray(size) { index -> ((index * 31 + 7) % 251).toByte() }

    @Test
    fun copiesWholeFile() = runBlocking {
        val data = patternedBytes(10_000)
        val output = ByteArrayOutputStream()
        FileStreaming.copyRange(ByteArrayInputStream(data), output, start = 0, length = data.size.toLong())
        assertArrayEquals(data, output.toByteArray())
    }

    @Test
    fun copiesOnlyRequestedRange() = runBlocking {
        val data = patternedBytes(1_000)
        val output = ByteArrayOutputStream()
        FileStreaming.copyRange(ByteArrayInputStream(data), output, start = 100, length = 50)
        assertArrayEquals(data.copyOfRange(100, 150), output.toByteArray())
    }

    @Test
    fun shortReadAtEndOfStreamEndsCopyEarly() = runBlocking {
        val data = patternedBytes(10)
        val output = ByteArrayOutputStream()
        FileStreaming.copyRange(ByteArrayInputStream(data), output, start = 5, length = 100)
        assertArrayEquals(data.copyOfRange(5, 10), output.toByteArray())
    }

    /**
     * Large-file streaming behavior: data larger than the buffer
     * must arrive intact and no single read may request more than
     * [FileStreaming.BUFFER_SIZE] bytes, proving the copy is
     * bounded-chunk rather than read-all.
     */
    @Test
    fun largeFileIsCopiedInBoundedChunks() = runBlocking {
        val size = FileStreaming.BUFFER_SIZE * 4 + 123
        val data = patternedBytes(size)
        val tracking = TrackingInputStream(ByteArrayInputStream(data))
        val output = ByteArrayOutputStream()
        FileStreaming.copyRange(tracking, output, start = 0, length = size.toLong())

        assertArrayEquals(data, output.toByteArray())
        assertTrue("expected multiple chunked reads", tracking.readCalls > 1)
        assertTrue(
            "max requested read ${tracking.maxRequested} exceeds buffer ${FileStreaming.BUFFER_SIZE}",
            tracking.maxRequested <= FileStreaming.BUFFER_SIZE,
        )
    }

    @Test
    fun largeFileRangeSkipsAndCopiesCorrectSlice() = runBlocking {
        val size = FileStreaming.BUFFER_SIZE * 3 + 10
        val data = patternedBytes(size)
        val output = ByteArrayOutputStream()
        val start = FileStreaming.BUFFER_SIZE.toLong() + 5
        FileStreaming.copyRange(ByteArrayInputStream(data), output, start, length = 1000)
        assertArrayEquals(data.copyOfRange(start.toInt(), (start + 1000).toInt()), output.toByteArray())
    }

    private class TrackingInputStream(private val delegate: InputStream) : InputStream() {
        var maxRequested = 0
        var readCalls = 0

        override fun read(): Int = delegate.read()

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            readCalls++
            if (len > maxRequested) maxRequested = len
            return delegate.read(b, off, len)
        }

        override fun skip(n: Long): Long = delegate.skip(n)
    }
}
