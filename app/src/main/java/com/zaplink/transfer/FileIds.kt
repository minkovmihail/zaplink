package com.zaplink.transfer

import java.nio.charset.StandardCharsets
import java.security.MessageDigest

/**
 * Stable, opaque file identifiers.
 *
 * IDs are never filesystem paths and never contain a path
 * separator, so a client cannot use them to traverse the device.
 * A client-supplied ID is only ever an opaque lookup key: the
 * [FileCatalog] re-validates it against its authoritative source
 * (MediaStore row existence, or the set of persisted SAF grants)
 * before opening anything.
 */
object FileIds {

    /** MediaStore collections exposed by [com.zaplink.platform.MediaStoreFileCatalog]. */
    val MEDIA_COLLECTIONS: Set<String> = setOf("images", "videos", "audio", "downloads")

    fun mediaId(collection: String, rowId: Long): String = "media:$collection:$rowId"

    /**
     * Parses a `media:<collection>:<rowId>` ID, or returns `null`
     * for anything else (including path-like IDs, negative IDs and
     * IDs whose row ID overflows [Long]).
     */
    fun parseMediaId(id: String): MediaId? {
        val match = MEDIA_ID_REGEX.matchEntire(id) ?: return null
        val collection = match.groupValues[1]
        if (collection !in MEDIA_COLLECTIONS) return null
        val rowId = match.groupValues[2].toLongOrNull() ?: return null
        if (rowId <= 0L) return null
        return MediaId(collection = collection, rowId = rowId)
    }

    /**
     * Opaque ID for a user-selected (SAF) file: a SHA-256 digest of
     * its content URI. The URI itself is never sent to clients, and
     * the digest cannot be reversed into a path. The catalog looks
     * the ID up in the persisted-grant store, so an invented digest
     * that was never granted resolves to nothing.
     */
    fun safIdFor(contentUri: String): String = "saf:${sha256Hex(contentUri)}"

    /**
     * Whether [id] is even shaped like a server-issued ID: non-blank
     * and free of path separators or control characters. This is a
     * cheap pre-check only; [FileCatalog.open] still validates the
     * ID against its source.
     */
    fun isSafeFileId(id: String): Boolean =
        id.isNotBlank() &&
            id.none { it == '/' || it == '\\' || it.code < 0x20 || it.code == 0x7F }

    private fun sha256Hex(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString("") { byte -> "%02x".format(byte) }
    }

    private val MEDIA_ID_REGEX = Regex("""^media:([a-z]+):([0-9]+)$""")

    data class MediaId(val collection: String, val rowId: Long)
}
