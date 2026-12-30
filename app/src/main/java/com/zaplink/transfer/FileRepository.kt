package com.zaplink.transfer

import kotlinx.serialization.Serializable
import java.io.Closeable
import java.nio.ByteBuffer
import java.nio.channels.FileChannel

/**
 * Where a shared file originates.
 *
 * - [MEDIA]: user-visible media discovered through MediaStore.
 * - [USER_ADDED]: files the user explicitly picked through the
 *   system file picker (SAF), e.g. APKs or downloads.
 */
enum class FileSource {
    MEDIA,
    USER_ADDED,
}

/**
 * A file ZapLink can expose to devices on the LAN.
 *
 * [id] is a stable, opaque internal identifier. It is never a
 * filesystem path or a content URI: clients must treat it as an
 * opaque token and the server re-resolves it on every request.
 */
@Serializable
data class SharedFile(
    val id: String,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val source: FileSource,
)

/**
 * An opened shared file, ready for ranged streaming.
 *
 * Backed by a [FileChannel] so the caller can seek to a range
 * start and read in bounded chunks. Implementations obtain the
 * underlying file descriptor from MediaStore or SAF; callers never
 * see a path. Callers must close the returned instance.
 */
class OpenedFile(
    val entry: SharedFile,
    private val channel: FileChannel,
) : Closeable {

    /** Current total size in bytes, as seen by the OS. */
    val sizeBytes: Long get() = channel.size()

    fun seek(position: Long) {
        channel.position(position)
    }

    /** Reads up to [buffer].size bytes; returns bytes read or -1 at EOF. */
    fun read(buffer: ByteArray, offset: Int, byteCount: Int): Int {
        if (byteCount <= 0) return 0
        return channel.read(ByteBuffer.wrap(buffer, offset, byteCount))
    }

    override fun close() = channel.close()
}

/** Thrown when an id does not resolve to an existing, accessible file. */
class FileNotAvailableException(id: String) :
    Exception("File '$id' is not available.")

/** Thrown when the file exists but access is denied (e.g. SAF revoke). */
class FilePermissionException(id: String, cause: Throwable? = null) :
    Exception("Permission denied for file '$id'.", cause)

/**
 * The file listing abstraction: enumerates shareable files and opens
 * them for streaming. Implementations must never expose raw
 * filesystem paths or content URIs through [SharedFile.id].
 */
interface FileRepository {

    /** All files currently shareable, sorted by name. */
    suspend fun listFiles(): List<SharedFile>

    /**
     * Opens [id] for reading.
     *
     * Implementations must validate the id against their own scheme
     * and resolve it through the platform (MediaStore / SAF), never
     * by treating it as a path.
     *
     * @throws FileNotAvailableException when the id is unknown or the
     *   file no longer exists.
     * @throws FilePermissionException when access is denied.
     */
    suspend fun open(id: String): OpenedFile
}
