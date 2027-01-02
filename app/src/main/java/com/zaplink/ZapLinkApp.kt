package com.zaplink

import android.app.Application
import com.zaplink.platform.MediaStoreFileCatalog
import com.zaplink.server.EmbeddedServer

/**
 * Application entry point.
 *
 * Owns the single [EmbeddedServer] instance for the process so
 * duplicate servers cannot be created by different screens.
 * Creation is lazy and does no I/O; the server only binds a
 * socket after an explicit user action. The file catalog
 * (MediaStore + user-picked SAF files) is created alongside it
 * and likewise does no I/O until the server is running.
 */
class ZapLinkApp : Application() {

    val fileCatalog: MediaStoreFileCatalog by lazy { MediaStoreFileCatalog(this) }

    val embeddedServer: EmbeddedServer by lazy {
        EmbeddedServer(fileCatalog = fileCatalog)
    }

    override fun onCreate() {
        super.onCreate()
    }
}
