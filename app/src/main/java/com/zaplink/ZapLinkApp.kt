package com.zaplink

import android.app.Application
import com.zaplink.server.EmbeddedServer

/**
 * Application entry point for ZapLink.
 *
 * M1 introduces manual dependency injection: a single
 * [EmbeddedServer] instance is owned here for the whole process,
 * which guarantees there can never be duplicate server instances.
 */
class ZapLinkApp : Application() {

    /**
     * The one and only embedded HTTP server for this process.
     * Lazily created on first access; the [EmbeddedServer] itself
     * enforces single-instance semantics.
     */
    val server: EmbeddedServer by lazy { EmbeddedServer() }
}