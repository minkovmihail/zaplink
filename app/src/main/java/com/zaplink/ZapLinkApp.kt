package com.zaplink

import android.app.Application
import com.zaplink.server.EmbeddedServer

/**
 * Application entry point.
 *
 * Owns the single [EmbeddedServer] instance for the process so
 * duplicate servers cannot be created by different screens.
 * Creation is lazy and does no I/O; the server only binds a
 * socket after an explicit user action.
 */
class ZapLinkApp : Application() {

    val embeddedServer: EmbeddedServer by lazy { EmbeddedServer() }

    override fun onCreate() {
        super.onCreate()
    }
}
