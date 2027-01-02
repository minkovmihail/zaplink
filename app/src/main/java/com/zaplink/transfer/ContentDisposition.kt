package com.zaplink.transfer

import java.nio.charset.StandardCharsets

/**
 * Builds a safe `Content-Disposition: attachment` header.
 *
 * The filename is reduced to a single path segment, control
 * characters and quotes are stripped, and the value is emitted
 * both as an ASCII-only `filename="..."` fallback and as an
 * RFC 5987 `filename*=UTF-8''...` encoding, so a malicious or
 * non-ASCII display name cannot inject headers or path traversal.
 */
object ContentDisposition {

    fun build(fileName: String): String {
        val safe = sanitize(fileName)
        val ascii = safe.map { char ->
            if (char.code in 0x20..0x7E && char != '"' && char != '\\') char else '_'
        }.joinToString("")
        return """attachment; filename="$ascii"; filename*=UTF-8''${rfc5987Encode(safe)}"""
    }

    internal fun sanitize(fileName: String): String {
        val segment = fileName.substringAfterLast('/').substringAfterLast('\\')
        val cleaned = segment.map { char ->
            if (char.code < 0x20 || char.code == 0x7F || char == '"' || char == '\\') '_' else char
        }.joinToString("").trim()
        return cleaned.ifBlank { "download" }
    }

    private fun rfc5987Encode(value: String): String {
        val builder = StringBuilder()
        for (byte in value.toByteArray(StandardCharsets.UTF_8)) {
            val unsigned = byte.toInt() and 0xFF
            val char = unsigned.toChar()
            if (char in ATTR_CHARS) {
                builder.append(char)
            } else {
                builder.append('%').append("%02X".format(unsigned))
            }
        }
        return builder.toString()
    }

    private val ATTR_CHARS: Set<Char> =
        (('A'..'Z') + ('a'..'z') + ('0'..'9') + listOf('!', '#', '$', '&', '+', '-', '.', '^', '_', '`', '|', '~'))
            .toSet()
}
