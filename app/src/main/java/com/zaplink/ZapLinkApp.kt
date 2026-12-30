package com.zaplink

import android.app.Application
import com.zaplink.server.EmbeddedServer
import com.zaplink.transfer.CompositeFileRepository
import com.zaplink.transfer.FileRepository
import com.zaplink.transfer.MediaStoreFileRepository
import com.zaplink.transfer.UserSelectedFileRepository

/**
 * Application entry point for ZapLink.
 *
 * M1 introduces manual dependency injection: a single
 * [EmbeddedServer] instance is owned here for the whole process,
 * which guarantees there can never be duplicate server instances.
 *
 * M2 adds the file sources behind the server: MediaStore media plus
 * files the user picked through the system picker.
 */
class ZapLinkApp : Application() {

    /** Files the user explicitly added via the system file picker. */
    val userSelectedFiles: UserSelectedFileRepository by lazy {
        UserSelectedFileRepository(this)
    }

    /** All shareable files, merged from every source. */
    val fileRepository: FileRepository by lazy {
        CompositeFileRepository(
            MediaStoreFileRepository(this),
            userSelectedFiles,
        )
    }

    /**
     * The one and only embedded HTTP server for this process.
     * Lazily created on first access; the [EmbeddedServer] itself
     * enforces single-instance semantics.
     */
    val server: EmbeddedServer by lazy {
        EmbeddedServer(fileRepository = fileRepository)
    }
}
