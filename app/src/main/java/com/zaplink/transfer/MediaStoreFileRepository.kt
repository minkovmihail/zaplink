package com.zaplink.transfer

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileInputStream
import java.io.FileNotFoundException

/**
 * Lists user-visible media (images, video, audio) through MediaStore.
 *
 * On API 33+ the granular `READ_MEDIA_*` permissions gate other
 * apps' media; on older APIs `READ_EXTERNAL_STORAGE` does. Without
 * either, MediaStore only returns the app's own contributions, so
 * listing degrades gracefully instead of crashing.
 *
 * Ids are opaque tokens of the form `img:<rowId>`, `vid:<rowId>` or
 * `aud:<rowId>`. They are stable for the lifetime of the underlying
 * MediaStore row and are re-resolved through a parameterized lookup
 * on every open — the id is never treated as a path.
 */
class MediaStoreFileRepository(
    private val context: Context,
) : FileRepository {

    override suspend fun listFiles(): List<SharedFile> = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        buildList {
            addAll(queryCollection(resolver, MediaStore.Images.Media.EXTERNAL_CONTENT_URI, IMAGE_PREFIX))
            addAll(queryCollection(resolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI, VIDEO_PREFIX))
            addAll(queryCollection(resolver, MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, AUDIO_PREFIX))
        }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    }

    override suspend fun open(id: String): OpenedFile = withContext(Dispatchers.IO) {
        val collectionUri = when {
            id.startsWith("$IMAGE_PREFIX:") -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            id.startsWith("$VIDEO_PREFIX:") -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            id.startsWith("$AUDIO_PREFIX:") -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            else -> throw FileNotAvailableException(id)
        }
        val rowId = id.substringAfter(':').toLongOrNull()
            ?: throw FileNotAvailableException(id)

        val uri = ContentUris.withAppendedId(collectionUri, rowId)
        val descriptor = try {
            context.contentResolver.openFileDescriptor(uri, "r")
                ?: throw FileNotAvailableException(id)
        } catch (e: SecurityException) {
            throw FilePermissionException(id, e)
        } catch (e: FileNotFoundException) {
            throw FileNotAvailableException(id)
        }

        // The channel owns the descriptor's lifetime: closing it closes
        // the underlying FileInputStream and thus the fd. The
        // ParcelFileDescriptor wrapper is intentionally abandoned
        // (never closed) to avoid double-closing the same fd.
        val channel = FileInputStream(descriptor.fileDescriptor).channel
        val (name, mime) = queryMetadata(collectionUri, rowId)
        val entry = SharedFile(
            id = id,
            name = name ?: "file-$rowId",
            mimeType = MimeTypes.resolve(mime, name ?: "file-$rowId"),
            sizeBytes = channel.size(),
            source = FileSource.MEDIA,
        )
        OpenedFile(entry, channel)
    }

    private fun queryCollection(
        resolver: ContentResolver,
        uri: Uri,
        idPrefix: String,
    ): List<SharedFile> {
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.SIZE,
        )
        return resolver.query(uri, projection, null, null, null)?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            val mimeColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
            val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
            buildList {
                while (cursor.moveToNext()) {
                    val rowId = cursor.getLong(idColumn)
                    val name = cursor.getString(nameColumn)
                    if (name.isNullOrBlank()) continue
                    val mime = cursor.getString(mimeColumn)
                    val size = if (cursor.isNull(sizeColumn)) 0L else cursor.getLong(sizeColumn)
                    add(
                        SharedFile(
                            id = "$idPrefix:$rowId",
                            name = name,
                            mimeType = MimeTypes.resolve(mime, name),
                            sizeBytes = size,
                            source = FileSource.MEDIA,
                        ),
                    )
                }
            }
        }.orEmpty()
    }

    /** Returns (display name, mime type) of a single row, or nulls if gone. */
    private fun queryMetadata(uri: Uri, rowId: Long): Pair<String?, String?> {
        val projection = arrayOf(
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.MIME_TYPE,
        )
        return context.contentResolver.query(
            ContentUris.withAppendedId(uri, rowId),
            projection,
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                cursor.getString(0) to cursor.getString(1)
            } else {
                null to null
            }
        } ?: (null to null)
    }

    private companion object {
        const val IMAGE_PREFIX = "img"
        const val VIDEO_PREFIX = "vid"
        const val AUDIO_PREFIX = "aud"
    }
}
