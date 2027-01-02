package com.zaplink.transfer

import java.io.InputStream

/**
 * The only way HTTP routes learn about downloadable files.
 *
 * Implementations must not expose filesystem paths or content
 * URIs through [SharedFile] or [FileOpenResult], and must not
 * trust a client-supplied [id]: [open] re-validates the ID
 * against the authoritative source (MediaStore row existence, or
 * persisted SAF grants) before returning a stream.
 *
 * All operations are suspending; blocking I/O belongs inside the
 * implementation on a background dispatcher.
 */
interface FileCatalog {

    /** All currently shareable files, sorted by name. */
    suspend fun list(): List<SharedFile>

    /**
     * Opens [id] for streaming. The caller owns the returned
     * [FileOpenResult.Success] stream and must close it.
     */
    suspend fun open(id: String): FileOpenResult
}

sealed interface FileOpenResult {

    /** The file exists and [stream] is positioned at its start. */
    class Success(
        val file: SharedFile,
        val stream: InputStream,
    ) : FileOpenResult, AutoCloseable {
        override fun close() = stream.close()
    }

    /** No file with this ID exists (unknown, malformed or deleted). */
    data object NotFound : FileOpenResult

    /** The file exists but the app lacks permission to read it. */
    data object PermissionDenied : FileOpenResult

    /** The file could not be opened for a transient/provider reason. */
    data object Unavailable : FileOpenResult
}

/** Catalog used when no storage source is wired in (tests, pre-permission). */
object EmptyFileCatalog : FileCatalog {
    override suspend fun list(): List<SharedFile> = emptyList()
    override suspend fun open(id: String): FileOpenResult = FileOpenResult.NotFound
}
