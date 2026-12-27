package com.zaplink

import android.app.Application

/**
 * Application entry point for ZapLink.
 *
 * M0 keeps this minimal: no dependency injection, no background
 * services, no server. Future milestones will wire dependencies
 * here or in a dedicated object graph.
 */
class ZapLinkApp : Application() {

    override fun onCreate() {
        super.onCreate()
        // Intentionally empty for M0.
    }
}
