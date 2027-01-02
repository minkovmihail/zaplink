package com.zaplink.platform

import android.content.ContentResolver
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.zaplink.transfer.FileCatalog
import com.zaplink.transfer.FileIds
import com.zaplink.transfer.FileOpenResult
import com.zaplink.transfer.MimeTypeResolver
import com.zaplink.transfer.SharedFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import java.io.InputStream

/**
 * [FileCatalog] backed by MediaStore plus user-picked SAF files.
 *
 * MediaStore collections (images, videos, audio, and downloads on
 * API 29+) cover user-visible media without broad storage access;
 * the granular media permissions in [MediaPermissions] gate them.
 * Files the user explicitly picked are reached through persisted
 * SAF read grants kept in [PickedFilesStore].
 *
 * IDs are the stable [FileIds] tokens. [open] re-queries
 * MediaStore by row ID or checks the persisted-grant set, so a
 * client cannot invent an ID for a file it was never offered.
 * Streams come straight from `ContentResolver.openInputStream`,
 * which on Android is backed by a file descriptor; nothing is
 * buffered in memory.
 */
class MediaStoreFileCatalog(
    context: Context,
    private val pickedFilesStore: PickedFilesStore = PickedFilesStore(context),
) : FileCatalog {

    private val appContext: Context = context.applicationContext
    private val contentResolver: ContentResolver get() = appContext.contentResolver

    override suspend fun list(): List<SharedFile> = withContext(Dispatchers.IO) {
        val files = mutableListOf<SharedFile>()
        for (collection in collections()) {
            files += queryCollection(collection)
        }
        files += queryPickedFiles()
        files.distinctBy { it.id }
            .sortedBy { it.name.lowercase() }
    }

    override suspend fun open(id: String): FileOpenResult = withContext(Dispatchers.IO) {
        when {
            id.startsWith("media:") -> openMediaStoreFile(id)
            id.startsWith("saf:") -> openPickedFile(id)
            else -> FileOpenResult.NotFound
        }
    }

    private fun collections(): List<CollectionSpec> = buildList {
        add(CollectionSpec("images", MediaStore.Images.Media.EXTERNAL_CONTENT_URI))
        add(CollectionSpec("videos", MediaStore.Video.Media.EXTERNAL_CONTENT_URI))
        add(CollectionSpec("audio", MediaStore.Audio.Media.EXTERNAL_CONTENT_URI))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            add(CollectionSpec("downloads", MediaStore.Downloads.EXTERNAL_CONTENT_URI))
        }
    }

    private fun queryCollection(spec: CollectionSpec): List<SharedFile> =
        try {
            contentResolver.query(
                spec.uri,
                MEDIA_PROJECTION,
                null,
                null,
                "${MediaStore.MediaColumns.DISPLAY_NAME} ASC",
            )?.use { cursor -> readMediaRows(cursor, spec.key) } ?: emptyList()
        } catch (e: SecurityException) {
            // Media permission not (or no longer) granted: that
            // collection contributes nothing rather than failing
            // the whole listing.
            emptyList()
        }

    private fun openMediaStoreFile(id: String): FileOpenResult {
        val parsed = FileIds.parseMediaId(id) ?: return FileOpenResult.NotFound
        val spec = collections().firstOrNull { it.key == parsed.collection }
            ?: return FileOpenResult.NotFound
        val metadata = try {
            contentResolver.query(
                spec.uri,
                MEDIA_PROJECTION,
                "${MediaStore.MediaColumns._ID} = ?",
                arrayOf(parsed.rowId.toString()),
                null,
            )?.use { cursor -> if (cursor.moveToFirst()) readMediaRow(cursor, parsed.collection) else null }
        } catch (e: SecurityException) {
            return FileOpenResult.PermissionDenied
        }
        if (metadata == null) return FileOpenResult.NotFound
        val uri = Uri.withAppendedPath(spec.uri, parsed.rowId.toString())
        return openStream(uri, metadata)
    }

    private fun openPickedFile(id: String): FileOpenResult {
        // Authoritative check: only URIs the user picked (and for
        // which a read grant was persisted) can be opened.
        val uri = pickedFilesStore.all().firstOrNull { FileIds.safIdFor(it.toString()) == id }
            ?: return FileOpenResult.NotFound
        val metadata = try {
            contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null,
            )?.use { cursor ->
                if (!cursor.moveToFirst()) {
                    return FileOpenResult.Unavailable
                }
                val name = cursor.stringOrNull(OpenableColumns.DISPLAY_NAME)
                    ?.takeIf { it.isNotBlank() } ?: "file"
                val size = cursor.longOrNull(OpenableColumns.SIZE)?.let { if (it < 0L) 0L else it } ?: 0L
                SharedFile(
                    id = id,
                    name = name,
                    size = size,
                    mimeType = MimeTypeResolver.resolve(name),
                )
            }
        } catch (e: SecurityException) {
            return FileOpenResult.PermissionDenied
        }
        if (metadata == null) return FileOpenResult.Unavailable
        return openStream(uri, metadata)
    }

    private fun queryPickedFiles(): List<SharedFile> =
        pickedFilesStore.all().mapNotNull { uri ->
            try {
                contentResolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                    null,
                    null,
                    null,
                )?.use { cursor ->
                    if (!cursor.moveToFirst()) {
                        null
                    } else {
                        val name = cursor.stringOrNull(OpenableColumns.DISPLAY_NAME)
                            ?.takeIf { it.isNotBlank() } ?: "file"
                        SharedFile(
                            id = FileIds.safIdFor(uri.toString()),
                            name = name,
                            size = cursor.longOrNull(OpenableColumns.SIZE)
                                ?.let { if (it < 0L) 0L else it } ?: 0L,
                            mimeType = MimeTypeResolver.resolve(name),
                        )
                    }
                }
            } catch (e: SecurityException) {
                null
            }
        }

    private fun openStream(uri: Uri, metadata: SharedFile): FileOpenResult {
        val stream: InputStream? = try {
            contentResolver.openInputStream(uri)
        } catch (e: FileNotFoundException) {
            return FileOpenResult.NotFound
        } catch (e: SecurityException) {
            return FileOpenResult.PermissionDenied
        }
        return if (stream == null) {
            FileOpenResult.NotFound
        } else {
            FileOpenResult.Success(file = metadata, stream = stream)
        }
    }

    private fun readMediaRows(cursor: Cursor, collection: String): List<SharedFile> {
        val rows = mutableListOf<SharedFile>()
        while (cursor.moveToNext()) {
            readMediaRow(cursor, collection)?.let(rows::add)
        }
        return rows
    }

    private fun readMediaRow(cursor: Cursor, collection: String): SharedFile? {
        val rowId = cursor.longOrNull(MediaStore.MediaColumns._ID) ?: return null
        if (rowId <= 0L) return null
        val name = cursor.stringOrNull(MediaStore.MediaColumns.DISPLAY_NAME)
            ?.takeIf { it.isNotBlank() } ?: "file-$rowId"
        return SharedFile(
            id = FileIds.mediaId(collection, rowId),
            name = name,
            size = cursor.longOrNull(MediaStore.MediaColumns.SIZE)
                ?.let { if (it < 0L) 0L else it } ?: 0L,
            mimeType = MimeTypeResolver.resolve(
                fileName = name,
                storedMimeType = cursor.stringOrNull(MediaStore.MediaColumns.MIME_TYPE),
            ),
        )
    }

    private fun Cursor.stringOrNull(column: String): String? {
        val index = getColumnIndex(column)
        return if (index < 0 || isNull(index)) null else getString(index)
    }

    private fun Cursor.longOrNull(column: String): Long? {
        val index = getColumnIndex(column)
        return if (index < 0 || isNull(index)) null else getLong(index)
    }

    private data class CollectionSpec(val key: String, val uri: Uri)

    private companion object {
        val MEDIA_PROJECTION: Array<String> = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.MIME_TYPE,
        )
    }
}
