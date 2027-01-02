package com.zaplink.transfer

/**
 * Result of interpreting an HTTP `Range` request header against a
 * known file size. Only a single `bytes=` range is supported;
 * multi-range requests are rejected rather than partially served.
 */
sealed interface HttpRange {

    /** No `Range` header: serve the whole file with `200`. */
    data object NoRange : HttpRange

    /** Serve bytes [start]..[endInclusive] with `206`. */
    data class Satisfiable(val start: Long, val endInclusive: Long) : HttpRange {
        val length: Long get() = endInclusive - start + 1L
    }

    /**
     * The header is present but malformed or cannot be satisfied
     * for this file (for example `bytes=999-` on a 10-byte file).
     * Respond `416` with `Content-Range: bytes *​/<size>` instead
     * of silently serving the whole file, so the client cannot
     * mistake a full response for a partial one.
     */
    data object Unsatisfiable : HttpRange
}

/**
 * Parses [header] for a file of [fileSize] bytes.
 *
 * Supported forms: `bytes=start-end`, `bytes=start-` and the
 * suffix form `bytes=-suffixLength`. An explicit end beyond the
 * file is clamped to the last byte, per RFC 9110. Anything else
 * (unknown unit, non-numeric bounds, `start > end`, suffix `0`,
 * a comma-separated multi-range, an empty file) is
 * [HttpRange.Unsatisfiable].
 */
fun parseHttpRange(header: String?, fileSize: Long): HttpRange {
    if (header.isNullOrBlank()) return HttpRange.NoRange
    if (fileSize <= 0L) return HttpRange.Unsatisfiable

    val spec = header.trim()
    if (!spec.startsWith("bytes=", ignoreCase = true)) return HttpRange.Unsatisfiable
    val rangeSpec = spec.substring("bytes=".length)
    if (rangeSpec.isBlank() || rangeSpec.contains(',')) return HttpRange.Unsatisfiable

    val parts = rangeSpec.split('-')
    if (parts.size != 2) return HttpRange.Unsatisfiable
    val (startText, endText) = parts
    if (startText.isEmpty() && endText.isEmpty()) return HttpRange.Unsatisfiable
    if ((startText.isNotEmpty() && !startText.all { it.isDigit() }) ||
        (endText.isNotEmpty() && !endText.all { it.isDigit() })
    ) {
        return HttpRange.Unsatisfiable
    }

    if (startText.isEmpty()) {
        // Suffix range: the last `suffixLength` bytes.
        val suffixLength = endText.toLongOrNull() ?: return HttpRange.Unsatisfiable
        if (suffixLength <= 0L) return HttpRange.Unsatisfiable
        val start = if (suffixLength >= fileSize) 0L else fileSize - suffixLength
        return HttpRange.Satisfiable(start = start, endInclusive = fileSize - 1L)
    }

    val start = startText.toLongOrNull() ?: return HttpRange.Unsatisfiable
    if (start >= fileSize) return HttpRange.Unsatisfiable
    val end = if (endText.isEmpty()) {
        fileSize - 1L
    } else {
        val requestedEnd = endText.toLongOrNull() ?: return HttpRange.Unsatisfiable
        if (requestedEnd < start) return HttpRange.Unsatisfiable
        minOf(requestedEnd, fileSize - 1L)
    }
    return HttpRange.Satisfiable(start = start, endInclusive = end)
}
