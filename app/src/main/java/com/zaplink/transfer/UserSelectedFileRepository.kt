package com.zaplink.transfer

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.security.MessageDigest

/**
 * Exposes files the user explicitly picked through the system file
 * picker (Storage Access Framework).
 *
 * Picked URIs are persisted (as opaque strings in SharedPreferences —
 * no database) together with their persistable read permission, so
 * the selection survives process restarts. Every id is derived from
 * the URI hash and re-resolved on each request; the URI itself is
 * never exposed to API clients.
 *
 * This covers files MediaStore does not index, e.g. APKs in the
 * Downloads collection, without requesting broad storage access.
 */
class UserSelectedFileRepository(
    private val context: Context,
) : FileRepository {

    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    /**
     * Persists read access to [uris] (typically from an
     * `OpenMultipleDocuments` picker result). Must be called off the
     * main thread.
     */
    fun addUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val resolver = context.contentResolver
        val current = prefs.getStringSet(KEY_URIS, emptySet()).orEmpty().toMutableSet()
        for (uri in uris) {
            // Grants a persistable read permission that survives
            // restarts; ignore failures (e.g. already persisted).
            runCatching {
                resolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            current.add(uri.toString())
        }
        prefs.edit { putStringSet(KEY_URIS, current) }
    }

    override suspend fun listFiles(): List<SharedFile> = withContext(Dispatchers.IO) {
        storedUris().mapNotNull { uri ->
            runCatching { describe(uri) }.getOrNull()
        }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    }

    override suspend fun open(id: String): OpenedFile = withContext(Dispatchers.IO) {
        val uri = storedUris().firstOrNull { stableIdFor(it) == id }
            ?: throw FileNotAvailableException(id)
        val descriptor = try {
            context.contentResolver.openFileDescriptor(uri, "r")
                ?: throw FileNotAvailableException(id)
        } catch (e: SecurityException) {
            throw FilePermissionException(id, e)
        } catch (e: FileNotFoundException) {
            throw FileNotAvailableException(id)
        }
        // See MediaStoreFileRepository: the channel owns the fd; the
        // ParcelFileDescriptor wrapper is abandoned on purpose.
        val channel = FileInputStream(descriptor.fileDescriptor).channel
        val name = queryDisplayName(uri) ?: "file"
        val entry = SharedFile(
            id = id,
            name = name,
            mimeType = MimeTypes.resolve(context.contentResolver.getType(uri), name),
            sizeBytes = channel.size(),
            source = FileSource.USER_ADDED,
        )
        OpenedFile(entry, channel)
    }

    private fun storedUris(): List<Uri> =
        prefs.getStringSet(KEY_URIS, emptySet()).orEmpty()
            .mapNotNull { runCatching { Uri.parse(it) }.getOrNull() }

    /** Builds a listing entry; throws if the URI is no longer readable. */
    private fun describe(uri: Uri): SharedFile {
        val name = queryDisplayName(uri) ?: throw FileNotAvailableException(stableIdFor(uri))
        val size = querySize(uri) ?: 0L
        val mime = MimeTypes.resolve(context.contentResolver.getType(uri), name)
        return SharedFile(
            id = stableIdFor(uri),
            name = name,
            mimeType = mime,
            sizeBytes = size,
            source = FileSource.USER_ADDED,
        )
    }

    private fun queryDisplayName(uri: Uri): String? =
        queryOpenable(uri, OpenableColumns.DISPLAY_NAME)?.firstOrNull()

    private fun querySize(uri: Uri): Long? =
        queryOpenable(uri, OpenableColumns.SIZE)?.firstOrNull()?.toLongOrNull()

    private fun queryOpenable(uri: Uri, column: String): List<String>? =
        context.contentResolver.query(uri, arrayOf(column), null, null, null)?.use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    cursor.getString(0)?.let(::add)
                }
            }
        }

    /** Stable opaque id for a URI: `usr:` + first 16 hex chars of SHA-256. */
    private fun stableIdFor(uri: Uri): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(uri.toString().toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }
        return "usr:${hex.substring(0, 16)}"
    }

    private companion object {
        const val PREFS_NAME = "zaplink_selected_files"
        const val KEY_URIS = "uris"
    }
}
