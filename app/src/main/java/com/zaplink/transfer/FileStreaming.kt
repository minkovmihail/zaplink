package com.zaplink.transfer

import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlin.coroutines.coroutineContext
import java.io.InputStream
import java.io.OutputStream

/**
 * Bounded-chunk streaming helpers. Files are never read into
 * memory wholesale: data moves in fixed [BUFFER_SIZE] chunks and
 * the copy stops promptly on coroutine cancellation.
 */
object FileStreaming {

    /** 64 KiB, within the 64–128 KiB streaming budget in the architecture guide. */
    const val BUFFER_SIZE: Int = 64 * 1024

    /**
     * Skips [start] bytes of [input] and copies the next [length]
     * bytes to [output]. A short read at end-of-stream (for
     * example the file shrank after its metadata was read) simply
     * ends the copy early instead of throwing.
     */
    suspend fun copyRange(input: InputStream, output: OutputStream, start: Long, length: Long) {
        require(start >= 0L) { "start must not be negative" }
        require(length >= 0L) { "length must not be negative" }

        var remainingToSkip = start
        val skipBuffer = ByteArray(1)
        while (remainingToSkip > 0L) {
            coroutineContext.ensureActive()
            val skipped = input.skip(remainingToSkip)
            if (skipped > 0L) {
                remainingToSkip -= skipped
            } else if (input.read(skipBuffer) == -1) {
                return
            } else {
                remainingToSkip -= 1L
            }
        }

        var remaining = length
        val buffer = ByteArray(BUFFER_SIZE)
        while (remaining > 0L && coroutineContext.isActive) {
            val toRead = minOf(remaining, BUFFER_SIZE.toLong()).toInt()
            val read = input.read(buffer, 0, toRead)
            if (read == -1) break
            output.write(buffer, 0, read)
            remaining -= read.toLong()
        }
        output.flush()
    }
}
