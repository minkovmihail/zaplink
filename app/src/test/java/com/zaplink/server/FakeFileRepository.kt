package com.zaplink.server

import com.zaplink.transfer.FileNotAvailableException
import com.zaplink.transfer.FilePermissionException
import com.zaplink.transfer.FileRepository
import com.zaplink.transfer.FileSource
import com.zaplink.transfer.OpenedFile
import com.zaplink.transfer.SharedFile
import java.io.File
import java.nio.file.Files
import java.io.RandomAccessFile

/**
 * JVM-test [FileRepository] backed by real temp files, so the full
 * HTTP stack (routing, Range handling, streaming) is exercised
 * against real file descriptors without Android.
 */
internal class FakeFileRepository : FileRepository {

    private class Entry(
        val displayName: String,
        val file: File,
        val mime: String,
        val source: FileSource,
        val denyPermission: Boolean,
    )

    private val entries = LinkedHashMap<String, Entry>()
    private val dir: File = Files.createTempDirectory("zaplink-fake-repo").toFile()
    private var counter = 0

    /**
     * Registers a file and returns its opaque id.
     *
     * @param denyPermission simulates a revoked SAF grant (403 path).
     */
    fun add(
        name: String,
        bytes: ByteArray,
        mime: String = "application/octet-stream",
        source: FileSource = FileSource.USER_ADDED,
        denyPermission: Boolean = false,
    ): String {
        val id = "fake:$counter"
        counter++
        val file = File(dir, "blob-$id")
        file.writeBytes(bytes)
        entries[id] = Entry(name, file, mime, source, denyPermission)
        return id
    }

    override suspend fun listFiles(): List<SharedFile> =
        entries.map { (id, entry) ->
            SharedFile(
                id = id,
                name = entry.displayName,
                mimeType = entry.mime,
                sizeBytes = entry.file.length(),
                source = entry.source,
            )
        }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })

    override suspend fun open(id: String): OpenedFile {
        val entry = entries[id] ?: throw FileNotAvailableException(id)
        if (entry.denyPermission) throw FilePermissionException(id)
        if (!entry.file.exists()) throw FileNotAvailableException(id)
        val channel = RandomAccessFile(entry.file, "r").channel
        val shared = SharedFile(id, entry.displayName, entry.mime, entry.file.length(), entry.source)
        return OpenedFile(shared, channel)
    }

    fun deleteAll() {
        dir.deleteRecursively()
    }
}
