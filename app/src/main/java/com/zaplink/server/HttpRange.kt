package com.zaplink.server

/**
 * Outcome of interpreting a client `Range` header against a known
 * total size.
 */
internal sealed interface ByteRangePlan {
    /** No (usable) Range header: serve the full entity. */
    data object Full : ByteRangePlan

    /** A satisfiable single range; [lastByte] is inclusive. */
    data class Partial(val firstByte: Long, val lastByte: Long) : ByteRangePlan

    /** The requested range cannot be satisfied (e.g. start >= size). */
    data class Unsatisfiable(val total: Long) : ByteRangePlan
}

/**
 * Parses a single byte-range spec (`bytes=a-b`, `bytes=a-`,
 * `bytes=-suffix`) per RFC 9110.
 *
 * Deliberately conservative: headers that are absent, malformed, or
 * contain multiple range specs are ignored (the full entity is
 * served), which RFC 9110 permits. Only a syntactically valid range
 * that lies outside the entity produces [ByteRangePlan.Unsatisfiable].
 */
internal fun parseRangeRequest(rangeHeader: String?, total: Long): ByteRangePlan {
    val header = rangeHeader?.trim().orEmpty()
    if (header.isEmpty()) return ByteRangePlan.Full
    if (!header.startsWith("bytes=", ignoreCase = true)) return ByteRangePlan.Full

    val spec = header.substring("bytes=".length).trim()
    // Multiple range specs, empty spec, or a bare number: ignore.
    if (spec.isEmpty() || spec.contains(',') || !spec.contains('-')) {
        return ByteRangePlan.Full
    }
    // An empty entity can never satisfy a byte-range.
    if (total <= 0) return ByteRangePlan.Unsatisfiable(total)

    return if (spec.startsWith("-")) {
        parseSuffixRange(spec, total)
    } else {
        parseExplicitRange(spec, total)
    }
}

/** `bytes=-n`: the last n bytes. */
private fun parseSuffixRange(spec: String, total: Long): ByteRangePlan {
    val count = spec.substring(1).trim().toLongOrNull() ?: return ByteRangePlan.Full
    if (count <= 0) return ByteRangePlan.Full
    val first = (total - count).coerceAtLeast(0)
    return ByteRangePlan.Partial(first, total - 1)
}

/** `bytes=n-` or `bytes=n-m`. */
private fun parseExplicitRange(spec: String, total: Long): ByteRangePlan {
    val parts = spec.split("-")
    if (parts.size != 2) return ByteRangePlan.Full
    val first = parts[0].trim().toLongOrNull() ?: return ByteRangePlan.Full
    if (first < 0) return ByteRangePlan.Full
    if (first >= total) return ByteRangePlan.Unsatisfiable(total)

    val lastPart = parts[1].trim()
    val last = if (lastPart.isEmpty()) {
        total - 1
    } else {
        val parsed = lastPart.toLongOrNull() ?: return ByteRangePlan.Full
        if (parsed < 0 || parsed < first) return ByteRangePlan.Full
        parsed.coerceAtMost(total - 1)
    }
    return ByteRangePlan.Partial(first, last)
}
